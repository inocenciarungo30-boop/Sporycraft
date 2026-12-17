package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SonoraDao {

    @Query("SELECT * FROM liked_tracks ORDER BY createdAtMs DESC")
    fun observeLikedTracks(): Flow<List<LikedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLikedTrack(entity: LikedTrackEntity)

    @Query("DELETE FROM liked_tracks WHERE trackId = :trackId")
    suspend fun deleteLikedTrack(trackId: String)

    @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(entity: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, description = :description, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updatePlaylistInfo(id: String, name: String, description: String, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylistById(id: String)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, createdAtMs ASC")
    fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, createdAtMs ASC")
    suspend fun getPlaylistTracksOnce(playlistId: String): List<PlaylistTrackEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId)")
    suspend fun hasPlaylistTrack(playlistId: String, trackId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(entity: PlaylistTrackEntity)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackPosition(playlistId: String, trackId: String, position: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun deletePlaylistTrack(playlistId: String, trackId: String)

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getPlaylistTrackCount(playlistId: String): Long

    @Query("UPDATE playlists SET trackCount = :trackCount, coverUrl = :coverUrl, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun updatePlaylistMetadata(playlistId: String, trackCount: Long, coverUrl: String, updatedAtMs: Long)

    @Query("SELECT * FROM history ORDER BY playedAtMs DESC LIMIT 30")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: HistoryEntity)

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    @Query("SELECT * FROM followed_podcasts ORDER BY followedAtMs DESC")
    fun observeFollowedPodcasts(): Flow<List<FollowedPodcastEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFollowedPodcast(entity: FollowedPodcastEntity)

    @Query("DELETE FROM followed_podcasts WHERE id = :id")
    suspend fun deleteFollowedPodcast(id: String)

    @Query("SELECT * FROM playback_progress")
    fun observePlaybackProgress(): Flow<List<PlaybackProgressEntity>>

    @Query("SELECT * FROM playback_progress WHERE trackId = :trackId LIMIT 1")
    suspend fun getPlaybackProgress(trackId: String): PlaybackProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaybackProgress(entity: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress WHERE trackId = :trackId")
    suspend fun deletePlaybackProgress(trackId: String)

    @Query("UPDATE playlists SET isOfflineEnabled = :enabled, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun updatePlaylistOfflineFlag(playlistId: String, enabled: Boolean, updatedAtMs: Long)

    @Query("UPDATE playlists SET isOnlineSynced = :synced, isPublicOnline = :isPublic, cloudId = :cloudId, ownerName = :ownerName, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun updatePlaylistCloudFlags(
        playlistId: String,
        synced: Boolean,
        isPublic: Boolean,
        cloudId: String,
        ownerName: String,
        updatedAtMs: Long
    )

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): PlaylistEntity?

    @Query("SELECT * FROM downloaded_tracks ORDER BY downloadedAtMs DESC")
    fun observeDownloadedTracks(): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT * FROM downloaded_tracks")
    suspend fun getAllDownloadedTracksOnce(): List<DownloadedTrackEntity>

    @Query("SELECT * FROM downloaded_tracks WHERE trackId = :trackId LIMIT 1")
    suspend fun getDownloadedTrack(trackId: String): DownloadedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedTrack(entity: DownloadedTrackEntity)

    @Query("DELETE FROM downloaded_tracks WHERE trackId = :trackId")
    suspend fun deleteDownloadedTrack(trackId: String)

    @Query("DELETE FROM downloaded_tracks")
    suspend fun clearDownloadedTracks()

    @Query("SELECT * FROM track_bookmarks ORDER BY createdAtMs DESC")
    fun observeAllBookmarks(): Flow<List<TrackBookmarkEntity>>

    @Query("SELECT * FROM track_bookmarks WHERE trackDocId = :trackDocId ORDER BY positionMs ASC")
    fun observeBookmarksForTrack(trackDocId: String): Flow<List<TrackBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(entity: TrackBookmarkEntity)

    @Query("DELETE FROM track_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)
}

