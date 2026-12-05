package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaRecordDao {
    @Query("SELECT * FROM media_records")
    fun observeAllRecords(): Flow<List<MediaRecordEntity>>

    @Query("SELECT * FROM media_records WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaRecordEntity?

    @Query("SELECT * FROM media_records WHERE lastPlayedAt > 0 AND isPrivateVault = 0 ORDER BY lastPlayedAt DESC LIMIT 30")
    fun observeWatchHistory(): Flow<List<MediaRecordEntity>>

    @Query("SELECT * FROM media_records WHERE isFavorite = 1 AND isPrivateVault = 0 ORDER BY lastPlayedAt DESC, dateAddedSec DESC")
    fun observeFavorites(): Flow<List<MediaRecordEntity>>

    @Query("SELECT * FROM media_records WHERE isPrivateVault = 1 ORDER BY dateAddedSec DESC")
    fun observeVaultItems(): Flow<List<MediaRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: MediaRecordEntity)

    @Query("UPDATE media_records SET lastPositionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun updatePlaybackPosition(uri: String, positionMs: Long, durationMs: Long, playedAt: Long)

    @Query("UPDATE media_records SET isFavorite = :favorite WHERE uri = :uri")
    suspend fun setFavorite(uri: String, favorite: Boolean)

    @Query("UPDATE media_records SET subtitleUri = :subtitleUri, subtitleDelayMs = :delayMs WHERE uri = :uri")
    suspend fun updateSubtitleConfig(uri: String, subtitleUri: String?, delayMs: Long)

    @Query("UPDATE media_records SET lastPlayedAt = 0, lastPositionMs = 0 WHERE isPrivateVault = 0")
    suspend fun clearWatchHistory()

    @Query("DELETE FROM media_records WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY positionOrder ASC, addedAt ASC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY positionOrder ASC, addedAt ASC")
    fun observeItemsForPlaylist(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY positionOrder ASC, addedAt ASC")
    suspend fun getItemsForPlaylistOnce(playlistId: Long): List<PlaylistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    suspend fun deletePlaylistItem(itemId: Long)

    @Query("SELECT COALESCE(MAX(positionOrder), -1) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getMaxOrder(playlistId: Long): Int

    @Update
    suspend fun updatePlaylistItems(items: List<PlaylistItemEntity>)

    @Transaction
    suspend fun reorderPlaylistItems(playlistId: Long, orderedIds: List<Long>) {
        val current = getItemsForPlaylistOnce(playlistId).associateBy { it.id }
        val updated = orderedIds.mapIndexedNotNull { index, id ->
            current[id]?.copy(positionOrder = index)
        }
        updatePlaylistItems(updated)
    }
}

@Dao
interface LibrarySourcesDao {
    @Query("SELECT * FROM saf_trees ORDER BY addedAt DESC")
    fun observeSafTrees(): Flow<List<SafTreeEntity>>

    @Query("SELECT * FROM saf_trees")
    suspend fun getSafTreesOnce(): List<SafTreeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSafTree(tree: SafTreeEntity)

    @Query("DELETE FROM saf_trees WHERE treeUri = :treeUri")
    suspend fun deleteSafTree(treeUri: String)

    @Query("SELECT * FROM imported_media ORDER BY dateAddedSec DESC")
    fun observeImportedMedia(): Flow<List<ImportedMediaEntity>>

    @Query("SELECT * FROM imported_media")
    suspend fun getImportedMediaOnce(): List<ImportedMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedMedia(item: ImportedMediaEntity)

    @Query("UPDATE imported_media SET title = :newTitle WHERE uri = :uri")
    suspend fun renameImportedMedia(uri: String, newTitle: String)

    @Query("DELETE FROM imported_media WHERE uri = :uri")
    suspend fun deleteImportedMedia(uri: String)
}
