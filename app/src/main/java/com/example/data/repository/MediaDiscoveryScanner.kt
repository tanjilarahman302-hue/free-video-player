package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.ImportedMediaEntity
import com.example.data.local.SafTreeEntity
import com.example.data.model.FileBrowserEntry
import com.example.data.model.FolderSummary
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MediaDiscoveryScanner(private val context: Context) {

    companion object {
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "webm", "3gp", "avi", "m4v", "ts")
        private val AUDIO_EXTENSIONS = setOf("mp3", "aac", "wav", "flac", "m4a", "ogg", "opus")
        private val SUBTITLE_EXTENSIONS = setOf("srt", "vtt")
    }

    data class ScanResult(
        val items: List<MediaItemModel>,
        val folders: List<FolderSummary>
    )

    suspend fun scanAllAccessibleMedia(
        safTrees: List<SafTreeEntity>,
        importedMedia: List<ImportedMediaEntity>
    ): ScanResult = withContext(Dispatchers.IO) {
        val itemsByUri = LinkedHashMap<String, MediaItemModel>()
        val foldersById = LinkedHashMap<String, FolderAccumulator>()

        // 1. Query MediaStore Video & Audio safely (scoped storage compliant)
        queryMediaStore(MediaType.VIDEO).forEach { item ->
            itemsByUri[item.uri] = item
            foldersById.getOrPut("ms:${item.folderPath}") {
                FolderAccumulator(
                    id = "ms:${item.folderPath}",
                    name = item.folderName,
                    path = item.folderPath,
                    treeUri = null,
                    isSafTree = false
                )
            }.add(item)
        }

        queryMediaStore(MediaType.AUDIO).forEach { item ->
            itemsByUri[item.uri] = item
            foldersById.getOrPut("ms:${item.folderPath}") {
                FolderAccumulator(
                    id = "ms:${item.folderPath}",
                    name = item.folderName,
                    path = item.folderPath,
                    treeUri = null,
                    isSafTree = false
                )
            }.add(item)
        }

        // 2. Scan app-accessible external media/movies/music directories
        scanAppLocalDirectories(itemsByUri, foldersById)

        // 3. Scan persisted SAF Document Trees granted by user
        safTrees.forEach { tree ->
            runCatching {
                val treeUri = Uri.parse(tree.treeUri)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                if (rootDoc != null && rootDoc.canRead()) {
                    scanDocumentTree(
                        root = rootDoc,
                        treeUriString = tree.treeUri,
                        rootName = rootDoc.name ?: tree.displayName,
                        itemsByUri = itemsByUri,
                        foldersById = foldersById,
                        depth = 0
                    )
                }
            }
        }

        // 4. Include individually picked/imported items & saved HTTP/HTTPS streams
        importedMedia.forEach { imported ->
            if (!imported.isNetworkStream && imported.uri.startsWith("content://")) {
                val exists = runCatching {
                    context.contentResolver.openAssetFileDescriptor(Uri.parse(imported.uri), "r")?.use { true } ?: false
                }.getOrDefault(false)
                if (!exists) return@forEach
            }
            if (!itemsByUri.containsKey(imported.uri)) {
                val model = MediaItemModel(
                    uri = imported.uri,
                    title = imported.title,
                    displayName = imported.title,
                    folderName = imported.folderName,
                    folderPath = imported.folderName,
                    durationMs = imported.durationMs,
                    sizeBytes = imported.sizeBytes,
                    dateAddedSec = imported.dateAddedSec,
                    dateModifiedSec = imported.dateAddedSec,
                    mimeType = imported.mimeType,
                    resolution = imported.resolution,
                    mediaType = if (imported.mediaType == "AUDIO") MediaType.AUDIO else MediaType.VIDEO,
                    isNetworkStream = imported.isNetworkStream,
                    isSafDocument = imported.uri.startsWith("content://")
                )
                itemsByUri[model.uri] = model
            }
        }

        ScanResult(
            items = itemsByUri.values.toList(),
            folders = foldersById.values.map { it.build() }
        )
    }

    suspend fun listSafDirectoryEntries(
        directoryUri: Uri,
        existingItemsByUri: Map<String, MediaItemModel>
    ): List<FileBrowserEntry> = withContext(Dispatchers.IO) {
        val doc = DocumentFile.fromTreeUri(context, directoryUri) ?: return@withContext emptyList()
        if (!doc.canRead()) return@withContext emptyList()
        doc.listFiles().mapNotNull { child ->
            val name = child.name ?: return@mapNotNull null
            if (child.isDirectory) {
                FileBrowserEntry(
                    id = "dir_${child.uri}",
                    name = name,
                    uri = child.uri.toString(),
                    isDirectory = true,
                    sizeBytes = 0L,
                    lastModifiedSec = child.lastModified() / 1000L,
                    mimeType = "vnd.android.document/directory"
                )
            } else {
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val mime = child.type ?: ""
                val isVideo = ext in VIDEO_EXTENSIONS || mime.startsWith("video/")
                val isAudio = ext in AUDIO_EXTENSIONS || mime.startsWith("audio/")
                val isSubtitle = ext in SUBTITLE_EXTENSIONS
                if (!isVideo && !isAudio && !isSubtitle) return@mapNotNull null

                val existing = existingItemsByUri[child.uri.toString()]
                val mediaModel = existing ?: if (isVideo || isAudio) {
                    val meta = extractQuickMetadata(child.uri, isVideo)
                    MediaItemModel(
                        uri = child.uri.toString(),
                        title = name.substringBeforeLast('.'),
                        displayName = name,
                        folderName = doc.name ?: "Folder",
                        folderPath = doc.name ?: "Folder",
                        durationMs = meta.durationMs,
                        sizeBytes = child.length(),
                        dateAddedSec = child.lastModified() / 1000L,
                        dateModifiedSec = child.lastModified() / 1000L,
                        mimeType = mime.ifBlank { if (isVideo) "video/$ext" else "audio/$ext" },
                        resolution = meta.resolution,
                        artist = meta.artist,
                        album = meta.album,
                        mediaType = if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                        isSafDocument = true
                    )
                } else null

                FileBrowserEntry(
                    id = "file_${child.uri}",
                    name = name,
                    uri = child.uri.toString(),
                    isDirectory = false,
                    sizeBytes = child.length(),
                    lastModifiedSec = child.lastModified() / 1000L,
                    mimeType = mime.ifBlank { if (isSubtitle) "text/plain" else "application/octet-stream" },
                    mediaItem = mediaModel
                )
            }
        }
    }

    private fun scanAppLocalDirectories(
        itemsByUri: LinkedHashMap<String, MediaItemModel>,
        foldersById: LinkedHashMap<String, FolderAccumulator>
    ) {
        val dirs = buildList {
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let { add(it) }
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)?.let { add(it) }
            context.externalMediaDirs?.filterNotNull()?.let { addAll(it) }
        }.distinctBy { it.absolutePath }

        dirs.forEach { dir ->
            if (!dir.exists() || !dir.canRead()) return@forEach
            scanJavaFileDirectory(dir, itemsByUri, foldersById, depth = 0)
        }
    }

    private fun scanJavaFileDirectory(
        dir: File,
        itemsByUri: LinkedHashMap<String, MediaItemModel>,
        foldersById: LinkedHashMap<String, FolderAccumulator>,
        depth: Int
    ) {
        if (depth > 3) return
        val files = dir.listFiles() ?: return
        val folderKey = "local:${dir.absolutePath}"
        for (file in files) {
            if (file.isDirectory) {
                scanJavaFileDirectory(file, itemsByUri, foldersById, depth + 1)
            } else if (file.isFile && file.length() > 0L) {
                val ext = file.extension.lowercase(Locale.ROOT)
                val isVideo = ext in VIDEO_EXTENSIONS
                val isAudio = ext in AUDIO_EXTENSIONS
                if (!isVideo && !isAudio) continue

                val fileUri = Uri.fromFile(file)
                val uriStr = fileUri.toString()
                if (itemsByUri.containsKey(uriStr)) continue

                val meta = extractQuickMetadata(fileUri, isVideo)
                val modSec = file.lastModified() / 1000L
                val model = MediaItemModel(
                    uri = uriStr,
                    title = file.nameWithoutExtension,
                    displayName = file.name,
                    folderName = dir.name,
                    folderPath = dir.absolutePath,
                    durationMs = meta.durationMs,
                    sizeBytes = file.length(),
                    dateAddedSec = modSec,
                    dateModifiedSec = modSec,
                    mimeType = if (isVideo) "video/$ext" else "audio/$ext",
                    resolution = meta.resolution,
                    artist = meta.artist,
                    album = meta.album,
                    mediaType = if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                    artworkUri = if (isVideo) uriStr else null
                )
                itemsByUri[uriStr] = model
                foldersById.getOrPut(folderKey) {
                    FolderAccumulator(
                        id = folderKey,
                        name = dir.name,
                        path = dir.absolutePath,
                        treeUri = null,
                        isSafTree = false
                    )
                }.add(model)
            }
        }
    }

    private fun scanDocumentTree(
        root: DocumentFile,
        treeUriString: String,
        rootName: String,
        itemsByUri: LinkedHashMap<String, MediaItemModel>,
        foldersById: LinkedHashMap<String, FolderAccumulator>,
        depth: Int
    ) {
        if (depth > 4) return
        val folderKey = "saf:${root.uri}"
        val folderName = root.name ?: rootName
        val files = root.listFiles()
        for (doc in files) {
            if (doc.isDirectory) {
                scanDocumentTree(
                    root = doc,
                    treeUriString = treeUriString,
                    rootName = doc.name ?: folderName,
                    itemsByUri = itemsByUri,
                    foldersById = foldersById,
                    depth = depth + 1
                )
            } else if (doc.isFile) {
                val name = doc.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val mime = doc.type ?: ""
                val isVideo = ext in VIDEO_EXTENSIONS || mime.startsWith("video/")
                val isAudio = ext in AUDIO_EXTENSIONS || mime.startsWith("audio/")
                if (!isVideo && !isAudio) continue

                val docUri = doc.uri.toString()
                val modSec = doc.lastModified() / 1000L
                val meta = extractQuickMetadata(doc.uri, isVideo)
                val model = MediaItemModel(
                    uri = docUri,
                    title = name.substringBeforeLast('.'),
                    displayName = name,
                    folderName = folderName,
                    folderPath = "$rootName/$folderName",
                    durationMs = meta.durationMs,
                    sizeBytes = doc.length(),
                    dateAddedSec = modSec,
                    dateModifiedSec = modSec,
                    mimeType = mime.ifBlank { if (isVideo) "video/$ext" else "audio/$ext" },
                    resolution = meta.resolution,
                    artist = meta.artist,
                    album = meta.album,
                    mediaType = if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                    isSafDocument = true
                )
                itemsByUri[docUri] = model
                foldersById.getOrPut(folderKey) {
                    FolderAccumulator(
                        id = folderKey,
                        name = folderName,
                        path = treeUriString,
                        treeUri = treeUriString,
                        isSafTree = true
                    )
                }.add(model)
            }
        }
    }

    private fun queryMediaStore(mediaType: MediaType): List<MediaItemModel> {
        val result = mutableListOf<MediaItemModel>()
        val collection = if (mediaType == MediaType.VIDEO) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.TITLE)
            add(MediaStore.MediaColumns.DURATION)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
            if (mediaType == MediaType.VIDEO) {
                add(MediaStore.Video.Media.RESOLUTION)
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
            } else {
                add(MediaStore.Audio.AudioColumns.ARTIST)
                add(MediaStore.Audio.AudioColumns.ALBUM)
                add(MediaStore.Audio.AudioColumns.ALBUM_ID)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
                val durCol = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val addedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1

                val resCol = if (mediaType == MediaType.VIDEO) cursor.getColumnIndex(MediaStore.Video.Media.RESOLUTION) else -1
                val widthCol = if (mediaType == MediaType.VIDEO) cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH) else -1
                val heightCol = if (mediaType == MediaType.VIDEO) cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT) else -1

                val artistCol = if (mediaType == MediaType.AUDIO) cursor.getColumnIndex(MediaStore.Audio.AudioColumns.ARTIST) else -1
                val albumCol = if (mediaType == MediaType.AUDIO) cursor.getColumnIndex(MediaStore.Audio.AudioColumns.ALBUM) else -1
                val albumIdCol = if (mediaType == MediaType.AUDIO) cursor.getColumnIndex(MediaStore.Audio.AudioColumns.ALBUM_ID) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "Media $id" else "Media $id"
                    val title = if (titleCol >= 0) cursor.getString(titleCol) ?: displayName else displayName
                    val duration = if (durCol >= 0) cursor.getLong(durCol) else 0L
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                    val modified = if (modCol >= 0) cursor.getLong(modCol) else added
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol)?.trimEnd('/') else null
                    val bucket = if (bucketCol >= 0) {
                        cursor.getString(bucketCol) ?: relPath?.substringAfterLast('/') ?: "Device"
                    } else {
                        relPath?.substringAfterLast('/') ?: "Device"
                    }

                    val resolutionStr = if (mediaType == MediaType.VIDEO) {
                        val rawRes = if (resCol >= 0) cursor.getString(resCol) else null
                        val w = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                        val h = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                        when {
                            w > 0 && h > 0 -> "${w}×${h}"
                            !rawRes.isNullOrBlank() -> rawRes.replace('x', '×')
                            else -> ""
                        }
                    } else ""

                    val artist = if (artistCol >= 0) {
                        cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: ""
                    } else ""
                    val album = if (albumCol >= 0) cursor.getString(albumCol) ?: "" else ""
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val artUri = when {
                        mediaType == MediaType.VIDEO -> contentUri.toString()
                        albumId > 0L -> ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()
                        else -> null
                    }

                    result.add(
                        MediaItemModel(
                            uri = contentUri.toString(),
                            title = title,
                            displayName = displayName,
                            folderName = bucket,
                            folderPath = relPath ?: bucket,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = added,
                            dateModifiedSec = modified,
                            mimeType = mime.ifBlank { if (mediaType == MediaType.VIDEO) "video/mp4" else "audio/mpeg" },
                            resolution = resolutionStr,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            mediaType = mediaType,
                            artworkUri = artUri
                        )
                    )
                }
            }
        }
        return result
    }

    fun inspectSingleUri(uri: Uri, forcedType: MediaType? = null): ImportedMediaEntity? {
        return runCatching {
            val mime = context.contentResolver.getType(uri) ?: ""
            var displayName = "Imported Media"
            var sizeBytes = 0L

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val isVideo = when (forcedType) {
                MediaType.VIDEO -> true
                MediaType.AUDIO -> false
                null -> mime.startsWith("video/") || ext in VIDEO_EXTENSIONS
            }
            val meta = extractQuickMetadata(uri, isVideo)

            ImportedMediaEntity(
                uri = uri.toString(),
                title = displayName.substringBeforeLast('.'),
                mimeType = mime.ifBlank { if (isVideo) "video/mp4" else "audio/mpeg" },
                sizeBytes = sizeBytes,
                durationMs = meta.durationMs,
                mediaType = if (isVideo) MediaType.VIDEO.name else MediaType.AUDIO.name,
                folderName = if (isVideo) "Imported Videos" else "Imported Audio",
                resolution = meta.resolution
            )
        }.getOrNull()
    }

    private data class QuickMeta(
        val durationMs: Long,
        val resolution: String,
        val artist: String = "",
        val album: String = ""
    )

    private fun extractQuickMetadata(uri: Uri, isVideo: Boolean): QuickMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = if (isVideo) retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) else null
            val h = if (isVideo) retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) else null
            val res = if (!w.isNullOrBlank() && !h.isNullOrBlank()) "${w}×${h}" else ""
            val artist = if (!isVideo) retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty() else ""
            val album = if (!isVideo) retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty() else ""
            QuickMeta(dur, res, artist, album)
        } catch (_: Throwable) {
            QuickMeta(0L, "")
        } finally {
            runCatching { retriever.release() }
        }
    }

    private class FolderAccumulator(
        val id: String,
        val name: String,
        val path: String,
        val treeUri: String?,
        val isSafTree: Boolean
    ) {
        private var count = 0
        private var size = 0L
        private var latest = 0L
        private var preview: String? = null

        fun add(item: MediaItemModel) {
            count++
            size += item.sizeBytes
            if (item.dateAddedSec > latest) latest = item.dateAddedSec
            if (preview == null) preview = item.uri
        }

        fun build(): FolderSummary = FolderSummary(
            id = id,
            name = name,
            path = path,
            treeUri = treeUri,
            itemCount = count,
            totalSizeBytes = size,
            latestAddedSec = latest,
            previewUri = preview,
            isSafTree = isSafTree
        )
    }
}
