package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.DownloadedTrack
import com.example.model.FollowedPodcast
import com.example.model.LikedTrack
import com.example.model.ListeningEntry
import com.example.model.PlaybackProgress
import com.example.model.PlaylistTrack
import com.example.model.SourceType
import com.example.model.TrackBookmark
import com.example.model.UserPlaylist

@Entity(tableName = "liked_tracks")
data class LikedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val audioUrl: String,
    val durationMs: Long,
    val sourceType: String,
    val genre: String,
    val createdAtMs: Long
) {
    fun toModel(): LikedTrack = LikedTrack(
        id = trackId,
        trackId = trackId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = sourceType,
        genre = genre
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val coverUrl: String,
    val trackCount: Long,
    val isOnlineSynced: Boolean = false,
    val isPublicOnline: Boolean = false,
    val isOfflineEnabled: Boolean = false,
    val cloudId: String = "",
    val ownerName: String = "",
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toModel(): UserPlaylist = UserPlaylist(
        id = id,
        name = name,
        description = description,
        coverUrl = coverUrl,
        trackCount = trackCount,
        isOnlineSynced = isOnlineSynced,
        isPublicOnline = isPublicOnline,
        isOfflineEnabled = isOfflineEnabled,
        cloudId = cloudId,
        ownerName = ownerName
    )
}

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["playlistId"])]
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val audioUrl: String,
    val durationMs: Long,
    val sourceType: String,
    val genre: String,
    val position: Long,
    val createdAtMs: Long
) {
    fun toModel(): PlaylistTrack = PlaylistTrack(
        id = trackId,
        playlistId = playlistId,
        trackId = trackId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = sourceType,
        genre = genre,
        position = position
    )
}

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val audioUrl: String,
    val durationMs: Long,
    val sourceType: String,
    val genre: String,
    val playedAtMs: Long
) {
    fun toModel(): ListeningEntry = ListeningEntry(
        id = trackId,
        trackId = trackId,
        title = title,
        artist = artist,
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = sourceType,
        genre = genre
    )
}

@Entity(tableName = "followed_podcasts")
data class FollowedPodcastEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val feedUrl: String,
    val genre: String,
    val episodeCount: Int,
    val followedAtMs: Long
) {
    fun toModel(): FollowedPodcast = FollowedPodcast(
        id = id,
        title = title,
        author = author,
        artworkUrl = artworkUrl,
        feedUrl = feedUrl,
        genre = genre,
        episodeCount = episodeCount
    )
}

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey val trackId: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long
) {
    fun toModel(): PlaybackProgress = PlaybackProgress(
        trackId = trackId,
        positionMs = positionMs,
        durationMs = durationMs
    )
}

@Entity(tableName = "downloaded_tracks")
data class DownloadedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val remoteAudioUrl: String,
    val localFilePath: String,
    val durationMs: Long,
    val sourceType: String,
    val genre: String,
    val fileSizeBytes: Long,
    val downloadedAtMs: Long
) {
    fun toModel(): DownloadedTrack = DownloadedTrack(
        trackId = trackId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        remoteAudioUrl = remoteAudioUrl,
        localFilePath = localFilePath,
        durationMs = durationMs,
        sourceType = SourceType.fromRaw(sourceType),
        genre = genre,
        fileSizeBytes = fileSizeBytes,
        downloadedAtMs = downloadedAtMs
    )
}

@Entity(tableName = "track_bookmarks")
data class TrackBookmarkEntity(
    @PrimaryKey val id: String,
    val trackDocId: String,
    val trackTitle: String,
    val positionMs: Long,
    val note: String,
    val createdAtMs: Long
) {
    fun toModel(): TrackBookmark = TrackBookmark(
        id = id,
        trackDocId = trackDocId,
        trackTitle = trackTitle,
        positionMs = positionMs,
        note = note,
        createdAtMs = createdAtMs
    )
}

