package com.example.data.local

import com.example.model.AudioTrack
import com.example.model.DownloadedTrack
import com.example.model.FollowedPodcast
import com.example.model.LikedTrack
import com.example.model.ListeningEntry
import com.example.model.PlaybackProgress
import com.example.model.PlaylistTrack
import com.example.model.PodcastShow
import com.example.model.TrackBookmark
import com.example.model.UserPlaylist
import com.example.model.UserProfile
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalLibraryRepository(
    private val dao: SonoraDao,
    private val preferencesStore: AudioPreferencesStore
) {
    fun observeUserProfile(): Flow<UserProfile> = preferencesStore.userProfileFlow

    fun observeRecentSearches(): Flow<List<String>> = preferencesStore.recentSearchesFlow

    fun observeLikedTracks(): Flow<List<LikedTrack>> =
        dao.observeLikedTracks().map { list -> list.map { it.toModel() } }

    fun observePlaylists(): Flow<List<UserPlaylist>> =
        dao.observePlaylists().map { list -> list.map { it.toModel() } }

    fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrack>> =
        dao.observePlaylistTracks(playlistId).map { list -> list.map { it.toModel() } }

    suspend fun getPlaylistTracksOnce(playlistId: String): List<PlaylistTrack> =
        dao.getPlaylistTracksOnce(playlistId).map { it.toModel() }

    fun observeHistory(): Flow<List<ListeningEntry>> =
        dao.observeHistory().map { list -> list.map { it.toModel() } }

    fun observeFollowedPodcasts(): Flow<List<FollowedPodcast>> =
        dao.observeFollowedPodcasts().map { list -> list.map { it.toModel() } }

    fun observePlaybackProgressMap(): Flow<Map<String, PlaybackProgress>> =
        dao.observePlaybackProgress().map { list ->
            list.associate { it.trackId to it.toModel() }
        }

    fun observeDownloadedTracks(): Flow<List<DownloadedTrack>> =
        dao.observeDownloadedTracks().map { list -> list.map { it.toModel() } }

    fun observeBookmarks(): Flow<List<TrackBookmark>> =
        dao.observeAllBookmarks().map { list -> list.map { it.toModel() } }

    fun observeBookmarksForTrack(trackDocId: String): Flow<List<TrackBookmark>> =
        dao.observeBookmarksForTrack(trackDocId).map { list -> list.map { it.toModel() } }

    suspend fun addBookmark(track: AudioTrack, positionMs: Long, note: String): Result<Unit> = runSuspendSafely {
        val cleanNote = note.trim().take(120).ifBlank { "Marcador" }
        dao.insertBookmark(
            TrackBookmarkEntity(
                id = UUID.randomUUID().toString(),
                trackDocId = track.firestoreDocId,
                trackTitle = track.title.take(150),
                positionMs = positionMs.coerceAtLeast(0L),
                note = cleanNote,
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> = runSuspendSafely {
        dao.deleteBookmark(bookmarkId)
    }

    suspend fun getPlaybackProgress(trackDocId: String): PlaybackProgress? =
        dao.getPlaybackProgress(trackDocId)?.toModel()

    suspend fun savePlaybackProgress(
        trackDocId: String,
        positionMs: Long,
        durationMs: Long
    ): Result<Unit> = runSuspendSafely {
        if (durationMs <= 0L) return@runSuspendSafely
        val completed = positionMs >= (durationMs * 0.96).toLong()
        if (completed || positionMs < 3_000L) {
            dao.deletePlaybackProgress(trackDocId)
        } else {
            dao.upsertPlaybackProgress(
                PlaybackProgressEntity(
                    trackId = trackDocId,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updateUserProfilePreferences(
        displayName: String,
        preferredGenre: String
    ): Result<Unit> = runSuspendSafely {
        val cleanName = displayName.trim().take(80)
        require(cleanName.isNotEmpty()) { "O nome de exibição não pode ficar vazio." }
        preferencesStore.saveProfilePreferences(cleanName, preferredGenre)
    }

    suspend fun recordPlaybackStat(secondsDelta: Long): Result<Unit> = runSuspendSafely {
        preferencesStore.recordPlaybackStat(secondsDelta)
    }

    suspend fun toggleLikeTrack(
        track: AudioTrack,
        currentlyLiked: Boolean
    ): Result<Boolean> = runSuspendSafely {
        val docId = track.firestoreDocId
        if (currentlyLiked) {
            dao.deleteLikedTrack(docId)
            false
        } else {
            dao.insertLikedTrack(
                LikedTrackEntity(
                    trackId = docId,
                    title = track.title.trim().take(200).ifBlank { "Sem título" },
                    artist = track.artist.trim().take(150).ifBlank { "Artista" },
                    album = track.album.trim().take(150),
                    artworkUrl = track.artworkUrl.trim().take(600),
                    audioUrl = track.audioUrl.trim().take(1000).ifBlank { "about:blank" },
                    durationMs = track.durationMs.coerceIn(0L, 86_400_000L),
                    sourceType = track.sourceType.name,
                    genre = track.genre.trim().take(80),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun toggleFollowPodcast(
        show: PodcastShow,
        currentlyFollowed: Boolean
    ): Result<Boolean> = runSuspendSafely {
        if (currentlyFollowed) {
            dao.deleteFollowedPodcast(show.id)
            false
        } else {
            dao.insertFollowedPodcast(
                FollowedPodcastEntity(
                    id = show.id,
                    title = show.title.trim().take(200),
                    author = show.author.trim().take(150),
                    artworkUrl = show.artworkUrl.trim().take(600),
                    feedUrl = show.feedUrl.trim().take(1000),
                    genre = show.genre.trim().take(80),
                    episodeCount = show.episodeCount.coerceAtLeast(0),
                    followedAtMs = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun createPlaylist(
        name: String,
        description: String,
        isOnlineSynced: Boolean = false,
        isPublicOnline: Boolean = false,
        isOfflineEnabled: Boolean = false,
        cloudId: String = "",
        ownerName: String = ""
    ): Result<String> = runSuspendSafely {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "O nome da playlist não pode ficar vazio." }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.insertPlaylist(
            PlaylistEntity(
                id = id,
                name = cleanName,
                description = description.trim().take(250),
                coverUrl = "",
                trackCount = 0L,
                isOnlineSynced = isOnlineSynced,
                isPublicOnline = isPublicOnline,
                isOfflineEnabled = isOfflineEnabled,
                cloudId = cloudId,
                ownerName = ownerName,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        id
    }

    suspend fun createPlaylistWithTracks(
        name: String,
        description: String,
        tracks: List<AudioTrack>,
        isOnlineSynced: Boolean = false,
        isPublicOnline: Boolean = false,
        isOfflineEnabled: Boolean = false,
        cloudId: String = "",
        ownerName: String = ""
    ): Result<String> = runSuspendSafely {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "O nome da playlist não pode ficar vazio." }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val distinctTracks = tracks.distinctBy { it.firestoreDocId }
        val coverUrl = distinctTracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl?.take(600).orEmpty()
        dao.insertPlaylist(
            PlaylistEntity(
                id = id,
                name = cleanName,
                description = description.trim().take(250),
                coverUrl = coverUrl,
                trackCount = distinctTracks.size.toLong(),
                isOnlineSynced = isOnlineSynced,
                isPublicOnline = isPublicOnline,
                isOfflineEnabled = isOfflineEnabled,
                cloudId = cloudId,
                ownerName = ownerName,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        distinctTracks.forEachIndexed { idx, track ->
            dao.insertPlaylistTrack(
                PlaylistTrackEntity(
                    playlistId = id,
                    trackId = track.firestoreDocId,
                    title = track.title.trim().take(200).ifBlank { "Sem título" },
                    artist = track.artist.trim().take(150).ifBlank { "Artista" },
                    album = track.album.trim().take(150),
                    artworkUrl = track.artworkUrl.trim().take(600),
                    audioUrl = track.audioUrl.trim().take(1000).ifBlank { "about:blank" },
                    durationMs = track.durationMs.coerceIn(0L, 86_400_000L),
                    sourceType = track.sourceType.name,
                    genre = track.genre.trim().take(80),
                    position = idx.toLong(),
                    createdAtMs = now
                )
            )
        }
        id
    }

    suspend fun setPlaylistOfflineEnabled(playlistId: String, enabled: Boolean): Result<Unit> = runSuspendSafely {
        dao.updatePlaylistOfflineFlag(playlistId, enabled, System.currentTimeMillis())
    }

    suspend fun setPlaylistCloudSync(
        playlistId: String,
        synced: Boolean,
        isPublic: Boolean,
        cloudId: String,
        ownerName: String
    ): Result<Unit> = runSuspendSafely {
        dao.updatePlaylistCloudFlags(
            playlistId = playlistId,
            synced = synced,
            isPublic = isPublic,
            cloudId = cloudId,
            ownerName = ownerName,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun renamePlaylist(
        playlistId: String,
        newName: String,
        newDescription: String
    ): Result<Unit> = runSuspendSafely {
        val cleanName = newName.trim().take(80)
        require(cleanName.isNotEmpty()) { "O nome da playlist não pode ficar vazio." }
        dao.updatePlaylistInfo(
            id = playlistId,
            name = cleanName,
            description = newDescription.trim().take(250),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> = runSuspendSafely {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addTrackToPlaylist(
        playlist: UserPlaylist,
        track: AudioTrack
    ): Result<Unit> = runSuspendSafely {
        val trackDocId = track.firestoreDocId
        if (!dao.hasPlaylistTrack(playlist.id, trackDocId)) {
            val countBefore = dao.getPlaylistTrackCount(playlist.id)
            dao.insertPlaylistTrack(
                PlaylistTrackEntity(
                    playlistId = playlist.id,
                    trackId = trackDocId,
                    title = track.title.trim().take(200).ifBlank { "Sem título" },
                    artist = track.artist.trim().take(150).ifBlank { "Artista" },
                    album = track.album.trim().take(150),
                    artworkUrl = track.artworkUrl.trim().take(600),
                    audioUrl = track.audioUrl.trim().take(1000).ifBlank { "about:blank" },
                    durationMs = track.durationMs.coerceIn(0L, 86_400_000L),
                    sourceType = track.sourceType.name,
                    genre = track.genre.trim().take(80),
                    position = countBefore,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            val newCount = dao.getPlaylistTrackCount(playlist.id)
            val cover = playlist.coverUrl.ifBlank { track.artworkUrl.trim().take(600) }
            dao.updatePlaylistMetadata(
                playlistId = playlist.id,
                trackCount = newCount,
                coverUrl = cover,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    suspend fun removeTrackFromPlaylist(
        playlist: UserPlaylist,
        trackDocId: String
    ): Result<Unit> = runSuspendSafely {
        dao.deletePlaylistTrack(playlist.id, trackDocId)
        val remaining = dao.getPlaylistTracksOnce(playlist.id)
        val cover = remaining.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""
        dao.updatePlaylistMetadata(
            playlistId = playlist.id,
            trackCount = remaining.size.toLong(),
            coverUrl = cover,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun movePlaylistTrack(
        playlist: UserPlaylist,
        fromIndex: Int,
        toIndex: Int
    ): Result<Unit> = runSuspendSafely {
        val list = dao.getPlaylistTracksOnce(playlist.id).toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return@runSuspendSafely
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        list.forEachIndexed { idx, track ->
            dao.updatePlaylistTrackPosition(playlist.id, track.trackId, idx.toLong())
        }
        val cover = list.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""
        dao.updatePlaylistMetadata(
            playlistId = playlist.id,
            trackCount = list.size.toLong(),
            coverUrl = cover,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun recordHistory(track: AudioTrack): Result<Unit> = runSuspendSafely {
        val docId = track.firestoreDocId
        dao.upsertHistory(
            HistoryEntity(
                trackId = docId,
                title = track.title.trim().take(200).ifBlank { "Sem título" },
                artist = track.artist.trim().take(150).ifBlank { "Artista" },
                artworkUrl = track.artworkUrl.trim().take(600),
                audioUrl = track.audioUrl.trim().take(1000).ifBlank { "about:blank" },
                durationMs = track.durationMs.coerceIn(0L, 86_400_000L),
                sourceType = track.sourceType.name,
                genre = track.genre.trim().take(80),
                playedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearHistory(): Result<Unit> = runSuspendSafely {
        dao.clearHistory()
    }

    suspend fun addRecentSearch(query: String) = preferencesStore.addRecentSearch(query)

    suspend fun removeRecentSearch(query: String) = preferencesStore.removeRecentSearch(query)

    suspend fun clearRecentSearches() = preferencesStore.clearRecentSearches()

    private suspend inline fun <T> runSuspendSafely(crossinline block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

