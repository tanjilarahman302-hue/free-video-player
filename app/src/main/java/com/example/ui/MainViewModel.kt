package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FreeVideoApplication
import com.example.data.local.MediaRecordEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.FileBrowserEntry
import com.example.data.model.FolderSummary
import com.example.data.model.HttpNetworkMediaSourceProvider
import com.example.data.model.LayoutMode
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PlaylistWithCount
import com.example.data.model.SortField
import com.example.data.model.SortOrder
import com.example.data.model.StorageOverview
import com.example.data.preferences.AppPreferences
import com.example.player.PlaybackUiState
import com.example.player.TrackOptionUi
import com.example.ui.theme.ThemeConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FreeVideoApplication
    private val mediaRepo = app.mediaRepository
    private val prefsRepo = app.preferencesRepository
    val playerController = app.playerController
    private val httpProvider = HttpNetworkMediaSourceProvider()

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val playbackState: StateFlow<PlaybackUiState> = playerController.uiState

    val allMedia: StateFlow<List<MediaItemModel>> = mediaRepo.allMediaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<MediaItemModel>> = combine(
        allMedia,
        preferences
    ) { items, prefs ->
        sortMedia(items.filter { it.mediaType == MediaType.VIDEO }, prefs.sortField, prefs.sortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioTracks: StateFlow<List<MediaItemModel>> = combine(
        allMedia,
        preferences
    ) { items, prefs ->
        sortMedia(items.filter { it.mediaType == MediaType.AUDIO }, prefs.sortField, prefs.sortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<MediaItemModel>> = allMedia.map { list ->
        list.filter {
            it.mediaType == MediaType.VIDEO &&
                it.lastPositionMs > 2000L &&
                (it.durationMs <= 0L || it.lastPositionMs < it.durationMs - 5000L)
        }.sortedByDescending { it.lastPlayedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<MediaItemModel>> = mediaRepo.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<MediaItemModel>> = allMedia.map { list ->
        list.sortedByDescending { it.dateAddedSec }.take(16)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<MediaItemModel>> = mediaRepo.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderSummary>> = mediaRepo.foldersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = mediaRepo.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isVaultBusy = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = combine(
        mediaRepo.isScanning,
        _isVaultBusy
    ) { scanning, busy -> scanning || busy }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _storageOverview = MutableStateFlow(StorageOverview())
    val storageOverview: StateFlow<StorageOverview> = _storageOverview.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedUris = MutableStateFlow<Set<String>>(emptySet())
    val selectedUris: StateFlow<Set<String>> = _selectedUris.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    val vaultItemCount: StateFlow<Int> = mediaRepo.vaultItemsFlow
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val decryptedVaultItems: StateFlow<List<DecryptedVaultItem>> = combine(
        mediaRepo.vaultItemsFlow,
        _isVaultUnlocked
    ) { records, unlocked ->
        if (!unlocked) emptyList() else mediaRepo.decryptVaultRecords(records)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _safDirectoryEntries = MutableStateFlow<List<FileBrowserEntry>>(emptyList())
    val safDirectoryEntries: StateFlow<List<FileBrowserEntry>> = _safDirectoryEntries.asStateFlow()

    private val _isBrowsingDirectory = MutableStateFlow(false)
    val isBrowsingDirectory: StateFlow<Boolean> = _isBrowsingDirectory.asStateFlow()

    private val _pinLockoutRemainingSec = MutableStateFlow(0)
    val pinLockoutRemainingSec: StateFlow<Int> = _pinLockoutRemainingSec.asStateFlow()
    private var failedPinAttempts = 0
    private var lockoutJob: Job? = null

    private val _pendingMediaDeleteRequests = MutableSharedFlow<com.example.data.repository.MediaRepository.DeleteConsentPayload>(
        extraBufferCapacity = 16
    )
    val pendingMediaDeleteRequests: SharedFlow<com.example.data.repository.MediaRepository.DeleteConsentPayload> =
        _pendingMediaDeleteRequests.asSharedFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    init {
        playerController.connect()
        refreshLibrary()
    }

    fun setAppUnlocked(unlocked: Boolean) {
        _isAppUnlocked.value = unlocked
        if (!unlocked) {
            setVaultUnlocked(false)
        }
    }

    fun setVaultUnlocked(unlocked: Boolean) {
        _isVaultUnlocked.value = unlocked
        if (!unlocked) {
            mediaRepo.vaultCryptoManager.wipeTempPlaybackFiles()
        }
    }

    fun setVaultPin(pin: String) {
        viewModelScope.launch {
            prefsRepo.setVaultPin(pin)
            failedPinAttempts = 0
            _pinLockoutRemainingSec.value = 0
            lockoutJob?.cancel()
            _isVaultUnlocked.value = true
            _isAppUnlocked.value = true
            _uiMessages.emit("Security PIN saved")
        }
    }

    fun clearVaultPin() {
        viewModelScope.launch {
            prefsRepo.clearVaultPin()
            _uiMessages.emit("PIN removed")
        }
    }

    fun verifyCurrentPin(pin: String): Boolean {
        if (_pinLockoutRemainingSec.value > 0) return false
        val valid = prefsRepo.verifyVaultPin(pin, preferences.value.vaultPinHash)
        if (valid) {
            failedPinAttempts = 0
            _pinLockoutRemainingSec.value = 0
            lockoutJob?.cancel()
        } else {
            failedPinAttempts++
            if (failedPinAttempts >= 5) {
                startPinLockout()
            }
        }
        return valid
    }

    fun verifyVaultPinAndUnlock(pin: String): Boolean {
        val valid = verifyCurrentPin(pin)
        if (valid) {
            _isVaultUnlocked.value = true
        }
        return valid
    }

    fun verifyAppPinAndUnlock(pin: String): Boolean {
        val valid = verifyCurrentPin(pin)
        if (valid) {
            _isAppUnlocked.value = true
        }
        return valid
    }

    private fun startPinLockout() {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            for (sec in 30 downTo 1) {
                _pinLockoutRemainingSec.value = sec
                delay(1000L)
            }
            _pinLockoutRemainingSec.value = 0
            failedPinAttempts = 0
        }
    }

    fun emitUiMessage(message: String) {
        viewModelScope.launch { _uiMessages.emit(message) }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            mediaRepo.refreshLibrary()
            _storageOverview.value = mediaRepo.computeStorageOverview()
        }
    }

    fun loadSafDirectory(directoryUri: Uri?) {
        if (directoryUri == null) {
            _safDirectoryEntries.value = emptyList()
            _isBrowsingDirectory.value = false
            return
        }
        viewModelScope.launch {
            _isBrowsingDirectory.value = true
            try {
                _safDirectoryEntries.value = mediaRepo.listSafDirectoryEntries(directoryUri)
            } finally {
                _isBrowsingDirectory.value = false
            }
        }
    }

    fun addSafFolderTree(uri: Uri) {
        viewModelScope.launch {
            mediaRepo.addSafFolderTree(uri)
            _storageOverview.value = mediaRepo.computeStorageOverview()
            _uiMessages.emit("Folder added to library")
        }
    }

    fun removeSafFolderTree(treeUri: String) {
        viewModelScope.launch {
            mediaRepo.removeSafFolderTree(treeUri)
            _storageOverview.value = mediaRepo.computeStorageOverview()
        }
    }

    fun importPickedMedia(uris: List<Uri>, forcedType: MediaType? = null, playImmediately: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = mediaRepo.importPickedMedia(uris, forcedType)
            _storageOverview.value = mediaRepo.computeStorageOverview()
            if (playImmediately && imported.isNotEmpty()) {
                playerController.playQueue(imported, 0)
            } else if (imported.isNotEmpty()) {
                _uiMessages.emit("Added ${imported.size} media item(s)")
            }
        }
    }

    fun openExternalUriAndPlay(uri: Uri, mimeType: String?) {
        val scheme = uri.scheme?.lowercase() ?: ""
        if (scheme == "http" || scheme == "https") {
            playNetworkStream(uri.toString(), uri.lastPathSegment, saveToLibrary = false)
            return
        }
        viewModelScope.launch {
            val forced = if (mimeType?.startsWith("audio/") == true) MediaType.AUDIO else MediaType.VIDEO
            val imported = mediaRepo.importPickedMedia(listOf(uri), forced)
            if (imported.isNotEmpty()) {
                playerController.playQueue(imported, 0)
            }
        }
    }

    fun playNetworkStream(url: String, title: String?, saveToLibrary: Boolean = true, onStarted: () -> Unit = {}) {
        viewModelScope.launch {
            val validation = httpProvider.validateEndpoint(url)
            validation.onFailure { err ->
                _uiMessages.emit(err.message ?: "Invalid URL")
            }.onSuccess { cleanUrl ->
                val item = if (saveToLibrary) {
                    mediaRepo.saveNetworkStream(cleanUrl, title)
                } else {
                    MediaItemModel(
                        uri = cleanUrl,
                        title = title?.takeIf { it.isNotBlank() } ?: "Network Stream",
                        displayName = title ?: cleanUrl,
                        folderName = "Network Stream",
                        folderPath = "Network Stream",
                        durationMs = 0L,
                        sizeBytes = 0L,
                        dateAddedSec = System.currentTimeMillis() / 1000L,
                        dateModifiedSec = System.currentTimeMillis() / 1000L,
                        mimeType = "video/*",
                        mediaType = MediaType.VIDEO,
                        isNetworkStream = true
                    )
                }
                playerController.playQueue(listOf(item), 0, resumeFromSavedPosition = false)
                onStarted()
            }
        }
    }

    fun playItem(item: MediaItemModel, queue: List<MediaItemModel> = listOf(item)) {
        val idx = queue.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
        playerController.playQueue(queue, idx, resumeFromSavedPosition = true)
    }

    fun playPlaylist(playlistId: Long, items: List<PlaylistItemEntity>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        val mediaMap = allMedia.value.associateBy { it.uri }
        val queue = items.map { pItem ->
            mediaMap[pItem.mediaUri] ?: MediaItemModel(
                uri = pItem.mediaUri,
                title = pItem.title,
                displayName = pItem.title,
                folderName = pItem.folderName,
                folderPath = pItem.folderName,
                durationMs = pItem.durationMs,
                sizeBytes = pItem.sizeBytes,
                dateAddedSec = pItem.addedAt / 1000L,
                dateModifiedSec = pItem.addedAt / 1000L,
                mimeType = if (pItem.mediaType == "AUDIO") "audio/*" else "video/*",
                mediaType = if (pItem.mediaType == "AUDIO") MediaType.AUDIO else MediaType.VIDEO
            )
        }
        playerController.playQueue(queue, startIndex.coerceIn(0, queue.lastIndex))
    }

    fun playVaultItem(item: DecryptedVaultItem, onReady: () -> Unit) {
        viewModelScope.launch {
            val ext = item.mimeType.substringAfter('/', "mp4")
                .filter { it.isLetterOrDigit() }
                .ifBlank { "mp4" }
                .take(6)
            mediaRepo.vaultCryptoManager.decryptVaultFileForPlayback(item.vaultFileName, ext)
                .onSuccess { tempFile ->
                    val uri = Uri.fromFile(tempFile).toString()
                    val model = MediaItemModel(
                        uri = uri,
                        title = item.title,
                        displayName = item.displayName,
                        folderName = "Private Vault",
                        folderPath = "Private Vault",
                        durationMs = item.durationMs,
                        sizeBytes = item.sizeBytes,
                        dateAddedSec = item.dateAddedSec,
                        dateModifiedSec = item.dateAddedSec,
                        mimeType = item.mimeType,
                        mediaType = item.mediaType,
                        isPrivateVault = true
                    )
                    playerController.playQueue(listOf(model), 0, resumeFromSavedPosition = false)
                    onReady()
                }
                .onFailure {
                    _uiMessages.emit(it.message ?: "Failed to decrypt private media")
                }
        }
    }

    fun moveSelectedToVault(items: List<MediaItemModel>) {
        if (items.isEmpty()) return
        val lockable = items.filterNot { it.isNetworkStream }
        if (lockable.isEmpty()) {
            emitUiMessage("Network streams cannot be locked in Private Vault")
            return
        }
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                val activeUri = playerController.uiState.value.currentItem?.uri
                if (activeUri != null && lockable.any { it.uri == activeUri }) {
                    playerController.stopAndClearQueue()
                }
                var moved = 0
                var lastError: Throwable? = null
                val pendingUris = mutableListOf<Uri>()
                val pendingSenders = mutableListOf<android.content.IntentSender>()
                lockable.forEach { item ->
                    mediaRepo.moveItemToPrivateVault(item)
                        .onSuccess { payload ->
                            moved++
                            pendingUris.addAll(payload.mediaStoreUris)
                            pendingSenders.addAll(payload.recoverableSenders)
                        }
                        .onFailure { err ->
                            lastError = err
                        }
                }
                clearSelection()
                mediaRepo.refreshLibrary()
                _storageOverview.value = mediaRepo.computeStorageOverview()
                val consentPayload = com.example.data.repository.MediaRepository.DeleteConsentPayload(
                    mediaStoreUris = pendingUris.distinct(),
                    recoverableSenders = pendingSenders
                )
                if (!consentPayload.isEmpty) {
                    _pendingMediaDeleteRequests.emit(consentPayload)
                }
                if (moved > 0) {
                    _uiMessages.emit("Locked $moved item(s) in Private Vault")
                } else {
                    _uiMessages.emit(lastError?.message ?: "Failed to lock selected video")
                }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun encryptPickedFilesToVault(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                val (count, consentPayload, lastError) = mediaRepo.encryptPickedUrisToVault(uris)
                mediaRepo.refreshLibrary()
                _storageOverview.value = mediaRepo.computeStorageOverview()
                if (!consentPayload.isEmpty) {
                    _pendingMediaDeleteRequests.emit(consentPayload)
                }
                if (count > 0) {
                    _uiMessages.emit("Locked $count file(s) in Private Vault")
                } else {
                    _uiMessages.emit(lastError?.message ?: "Failed to lock selected file(s)")
                }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun restoreFromVault(item: DecryptedVaultItem) {
        viewModelScope.launch {
            mediaRepo.restoreFromVault(item)
                .onSuccess {
                    _storageOverview.value = mediaRepo.computeStorageOverview()
                    _uiMessages.emit("Restored \"${item.title}\" to normal library")
                }
                .onFailure { err ->
                    _uiMessages.emit(err.message ?: "Failed to restore private video")
                }
        }
    }

    fun removeFromVault(item: DecryptedVaultItem) {
        viewModelScope.launch {
            mediaRepo.removeFromVault(item.uri, item.vaultFileName)
            _storageOverview.value = mediaRepo.computeStorageOverview()
            _uiMessages.emit("Deleted \"${item.title}\" from Private Vault")
        }
    }

    fun toggleFavorite(item: MediaItemModel) {
        viewModelScope.launch {
            mediaRepo.toggleFavorite(item)
        }
    }

    fun addFavoritesForSelection(items: List<MediaItemModel>) {
        viewModelScope.launch {
            items.forEach { if (!it.isFavorite) mediaRepo.toggleFavorite(it) }
            clearSelection()
            _uiMessages.emit("Added ${items.size} item(s) to Favorites")
        }
    }

    fun renameMedia(item: MediaItemModel, newName: String) {
        viewModelScope.launch {
            mediaRepo.renameMedia(item, newName)
                .onSuccess { _uiMessages.emit("Renamed to $newName") }
                .onFailure { _uiMessages.emit(it.message ?: "Rename not supported by source provider") }
        }
    }

    fun deleteMediaItems(items: List<MediaItemModel>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                val activeUri = playerController.uiState.value.currentItem?.uri
                if (activeUri != null && items.any { it.uri == activeUri }) {
                    playerController.stopAndClearQueue()
                }
                val result = mediaRepo.deleteMediaBatch(items)
                clearSelection()
                _storageOverview.value = mediaRepo.computeStorageOverview()
                if (!result.consentPayload.isEmpty) {
                    _pendingMediaDeleteRequests.emit(result.consentPayload)
                }
                if (result.immediateCount > 0) {
                    _uiMessages.emit("Deleted ${result.immediateCount} item(s)")
                } else if (result.consentPayload.isEmpty) {
                    _uiMessages.emit(result.errorMessage ?: "Unable to delete selected item(s)")
                }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun onDeleteConsentResult(
        approved: Boolean,
        reason: com.example.data.repository.MediaRepository.DeleteConsentReason,
        targetRecordUris: List<String>
    ) {
        viewModelScope.launch {
            when (reason) {
                com.example.data.repository.MediaRepository.DeleteConsentReason.VAULT_LOCK -> {
                    mediaRepo.refreshLibrary()
                    _storageOverview.value = mediaRepo.computeStorageOverview()
                    if (approved) {
                        _uiMessages.emit("Video locked and hidden from device gallery")
                    } else {
                        _uiMessages.emit("Hidden inside FREE VIDEO Vault (gallery copy kept)")
                    }
                }
                com.example.data.repository.MediaRepository.DeleteConsentReason.PERMANENT_DELETE -> {
                    if (approved) {
                        mediaRepo.finalizeApprovedDeletes(targetRecordUris)
                        _storageOverview.value = mediaRepo.computeStorageOverview()
                        _uiMessages.emit("Deleted from device")
                    } else {
                        mediaRepo.refreshLibrary()
                        _uiMessages.emit("Delete cancelled")
                    }
                }
            }
        }
    }

    fun buildShareIntent(items: List<MediaItemModel>): Intent? {
        if (items.isEmpty()) return null
        val uris = ArrayList<Uri>()
        items.forEach { item ->
            val parsed = Uri.parse(item.uri)
            if (parsed.scheme == "file") {
                runCatching {
                    val file = java.io.File(parsed.path!!)
                    uris.add(FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file))
                }
            } else if (!item.isNetworkStream) {
                uris.add(parsed)
            }
        }
        if (uris.isEmpty()) return null
        return if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    // Selection helpers
    fun toggleSelection(uri: String) {
        val current = _selectedUris.value
        _selectedUris.value = if (uri in current) current - uri else current + uri
    }

    fun selectAll(items: List<MediaItemModel>) {
        _selectedUris.value = items.map { it.uri }.toSet()
    }

    fun clearSelection() {
        _selectedUris.value = emptySet()
    }

    // Playlist operations
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>> =
        mediaRepo.observePlaylistItems(playlistId)

    fun createPlaylist(name: String, initialItems: List<MediaItemModel> = emptyList()) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = mediaRepo.createPlaylist(name)
            if (initialItems.isNotEmpty()) {
                mediaRepo.addItemsToPlaylist(id, initialItems)
            }
            clearSelection()
            _uiMessages.emit("Playlist \"$name\" saved")
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { mediaRepo.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { mediaRepo.deletePlaylist(playlistId) }
    }

    fun addItemsToPlaylist(playlistId: Long, items: List<MediaItemModel>) {
        viewModelScope.launch {
            mediaRepo.addItemsToPlaylist(playlistId, items)
            clearSelection()
            _uiMessages.emit("Added ${items.size} item(s) to playlist")
        }
    }

    fun removePlaylistItem(itemId: Long) {
        viewModelScope.launch { mediaRepo.removePlaylistItem(itemId) }
    }

    fun movePlaylistItem(playlistId: Long, items: List<PlaylistItemEntity>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in items.indices || toIndex !in items.indices) return
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            mediaRepo.reorderPlaylist(playlistId, mutable.map { it.id })
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            mediaRepo.clearHistory()
            _uiMessages.emit("Watch history cleared")
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val cleared = mediaRepo.clearAppCache()
            _storageOverview.value = mediaRepo.computeStorageOverview()
            _uiMessages.emit("Cleared ${com.example.util.Formatters.formatFileSize(cleared)} cache")
        }
    }

    // Preferences updates
    fun saveThemeConfig(config: ThemeConfig) {
        viewModelScope.launch {
            prefsRepo.saveThemeConfig(config)
            _uiMessages.emit("Theme saved")
        }
    }

    fun setLayoutMode(mode: LayoutMode) {
        viewModelScope.launch { prefsRepo.setLayoutMode(mode) }
    }

    fun setSort(field: SortField, order: SortOrder) {
        viewModelScope.launch { prefsRepo.setSort(field, order) }
    }

    fun setAppLanguage(langTag: String) {
        viewModelScope.launch {
            prefsRepo.setAppLanguage(langTag)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langTag))
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAppLockEnabled(enabled) }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBiometricEnabled(enabled) }
    }

    fun updatePlayerSettings(
        speed: Float = preferences.value.playbackSpeed,
        aspect: AspectRatioMode = preferences.value.aspectRatioMode,
        resume: Boolean = preferences.value.resumePlayback,
        bgAudio: Boolean = preferences.value.backgroundAudioForVideo,
        autoPip: Boolean = preferences.value.autoEnterPip,
        seekStepSec: Int = preferences.value.seekStepSeconds
    ) {
        viewModelScope.launch {
            prefsRepo.setPlayerSettings(speed, aspect, resume, bgAudio, autoPip, seekStepSec)
            playerController.setPlaybackSpeed(speed)
        }
    }

    fun updateGestureSettings(
        brightness: Boolean = preferences.value.brightnessGestureEnabled,
        volume: Boolean = preferences.value.volumeGestureEnabled,
        doubleTapSeek: Boolean = preferences.value.doubleTapSeekEnabled
    ) {
        viewModelScope.launch { prefsRepo.setGestureSettings(brightness, volume, doubleTapSeek) }
    }

    fun updateSubtitleSettings(
        enabled: Boolean = preferences.value.subtitlesEnabled,
        sizeSp: Float = preferences.value.subtitleSizeSp,
        colorArgb: Long = preferences.value.subtitleColorArgb,
        bottomPad: Float = preferences.value.subtitleBottomPaddingFraction,
        delayMs: Long = preferences.value.subtitleDelayMs
    ) {
        viewModelScope.launch {
            prefsRepo.setSubtitleSettings(enabled, sizeSp, colorArgb, bottomPad, delayMs)
        }
    }

    fun importExternalSubtitle(uri: Uri) {
        viewModelScope.launch {
            playerController.loadExternalSubtitle(uri)
                .onSuccess { name -> _uiMessages.emit("Loaded subtitle: $name") }
                .onFailure { err -> _uiMessages.emit(err.message ?: "Failed to parse subtitle") }
        }
    }

    fun selectAudioTrack(option: TrackOptionUi) = playerController.selectAudioTrack(option)
    fun selectSubtitleTrack(option: TrackOptionUi?) = playerController.selectSubtitleTrack(option)
    fun selectVideoQuality(option: TrackOptionUi?) = playerController.selectVideoQuality(option)

    private fun sortMedia(items: List<MediaItemModel>, field: SortField, order: SortOrder): List<MediaItemModel> {
        val comparator: Comparator<MediaItemModel> = when (field) {
            SortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE -> compareBy { it.dateAddedSec }
            SortField.SIZE -> compareBy { it.sizeBytes }
            SortField.DURATION -> compareBy { it.durationMs }
        }
        return if (order == SortOrder.ASC) items.sortedWith(comparator) else items.sortedWith(comparator.reversed())
    }

    override fun onCleared() {
        playerController.saveCurrentProgress()
        super.onCleared()
    }
}
