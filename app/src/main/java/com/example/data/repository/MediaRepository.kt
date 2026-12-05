package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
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

    private fun buildVaultExclusionSet(records: List<MediaRecordEntity>): Set<String> = buildSet {
        records.filter { it.isPrivateVault }.forEach { rec ->
            add(rec.uri)
            rec.sourceUri?.let { add(it) }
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
        val publicVideos = publicMedia.filter { it.mediaType == MediaType.VIDEO }
        folders.mapNotNull { folder ->
            val matching = publicVideos.filter {
                it.folderPath == folder.path || it.folderName == folder.name
            }
            if (matching.isEmpty() && !folder.isSafTree) {
                null
            } else {
                folder.copy(
                    itemCount = matching.size,
                    totalSizeBytes = matching.sumOf { it.sizeBytes },
                    previewUri = matching.firstOrNull()?.uri ?: folder.previewUri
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

    val playlistsFlow: Flow<List<PlaylistWithCount>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistItems()
    ) { playlists, items ->
        val grouped = items.groupBy { it.playlistId }
        playlists.map { pl ->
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
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>> =
        playlistDao.observeItemsForPlaylist(playlistId)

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
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addItemsToPlaylist(playlistId: Long, items: List<MediaItemModel>) {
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
            val uri = Uri.parse(item.uri)
            if (!item.isNetworkStream) {
                if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                } else {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
            }
            sourcesDao.deleteImportedMedia(item.uri)
            recordDao.deleteByUri(item.uri)
            refreshLibrary()
        }
    }

    suspend fun moveItemToPrivateVault(item: MediaItemModel): Result<Uri?> {
        val sourceUri = Uri.parse(item.uri)
        val result = vaultCryptoManager.encryptUriToVault(sourceUri)
        return result.map { file ->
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
                    sourceUri = vaultCryptoManager.digestSourceUri(item.uri),
                    encryptedMetadata = encryptedMeta
                )
            )
            recordDao.deleteByUri(item.uri)
            sourcesDao.deleteImportedMedia(item.uri)
            scannedItems.update { list -> list.filterNot { it.uri == item.uri } }

            tryDeleteOriginalSource(sourceUri)
        }
    }

    suspend fun encryptPickedUrisToVault(uris: List<Uri>): Pair<Int, List<Uri>> {
        var encryptedCount = 0
        val pendingDeletes = mutableListOf<Uri>()
        withContext(Dispatchers.IO) {
            for (uri in uris) {
                val inspected = scanner.inspectSingleUri(uri)
                val result = vaultCryptoManager.encryptUriToVault(uri)
                result.onSuccess { file ->
                    val realTitle = inspected?.title ?: uri.lastPathSegment ?: "Locked Media"
                    val realDisplay = uri.lastPathSegment?.takeIf { '.' in it } ?: "$realTitle.mp4"
                    val realMime = inspected?.mimeType ?: "video/mp4"
                    val realType = inspected?.mediaType ?: MediaType.VIDEO.name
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
                            sourceUri = vaultCryptoManager.digestSourceUri(uri.toString()),
                            encryptedMetadata = encryptedMeta
                        )
                    )
                    sourcesDao.deleteImportedMedia(uri.toString())
                    tryDeleteOriginalSource(uri)?.let { pendingDeletes.add(it) }
                    encryptedCount++
                }
            }
        }
        return encryptedCount to pendingDeletes
    }

    private fun tryDeleteOriginalSource(sourceUri: Uri): Uri? {
        return when {
            sourceUri.scheme == "file" -> {
                sourceUri.path?.let { runCatching { File(it).delete() } }
                null
            }
            DocumentsContract.isDocumentUri(context, sourceUri) -> {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, sourceUri) }
                null
            }
            sourceUri.authority == MediaStore.AUTHORITY -> {
                val deleted = runCatching {
                    context.contentResolver.delete(sourceUri, null, null) > 0
                }.getOrDefault(false)
                if (!deleted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    sourceUri
                } else {
                    null
                }
            }
            else -> null
        }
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
