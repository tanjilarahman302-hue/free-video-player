package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "media_records")
data class MediaRecordEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val mediaType: String = "VIDEO",
    val folderName: String = "Local",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val mimeType: String = "video/mp4",
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    val isNetworkStream: Boolean = false,
    val isPrivateVault: Boolean = false,
    val vaultFileName: String? = null,
    val sourceUri: String? = null,
    val encryptedMetadata: String? = null,
    val subtitleUri: String? = null,
    val subtitleDelayMs: Long = 0L,
    val dateAddedSec: Long = System.currentTimeMillis() / 1000L
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("mediaUri")]
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val mediaUri: String,
    val title: String,
    val durationMs: Long,
    val mediaType: String,
    val sizeBytes: Long,
    val folderName: String,
    val positionOrder: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saf_trees")
data class SafTreeEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "imported_media")
data class ImportedMediaEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val mediaType: String,
    val folderName: String,
    val resolution: String = "",
    val dateAddedSec: Long = System.currentTimeMillis() / 1000L,
    val isNetworkStream: Boolean = false
)
