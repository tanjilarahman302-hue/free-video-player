package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MediaType {
    VIDEO,
    AUDIO
}

enum class SortField {
    NAME,
    DATE,
    SIZE,
    DURATION
}

enum class SortOrder {
    ASC,
    DESC
}

enum class LayoutMode {
    GRID,
    LIST
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    STRETCH("Stretch")
}

@Immutable
data class MediaItemModel(
    val uri: String,
    val title: String,
    val displayName: String,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val mimeType: String,
    val resolution: String = "",
    val artist: String = "",
    val album: String = "",
    val albumId: Long = -1L,
    val mediaType: MediaType = MediaType.VIDEO,
    val isNetworkStream: Boolean = false,
    val isPrivateVault: Boolean = false,
    val artworkUri: String? = null,
    val lastPositionMs: Long = 0L,
    val isFavorite: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val subtitleUri: String? = null,
    val isSafDocument: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val shortResolutionLabel: String
        get() {
            val parts = resolution.split('×', 'x', 'X')
            val h = if (parts.size >= 2) parts.last().trim().toIntOrNull() else null
            return when {
                h == null -> resolution
                h >= 2160 -> "4K"
                h >= 1440 -> "2K"
                h >= 1080 -> "1080p"
                h >= 720 -> "720p"
                h >= 480 -> "480p"
                else -> "${h}p"
            }
        }
}

@Immutable
data class FolderSummary(
    val id: String,
    val name: String,
    val path: String,
    val treeUri: String? = null,
    val itemCount: Int,
    val totalSizeBytes: Long,
    val latestAddedSec: Long,
    val previewUri: String? = null,
    val isSafTree: Boolean = false
)

@Immutable
data class FileBrowserEntry(
    val id: String,
    val name: String,
    val uri: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedSec: Long,
    val mimeType: String,
    val mediaItem: MediaItemModel? = null
)

@Immutable
data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val itemCount: Int,
    val totalDurationMs: Long,
    val coverUri: String?,
    val updatedAt: Long
)

@Immutable
data class DecryptedVaultItem(
    val uri: String,
    val vaultFileName: String,
    val title: String,
    val displayName: String,
    val originalFolder: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mediaType: MediaType,
    val dateAddedSec: Long
)

@Immutable
data class StorageOverview(
    val totalDeviceBytes: Long = 0L,
    val freeDeviceBytes: Long = 0L,
    val videoLibraryBytes: Long = 0L,
    val audioLibraryBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val vaultBytes: Long = 0L
)

/**
 * Extensible abstraction for future network protocol integrations (e.g. SMB, DLNA)
 * alongside live HTTP/HTTPS playback.
 */
interface NetworkMediaSourceProvider {
    val protocolName: String
    val isSupportedInCurrentBuild: Boolean
    suspend fun validateEndpoint(url: String): Result<String>
}

class HttpNetworkMediaSourceProvider : NetworkMediaSourceProvider {
    override val protocolName: String = "HTTP / HTTPS"
    override val isSupportedInCurrentBuild: Boolean = true

    override suspend fun validateEndpoint(url: String): Result<String> {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            Result.success(trimmed)
        } else {
            Result.failure(IllegalArgumentException("Enter a valid http:// or https:// media stream URL"))
        }
    }
}
