package com.example.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.FreeVideoDatabase
import com.example.data.local.ImportedMediaEntity
import com.example.data.local.MediaRecordEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SafTreeEntity
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.FileBrowserEntry
import com.example.data.model.FolderSummary
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PlaylistWithCount
import com.example.data.model.StorageOverview
import com.example.security.VaultCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File

class MediaRepository(
    private val context: Context,
    private val database: FreeVideoDatabase,
    private val scanner: MediaDiscoveryScanner,
    val vaultCryptoManager: VaultCryptoManager
) {
    private val recordDao = database.mediaRecordDao()
    private val playlistDao = database.playlistDao()
    private val sourcesDao = database.librarySourcesDao()

    private val scannedItems = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val scannedFolders = MutableStateFlow<List<FolderSummary>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: Flow<Boolean> = _isScanning

    enum class DeleteConsentReason { VAULT_LOCK, PERMANENT_DELETE }

    data class DeleteConsentPayload(
        val mediaStoreUris: List<Uri> = emptyList(),
        val recoverableSenders: List<IntentSender> = emptyList(),
        val reason: DeleteConsentReason = DeleteConsentReason.VAULT_LOCK,
        val targetRecordUris: List<String> = emptyList()
    ) {
        val isEmpty: Boolean get() = mediaStoreUris.isEmpty() && recoverableSenders.isEmpty()
    }

    data class DeleteMediaBatchResult(
        val immediateCount: Int,
        val consentPayload: DeleteConsentPayload,
        val errorMessage: String? = null
    )

    private fun buildVaultExclusionSet(records: List<MediaRecordEntity>): Set<String> = buildSet {
        records.filter { it.isPrivateVault }.forEach { rec ->
            add(rec.uri)
            rec.sourceUri
                ?.split('|')
                ?.filter { it.isNotBlank() }
                ?.forEach { add(it) }
        }
    }

    private fun isUriLockedInVault(uri: String, vaultSet: Set<String>): Boolean {
        if (vaultSet.isEmpty()) return false
        return uri in vaultSet || vaultCryptoManager.digestSourceUri(uri) in vaultSet
    }

    val allMediaFlow: Flow<List<MediaItemModel>> = combine(
        scannedItems,
        recordDao.observeAllRecords()
    ) { items, records ->
        val recordMap = records.associateBy { it.uri }
        val vaultSet = buildVaultExclusionSet(records)
        items
            .filterNot { isUriLockedInVault(it.uri, vaultSet) }
            .map { item ->
                val rec = recordMap[item.uri]
                if (rec != null) {
                    item.copy(
                        lastPositionMs = rec.lastPositionMs,
                        isFavorite = rec.isFavorite,
                        lastPlayedAt = rec.lastPlayedAt,
                        subtitleUri = rec.subtitleUri,
                        durationMs = if (item.durationMs > 0L) item.durationMs else rec.durationMs
                    )
                } else {
                    item
                }
            }
    }

    val foldersFlow: Flow<List<FolderSummary>> = combine(
        scannedFolders,
        allMediaFlow
    ) { folders, publicMedia ->
        folders.mapNotNull { folder ->
            val matching = publicMedia.filter {
                it.folderPath == folder.path || it.folderName == folder.name
            }
            if (matching.isEmpty() && !folder.isSafTree) {
                null
            } else {
                val previewVideo = matching.firstOrNull { it.mediaType == MediaType.VIDEO }
                folder.copy(
                    itemCount = matching.size,
                    totalSizeBytes = matching.sumOf { it.sizeBytes },
                    previewUri = previewVideo?.uri ?: matching.firstOrNull()?.uri ?: folder.previewUri
                )
            }
        }
    }

    val favoritesFlow: Flow<List<MediaItemModel>> = combine(
        allMediaFlow,
        recordDao.observeFavorites(),
        recordDao.observeVaultItems()
    ) { allMedia, favRecords, vaultRecords ->
        val mediaMap = allMedia.associateBy { it.uri }
        val vaultSet = buildVaultExclusionSet(vaultRecords)
        favRecords
            .filterNot { isUriLockedInVault(it.uri, vaultSet) }
            .map { rec ->
                mediaMap[rec.uri] ?: rec.toMediaItemModel()
            }
    }

    val watchHistoryFlow: Flow<List<MediaItemModel>> = combine(
        allMediaFlow,
        recordDao.observeWatchHistory(),
        recordDao.observeVaultItems()
    ) { allMedia, history, vaultRecords ->
        val mediaMap = allMedia.associateBy { it.uri }
        val vaultSet = buildVaultExclusionSet(vaultRecords)
        history
            .filterNot { isUriLockedInVault(it.uri, vaultSet) }
            .map { rec ->
                mediaMap[rec.uri] ?: rec.toMediaItemModel()
            }
    }

    val vaultItemsFlow: Flow<List<MediaRecordEntity>> = recordDao.observeVaultItems()

    companion object {
        const val AUTO_AUDIO_PLAYLIST_ID = -1L
    }

    val playlistsFlow: Flow<List<PlaylistWithCount>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistItems(),
        allMediaFlow,
        recordDao.observeVaultItems()
    ) { playlists, items, allMedia, vaultRecords ->
        val vaultSet = buildVaultExclusionSet(vaultRecords)
        val audioItems = allMedia.filter { it.mediaType == MediaType.AUDIO }
        val autoAudioPlaylist = if (audioItems.isNotEmpty()) {
            listOf(
                PlaylistWithCount(
                    id = AUTO_AUDIO_PLAYLIST_ID,
                    name = "All Audio",
                    itemCount = audioItems.size,
                    totalDurationMs = audioItems.sumOf { it.durationMs },
                    coverUri = audioItems.firstOrNull()?.artworkUri ?: audioItems.firstOrNull()?.uri,
                    updatedAt = audioItems.maxOfOrNull { it.dateModifiedSec } ?: 0L
                )
            )
        } else {
            emptyList()
        }

        val grouped = items
            .filterNot { isUriLockedInVault(it.mediaUri, vaultSet) }
            .groupBy { it.playlistId }
        val customPlaylists = playlists.map { pl ->
            val plItems = grouped[pl.id].orEmpty()
            PlaylistWithCount(
                id = pl.id,
                name = pl.name,
                itemCount = plItems.size,
                totalDurationMs = plItems.sumOf { it.durationMs },
                coverUri = plItems.firstOrNull()?.mediaUri,
                updatedAt = pl.updatedAt
            )
        }
        autoAudioPlaylist + customPlaylists
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>> =
        if (playlistId == AUTO_AUDIO_PLAYLIST_ID) {
            combine(allMediaFlow, kotlinx.coroutines.flow.flowOf(Unit)) { media, _ ->
                media.filter { it.mediaType == MediaType.AUDIO }
                    .mapIndexed { idx, track ->
                        PlaylistItemEntity(
                            id = (idx + 1).toLong(),
                            playlistId = AUTO_AUDIO_PLAYLIST_ID,
                            mediaUri = track.uri,
                            title = track.title,
                            folderName = track.folderName,
                            durationMs = track.durationMs,
                            sizeBytes = track.sizeBytes,
                            mediaType = MediaType.AUDIO.name,
                            positionOrder = idx,
                            addedAt = track.dateAddedSec * 1000L
                        )
                    }
            }
        } else {
            combine(
                playlistDao.observeItemsForPlaylist(playlistId),
                recordDao.observeVaultItems()
            ) { items, vaultRecords ->
                val vaultSet = buildVaultExclusionSet(vaultRecords)
                items.filterNot { isUriLockedInVault(it.mediaUri, vaultSet) }
            }
        }

    suspend fun refreshLibrary() {
        _isScanning.value = true
        try {
            val trees = sourcesDao.getSafTreesOnce()
            val imported = sourcesDao.getImportedMediaOnce()
            val result = scanner.scanAllAccessibleMedia(trees, imported)
            scannedItems.value = result.items
            scannedFolders.value = result.folders
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun listSafDirectoryEntries(directoryUri: Uri): List<FileBrowserEntry> {
        val existing = allMediaFlow.first().associateBy { it.uri }
        val vaultRecords = recordDao.observeVaultItems().first()
        val vaultSet = buildVaultExclusionSet(vaultRecords)
        return scanner.listSafDirectoryEntries(directoryUri, existing)
            .filterNot { !it.isDirectory && isUriLockedInVault(it.uri, vaultSet) }
    }

    suspend fun addSafFolderTree(treeUri: Uri) {
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.onFailure {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val doc = DocumentFile.fromTreeUri(context, treeUri)
            val name = doc?.name ?: "Folder"
            sourcesDao.insertSafTree(SafTreeEntity(treeUri = treeUri.toString(), displayName = name))
        }
        refreshLibrary()
    }

    suspend fun removeSafFolderTree(treeUri: String) {
        sourcesDao.deleteSafTree(treeUri)
        refreshLibrary()
    }

    suspend fun importPickedMedia(uris: List<Uri>, forcedType: MediaType? = null): List<MediaItemModel> {
        val importedList = mutableListOf<MediaItemModel>()
        withContext(Dispatchers.IO) {
            for (uri in uris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val entity = scanner.inspectSingleUri(uri, forcedType)
                if (entity != null) {
                    sourcesDao.insertImportedMedia(entity)
                    importedList.add(
                        MediaItemModel(
                            uri = entity.uri,
                            title = entity.title,
                            displayName = entity.title,
                            folderName = entity.folderName,
                            folderPath = entity.folderName,
                            durationMs = entity.durationMs,
                            sizeBytes = entity.sizeBytes,
                            dateAddedSec = entity.dateAddedSec,
                            dateModifiedSec = entity.dateAddedSec,
                            mimeType = entity.mimeType,
                            resolution = entity.resolution,
                            mediaType = if (entity.mediaType == "AUDIO") MediaType.AUDIO else MediaType.VIDEO,
                            isSafDocument = true
                        )
                    )
                }
            }
        }
        refreshLibrary()
        return importedList
    }

    suspend fun saveNetworkStream(url: String, title: String?): MediaItemModel {
        val cleanTitle = title?.takeIf { it.isNotBlank() }
            ?: Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() }
            ?: "Network Stream"
        val entity = ImportedMediaEntity(
            uri = url,
            title = cleanTitle,
            mimeType = "video/*",
            sizeBytes = 0L,
            durationMs = 0L,
            mediaType = MediaType.VIDEO.name,
            folderName = "Network Streams",
            isNetworkStream = true
        )
        sourcesDao.insertImportedMedia(entity)
        refreshLibrary()
        return MediaItemModel(
            uri = url,
            title = cleanTitle,
            displayName = cleanTitle,
            folderName = "Network Streams",
            folderPath = "Network Streams",
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = entity.dateAddedSec,
            dateModifiedSec = entity.dateAddedSec,
            mimeType = "video/*",
            mediaType = MediaType.VIDEO,
            isNetworkStream = true
        )
    }

    suspend fun recordPlaybackProgress(
        item: MediaItemModel,
        positionMs: Long,
        durationMs: Long
    ) {
        val existing = recordDao.getByUri(item.uri)
        val now = System.currentTimeMillis()
        if (existing != null) {
            recordDao.updatePlaybackPosition(item.uri, positionMs, durationMs, now)
        } else {
            recordDao.upsert(
                MediaRecordEntity(
                    uri = item.uri,
                    title = item.title,
                    mediaType = item.mediaType.name,
                    folderName = item.folderName,
                    durationMs = durationMs.coerceAtLeast(item.durationMs),
                    sizeBytes = item.sizeBytes,
                    mimeType = item.mimeType,
                    lastPositionMs = positionMs,
                    lastPlayedAt = now,
                    playCount = 1,
                    isFavorite = item.isFavorite,
                    isNetworkStream = item.isNetworkStream
                )
            )
        }
    }

    suspend fun toggleFavorite(item: MediaItemModel) {
        val existing = recordDao.getByUri(item.uri)
        if (existing != null) {
            recordDao.setFavorite(item.uri, !existing.isFavorite)
        } else {
            recordDao.upsert(
                MediaRecordEntity(
                    uri = item.uri,
                    title = item.title,
                    mediaType = item.mediaType.name,
                    folderName = item.folderName,
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    mimeType = item.mimeType,
                    isFavorite = true,
                    isNetworkStream = item.isNetworkStream
                )
            )
        }
    }

    suspend fun saveSubtitleForMedia(mediaUri: String, subtitleUri: String?, delayMs: Long) {
        val existing = recordDao.getByUri(mediaUri)
        if (existing != null) {
            recordDao.updateSubtitleConfig(mediaUri, subtitleUri, delayMs)
        } else {
            recordDao.upsert(
                MediaRecordEntity(
                    uri = mediaUri,
                    title = Uri.parse(mediaUri).lastPathSegment ?: "Media",
                    subtitleUri = subtitleUri,
                    subtitleDelayMs = delayMs
                )
            )
        }
    }

    suspend fun clearHistory() {
        recordDao.clearWatchHistory()
    }

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        if (playlistId == AUTO_AUDIO_PLAYLIST_ID) return
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        if (playlistId == AUTO_AUDIO_PLAYLIST_ID) return
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addItemsToPlaylist(playlistId: Long, items: List<MediaItemModel>) {
        if (playlistId == AUTO_AUDIO_PLAYLIST_ID) return
        val startOrder = playlistDao.getMaxOrder(playlistId) + 1
        val entities = items.mapIndexed { index, item ->
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaUri = item.uri,
                title = item.title,
                durationMs = item.durationMs,
                mediaType = item.mediaType.name,
                sizeBytes = item.sizeBytes,
                folderName = item.folderName,
                positionOrder = startOrder + index
            )
        }
        playlistDao.insertPlaylistItems(entities)
    }

    suspend fun removePlaylistItem(itemId: Long) {
        playlistDao.deletePlaylistItem(itemId)
    }

    suspend fun reorderPlaylist(playlistId: Long, orderedItemIds: List<Long>) {
        if (playlistId == AUTO_AUDIO_PLAYLIST_ID) return
        playlistDao.reorderPlaylistItems(playlistId, orderedItemIds)
    }

    suspend fun renameMedia(item: MediaItemModel, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(item.uri)
            if (item.isNetworkStream) {
                sourcesDao.renameImportedMedia(item.uri, newName)
            } else if (DocumentsContract.isDocumentUri(context, uri)) {
                val renamedUri = DocumentsContract.renameDocument(context.contentResolver, uri, newName)
                if (renamedUri == null) error("Document provider refused rename")
            } else {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
                    put(MediaStore.MediaColumns.TITLE, newName.substringBeforeLast('.'))
                }
                val rows = context.contentResolver.update(uri, values, null, null)
                if (rows == 0) {
                    sourcesDao.renameImportedMedia(item.uri, newName)
                }
            }
            refreshLibrary()
        }
    }

    suspend fun deleteMedia(item: MediaItemModel): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val res = deleteMediaBatch(listOf(item))
            if (res.immediateCount == 0 && res.consentPayload.isEmpty && res.errorMessage != null) {
                error(res.errorMessage)
            }
        }
    }

    suspend fun deleteMediaBatch(items: List<MediaItemModel>): DeleteMediaBatchResult = withContext(Dispatchers.IO) {
        var immediateCount = 0
        val pendingUris = mutableListOf<Uri>()
        val pendingSenders = mutableListOf<IntentSender>()
        val pendingRecordUris = mutableListOf<String>()
        var lastError: String? = null

        for (item in items) {
            if (item.isNetworkStream) {
                sourcesDao.deleteImportedMedia(item.uri)
                recordDao.deleteByUri(item.uri)
                scannedItems.update { list -> list.filterNot { it.uri == item.uri } }
                immediateCount++
                continue
            }

            val sourceUri = Uri.parse(item.uri)
            val resolvedMediaStore = resolveUnderlyingMediaStoreUri(
                uri = sourceUri,
                displayNameHint = item.displayName,
                sizeBytesHint = item.sizeBytes,
                isVideoHint = item.mediaType == MediaType.VIDEO
            )
            val matchedUris = listOfNotNull(sourceUri, resolvedMediaStore)
                .distinctBy { it.toString() }

            var deletedLocally = false
            // Try direct file or writable SAF document deletion first
            if (sourceUri.scheme == "file") {
                deletedLocally = sourceUri.path?.let {
                    runCatching {
                        val f = File(it)
                        !f.exists() || f.delete()
                    }.getOrDefault(false)
                } ?: false
            } else if (DocumentsContract.isDocumentUri(context, sourceUri) &&
                sourceUri.authority != "com.android.providers.media.documents"
            ) {
                deletedLocally = runCatching {
                    DocumentsContract.deleteDocument(context.contentResolver, sourceUri)
                }.getOrDefault(false)
            }

            if (deletedLocally) {
                // Best-effort cleanup of MediaStore index if a matching MediaStore row exists
                resolvedMediaStore?.let { msUri ->
                    runCatching { context.contentResolver.delete(msUri, null, null) }
                }
                val matchedStrs = matchedUris.map { it.toString() }.toSet()
                matchedStrs.forEach { uriStr ->
                    sourcesDao.deleteImportedMedia(uriStr)
                    recordDao.deleteByUri(uriStr)
                }
                scannedItems.update { list -> list.filterNot { it.uri in matchedStrs } }
                immediateCount++
                continue
            }

            // Otherwise handle MediaStore deletion (immediate on <Q or owned files, consent prompt on Q/R+)
            val msTargets = matchedUris.filter { isStandardMediaStoreItemUri(it) }
            if (msTargets.isNotEmpty()) {
                val consent = tryDeleteOriginalSources(msTargets)
                if (consent.isEmpty) {
                    // Check if at least one MediaStore row was removed immediately
                    val stillExists = msTargets.any { mediaStoreRowExists(it) }
                    if (!stillExists) {
                        val matchedStrs = matchedUris.map { it.toString() }.toSet()
                        matchedStrs.forEach { uriStr ->
                            sourcesDao.deleteImportedMedia(uriStr)
                            recordDao.deleteByUri(uriStr)
                        }
                        scannedItems.update { list -> list.filterNot { it.uri in matchedStrs } }
                        immediateCount++
                    } else {
                        lastError = "Storage permission required to delete \"${item.title}\""
                    }
                } else {
                    pendingUris.addAll(consent.mediaStoreUris)
                    pendingSenders.addAll(consent.recoverableSenders)
                    matchedUris.forEach { pendingRecordUris.add(it.toString()) }
                }
            } else {
                // Imported/app-external fallback when no underlying MediaStore or writable SAF file exists
                val removedImport = runCatching {
                    sourcesDao.deleteImportedMedia(item.uri)
                    recordDao.deleteByUri(item.uri)
                    true
                }.getOrDefault(false)
                if (removedImport && item.isSafDocument) {
                    scannedItems.update { list -> list.filterNot { it.uri == item.uri } }
                    immediateCount++
                } else {
                    lastError = "Unable to delete \"${item.title}\" from source provider"
                }
            }
        }

        if (immediateCount > 0) {
            refreshLibrary()
        }

        DeleteMediaBatchResult(
            immediateCount = immediateCount,
            consentPayload = DeleteConsentPayload(
                mediaStoreUris = pendingUris.distinct(),
                recoverableSenders = pendingSenders,
                reason = DeleteConsentReason.PERMANENT_DELETE,
                targetRecordUris = pendingRecordUris.distinct()
            ),
            errorMessage = lastError
        )
    }

    suspend fun finalizeApprovedDeletes(uris: List<String>) = withContext(Dispatchers.IO) {
        if (uris.isNotEmpty()) {
            val uriSet = uris.toSet()
            uriSet.forEach { uriStr ->
                sourcesDao.deleteImportedMedia(uriStr)
                recordDao.deleteByUri(uriStr)
            }
            scannedItems.update { list -> list.filterNot { it.uri in uriSet } }
        }
        refreshLibrary()
    }

    suspend fun moveItemToPrivateVault(item: MediaItemModel): Result<DeleteConsentPayload> = withContext(Dispatchers.IO) {
        val sourceUri = Uri.parse(item.uri)
        val result = vaultCryptoManager.encryptUriToVault(sourceUri)
        result.map { file ->
            val resolvedMediaStore = resolveUnderlyingMediaStoreUri(
                uri = sourceUri,
                displayNameHint = item.displayName,
                sizeBytesHint = item.sizeBytes,
                isVideoHint = item.mediaType == MediaType.VIDEO
            )
            val matchedUris = listOfNotNull(sourceUri, resolvedMediaStore)
                .distinctBy { it.toString() }
            val sourceDigests = matchedUris
                .map { vaultCryptoManager.digestSourceUri(it.toString()) }
                .distinct()
                .joinToString("|")

            val encryptedMeta = vaultCryptoManager.encryptMetadata(
                VaultCryptoManager.VaultMetadataPayload(
                    title = item.title,
                    displayName = item.displayName,
                    folderName = item.folderName,
                    mimeType = item.mimeType,
                    durationMs = item.durationMs,
                    mediaType = item.mediaType.name
                )
            )
            recordDao.upsert(
                MediaRecordEntity(
                    uri = "vault://${file.name}",
                    title = "Locked Media",
                    mediaType = item.mediaType.name,
                    folderName = "Private Vault",
                    durationMs = 0L,
                    sizeBytes = file.length(),
                    mimeType = "application/octet-stream",
                    isPrivateVault = true,
                    vaultFileName = file.name,
                    sourceUri = sourceDigests,
                    encryptedMetadata = encryptedMeta
                )
            )
            matchedUris.forEach { target ->
                val uriStr = target.toString()
                recordDao.deleteByUri(uriStr)
                sourcesDao.deleteImportedMedia(uriStr)
            }
            val matchedSet = matchedUris.map { it.toString() }.toSet()
            scannedItems.update { list -> list.filterNot { it.uri in matchedSet } }

            tryDeleteOriginalSources(matchedUris)
        }
    }

    suspend fun encryptPickedUrisToVault(uris: List<Uri>): Triple<Int, DeleteConsentPayload, Throwable?> {
        var encryptedCount = 0
        val pendingUris = mutableListOf<Uri>()
        val pendingSenders = mutableListOf<IntentSender>()
        var lastError: Throwable? = null
        withContext(Dispatchers.IO) {
            for (uri in uris) {
                val inspected = scanner.inspectSingleUri(uri)
                val (queriedName, queriedSize) = queryOpenableNameAndSize(uri)
                val result = vaultCryptoManager.encryptUriToVault(uri)
                result.onSuccess { file ->
                    val realTitle = inspected?.title ?: queriedName?.substringBeforeLast('.') ?: uri.lastPathSegment ?: "Locked Media"
                    val realDisplay = queriedName ?: uri.lastPathSegment?.takeIf { '.' in it } ?: "$realTitle.mp4"
                    val realMime = inspected?.mimeType ?: context.contentResolver.getType(uri) ?: "video/mp4"
                    val realType = inspected?.mediaType ?: if (realMime.startsWith("audio/")) MediaType.AUDIO.name else MediaType.VIDEO.name
                    val resolvedMediaStore = resolveUnderlyingMediaStoreUri(
                        uri = uri,
                        displayNameHint = realDisplay,
                        sizeBytesHint = inspected?.sizeBytes ?: queriedSize,
                        isVideoHint = realType != MediaType.AUDIO.name
                    )
                    val matchedUris = listOfNotNull(uri, resolvedMediaStore)
                        .distinctBy { it.toString() }
                    val sourceDigests = matchedUris
                        .map { vaultCryptoManager.digestSourceUri(it.toString()) }
                        .distinct()
                        .joinToString("|")

                    val encryptedMeta = vaultCryptoManager.encryptMetadata(
                        VaultCryptoManager.VaultMetadataPayload(
                            title = realTitle,
                            displayName = realDisplay,
                            folderName = inspected?.folderName ?: "Private Vault",
                            mimeType = realMime,
                            durationMs = inspected?.durationMs ?: 0L,
                            mediaType = realType
                        )
                    )
                    recordDao.upsert(
                        MediaRecordEntity(
                            uri = "vault://${file.name}",
                            title = "Locked Media",
                            mediaType = realType,
                            folderName = "Private Vault",
                            durationMs = 0L,
                            sizeBytes = file.length(),
                            mimeType = "application/octet-stream",
                            isPrivateVault = true,
                            vaultFileName = file.name,
                            sourceUri = sourceDigests,
                            encryptedMetadata = encryptedMeta
                        )
                    )
                    matchedUris.forEach { target ->
                        val uriStr = target.toString()
                        recordDao.deleteByUri(uriStr)
                        sourcesDao.deleteImportedMedia(uriStr)
                    }
                    val matchedSet = matchedUris.map { it.toString() }.toSet()
                    scannedItems.update { list -> list.filterNot { it.uri in matchedSet } }

                    val deletePayload = tryDeleteOriginalSources(matchedUris)
                    pendingUris.addAll(deletePayload.mediaStoreUris)
                    pendingSenders.addAll(deletePayload.recoverableSenders)
                    encryptedCount++
                }.onFailure { err ->
                    lastError = err
                }
            }
        }
        return Triple(
            encryptedCount,
            DeleteConsentPayload(pendingUris.distinct(), pendingSenders),
            lastError
        )
    }

    private fun tryDeleteOriginalSources(targets: List<Uri>): DeleteConsentPayload {
        val pendingUris = mutableListOf<Uri>()
        val pendingSenders = mutableListOf<IntentSender>()
        for (sourceUri in targets) {
            when {
                sourceUri.scheme == "file" -> {
                    sourceUri.path?.let { runCatching { File(it).delete() } }
                }
                isStandardMediaStoreItemUri(sourceUri) -> {
                    try {
                        val deletedRows = context.contentResolver.delete(sourceUri, null, null)
                        if (deletedRows <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            pendingUris.add(sourceUri)
                        }
                    } catch (sec: SecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            pendingUris.add(sourceUri)
                        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                            pendingSenders.add(sec.userAction.actionIntent.intentSender)
                        }
                    } catch (_: Throwable) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            pendingUris.add(sourceUri)
                        }
                    }
                }
                DocumentsContract.isDocumentUri(context, sourceUri) &&
                    sourceUri.authority != "com.android.providers.media.documents" -> {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, sourceUri) }
                }
            }
        }
        return DeleteConsentPayload(pendingUris.distinct(), pendingSenders)
    }

    private fun isStandardMediaStoreItemUri(uri: Uri): Boolean {
        if (uri.authority != MediaStore.AUTHORITY) return false
        val path = uri.path ?: return false
        // Exclude Android Photo Picker URIs (createDeleteRequest rejects them)
        if (path.contains("picker", ignoreCase = true)) return false
        return uri.lastPathSegment?.toLongOrNull() != null
    }

    private fun resolveUnderlyingMediaStoreUri(
        uri: Uri,
        displayNameHint: String?,
        sizeBytesHint: Long,
        isVideoHint: Boolean?
    ): Uri? {
        if (isStandardMediaStoreItemUri(uri)) return uri

        // 1. Resolve MediaDocumentsProvider ("video:123" / "audio:123")
        if (uri.authority == "com.android.providers.media.documents" && DocumentsContract.isDocumentUri(context, uri)) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (!docId.isNullOrBlank() && ':' in docId) {
                val type = docId.substringBefore(':')
                val id = docId.substringAfter(':').toLongOrNull()
                if (id != null) {
                    val collection = when (type) {
                        "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                        else -> null
                    }
                    if (collection != null) {
                        val candidate = ContentUris.withAppendedId(collection, id)
                        if (mediaStoreRowExists(candidate)) return candidate
                    }
                }
            }
        }

        // 2. Resolve Photo Picker URI with embedded "/media/<id>"
        if (uri.authority == MediaStore.AUTHORITY && uri.path?.contains("picker", ignoreCase = true) == true) {
            val id = uri.lastPathSegment?.toLongOrNull()
            if (id != null) {
                val collection = if (isVideoHint == false) {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val candidate = ContentUris.withAppendedId(collection, id)
                if (mediaStoreRowExists(candidate)) return candidate
            }
        }

        // 3. Fallback lookup by DISPLAY_NAME + SIZE in MediaStore
        val (queriedName, queriedSize) = queryOpenableNameAndSize(uri)
        val name = (displayNameHint?.takeIf { it.isNotBlank() } ?: queriedName)
            ?.substringAfterLast('/')
        val size = if (sizeBytesHint > 0L) sizeBytesHint else queriedSize
        if (name.isNullOrBlank()) return null

        val collections = when (isVideoHint) {
            true -> listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            false -> listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
            null -> listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        }

        for (collection in collections) {
            val selection = if (size > 0L) {
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?"
            } else {
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            }
            val args = if (size > 0L) arrayOf(name, size.toString()) else arrayOf(name)
            runCatching {
                context.contentResolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    selection,
                    args,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        return ContentUris.withAppendedId(collection, id)
                    }
                }
            }
        }
        return null
    }

    private fun mediaStoreRowExists(uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID),
                null,
                null,
                null
            )?.use { it.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    private fun queryOpenableNameAndSize(uri: Uri): Pair<String?, Long> {
        if (uri.scheme == "file") {
            val file = uri.path?.let { File(it) }
            return file?.name to (file?.length() ?: 0L)
        }
        return runCatching {
            var name: String? = null
            var size = 0L
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx)
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
            name to size
        }.getOrDefault(null to 0L)
    }

    fun decryptVaultRecords(records: List<MediaRecordEntity>): List<DecryptedVaultItem> {
        return records.mapNotNull { rec ->
            val fileName = rec.vaultFileName ?: return@mapNotNull null
            val meta = vaultCryptoManager.decryptMetadata(rec.encryptedMetadata)
            val title = meta?.title ?: rec.title
            val displayName = meta?.displayName ?: "$title.mp4"
            val folder = meta?.folderName ?: rec.folderName
            val mime = meta?.mimeType ?: rec.mimeType
            val dur = meta?.durationMs ?: rec.durationMs
            val typeStr = meta?.mediaType ?: rec.mediaType
            DecryptedVaultItem(
                uri = rec.uri,
                vaultFileName = fileName,
                title = title,
                displayName = displayName,
                originalFolder = folder,
                mimeType = mime,
                durationMs = dur,
                sizeBytes = rec.sizeBytes,
                mediaType = if (typeStr == "AUDIO") MediaType.AUDIO else MediaType.VIDEO,
                dateAddedSec = rec.dateAddedSec
            )
        }
    }

    suspend fun restoreFromVault(item: DecryptedVaultItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isAudio = item.mediaType == MediaType.AUDIO
            val ext = item.mimeType.substringAfter('/', if (isAudio) "mp3" else "mp4")
                .filter { it.isLetterOrDigit() }
                .ifBlank { if (isAudio) "mp3" else "mp4" }
            val safeName = if ('.' in item.displayName) item.displayName else "${item.title}.$ext"

            var restoredToPublicMediaStore = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isAudio) {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val relDir = if (isAudio) {
                    "${Environment.DIRECTORY_MUSIC}/FREE VIDEO"
                } else {
                    "${Environment.DIRECTORY_MOVIES}/FREE VIDEO"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.TITLE, item.title)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val targetUri = context.contentResolver.insert(collection, values)
                if (targetUri != null) {
                    val streamResult = runCatching {
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            vaultCryptoManager.decryptVaultFileToStream(item.vaultFileName, out).getOrThrow()
                        } ?: error("Unable to open destination stream")
                    }
                    if (streamResult.isSuccess) {
                        val publishValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                        context.contentResolver.update(targetUri, publishValues, null, null)
                        restoredToPublicMediaStore = true
                    } else {
                        runCatching { context.contentResolver.delete(targetUri, null, null) }
                        streamResult.getOrThrow()
                    }
                }
            }

            if (!restoredToPublicMediaStore) {
                val dirType = if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                val destDir = context.getExternalFilesDir(dirType) ?: context.filesDir
                if (!destDir.exists()) destDir.mkdirs()
                val destFile = File(destDir, safeName)
                destFile.outputStream().use { out ->
                    vaultCryptoManager.decryptVaultFileToStream(item.vaultFileName, out).getOrThrow()
                }
            }

            vaultCryptoManager.deleteVaultFile(item.vaultFileName)
            recordDao.deleteByUri(item.uri)
            refreshLibrary()
        }
    }

    suspend fun removeFromVault(recordUri: String, vaultFileName: String) {
        vaultCryptoManager.deleteVaultFile(vaultFileName)
        recordDao.deleteByUri(recordUri)
    }

    suspend fun computeStorageOverview(): StorageOverview = withContext(Dispatchers.IO) {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val items = scannedItems.value
        val videoBytes = items.filter { it.mediaType == MediaType.VIDEO }.sumOf { it.sizeBytes }
        val audioBytes = items.filter { it.mediaType == MediaType.AUDIO }.sumOf { it.sizeBytes }
        val cacheBytes = calculateDirSize(context.cacheDir)
        val vaultBytes = vaultCryptoManager.getVaultSizeBytes()
        StorageOverview(
            totalDeviceBytes = total,
            freeDeviceBytes = free,
            videoLibraryBytes = videoBytes,
            audioLibraryBytes = audioBytes,
            cacheBytes = cacheBytes,
            vaultBytes = vaultBytes
        )
    }

    suspend fun clearAppCache(): Long = withContext(Dispatchers.IO) {
        val before = calculateDirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        vaultCryptoManager.wipeTempPlaybackFiles()
        before
    }

    private fun calculateDirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var sum = 0L
        dir.listFiles()?.forEach { file ->
            sum += if (file.isDirectory) calculateDirSize(file) else file.length()
        }
        return sum
    }

    private fun MediaRecordEntity.toMediaItemModel(): MediaItemModel = MediaItemModel(
        uri = uri,
        title = title,
        displayName = title,
        folderName = folderName,
        folderPath = folderName,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateAddedSec,
        mimeType = mimeType,
        mediaType = if (mediaType == "AUDIO") MediaType.AUDIO else MediaType.VIDEO,
        isNetworkStream = isNetworkStream,
        isPrivateVault = isPrivateVault,
        lastPositionMs = lastPositionMs,
        isFavorite = isFavorite,
        lastPlayedAt = lastPlayedAt,
        subtitleUri = subtitleUri
    )
}
