package com.example.model

enum class SourceType(val badgeLabel: String) {
    AUDIUS("FULL"),
    ITUNES("30s"),
    PODCAST("PODCAST"),
    LOCAL("LOCAL"),
    COMMUNITY("COMUNIDADE");

    companion object {
        fun fromRaw(raw: String?): SourceType =
            entries.firstOrNull { it.name == raw } ?: AUDIUS
    }
}

enum class SortOption(val label: String) {
    RELEVANCE("Relevância"),
    POPULARITY("Popularidade"),
    DATE_NEWEST("Mais recentes"),
    DATE_OLDEST("Mais antigas"),
    DURATION_DESC("Maior duração")
}

enum class LibrarySortOption(val label: String) {
    RECENT("Recentes"),
    ALPHABETICAL("A–Z")
}

enum class EqPreset(
    val displayName: String,
    val bandLevelsMillibels: List<Int>,
    val bassBoostStrength: Int
) {
    FLAT("Neutro (Flat)", listOf(0, 0, 0, 0, 0), 0),
    BASS_BOOST("Graves Intensos", listOf(500, 350, 0, 100, 150), 700),
    VOCAL("Voz & Podcasts", listOf(-150, 100, 450, 350, 100), 150),
    ELECTRONIC("Eletrônica", listOf(450, 200, -100, 250, 450), 550),
    ACOUSTIC("Acústico", listOf(250, 150, 100, 250, 300), 250),
    NIGHT("Modo Noturno", listOf(-200, 100, 250, 150, -150), 200),
    CUSTOM("Personalizado", listOf(0, 0, 0, 0, 0), 300);

    companion object {
        fun fromRaw(raw: String?): EqPreset =
            entries.firstOrNull { it.name == raw } ?: FLAT
    }
}

data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val audioUrl: String,
    val durationMs: Long = 0L,
    val sourceType: SourceType = SourceType.AUDIUS,
    val genre: String = "Música",
    val popularityScore: Long = 0L,
    val releaseDateMillis: Long = 0L
) {
    val firestoreDocId: String
        get() = sanitizeFirestoreId(id)
}

data class PodcastShow(
    val id: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val feedUrl: String,
    val genre: String = "Podcast",
    val episodeCount: Int = 0,
    val popularityScore: Long = 0L,
    val releaseDateMillis: Long = 0L
)

data class FollowedPodcast(
    val id: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val feedUrl: String,
    val genre: String,
    val episodeCount: Int
) {
    fun toPodcastShow(): PodcastShow = PodcastShow(
        id = id,
        title = title,
        author = author,
        artworkUrl = artworkUrl,
        feedUrl = feedUrl,
        genre = genre,
        episodeCount = episodeCount
    )
}

data class PlaybackProgress(
    val trackId: String,
    val positionMs: Long,
    val durationMs: Long
) {
    val ratio: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class LyricLine(
    val timestampMs: Long?,
    val text: String
)

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data object Loading : LyricsUiState
    data class Synced(val lines: List<LyricLine>) : LyricsUiState
    data class Plain(val lines: List<LyricLine>) : LyricsUiState
    data object Unavailable : LyricsUiState
}

data class DailyMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: Long,
    val tracks: List<AudioTrack>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AudioQualityOption(val label: String, val subtitle: String) {
    HIGH("Alta (320 kbps)", "Melhor fidelidade para fones e caixas"),
    NORMAL("Equilibrada (160 kbps)", "Equilíbrio entre clareza e espaço"),
    DATA_SAVER("Economia de Dados (96 kbps)", "Ideal para redes móveis e economia")
    ;
    companion object {
        fun fromRaw(raw: String?): AudioQualityOption =
            entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

data class DownloadedTrack(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val remoteAudioUrl: String,
    val localFilePath: String,
    val durationMs: Long = 0L,
    val sourceType: SourceType = SourceType.AUDIUS,
    val genre: String = "Música",
    val fileSizeBytes: Long = 0L,
    val downloadedAtMs: Long = 0L
) {
    fun toAudioTrack(): AudioTrack = AudioTrack(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioUrl = remoteAudioUrl,
        durationMs = durationMs,
        sourceType = sourceType,
        genre = genre.ifBlank { "Offline" },
        releaseDateMillis = downloadedAtMs
    )
}

data class TrackBookmark(
    val id: String,
    val trackDocId: String,
    val trackTitle: String,
    val positionMs: Long,
    val note: String,
    val createdAtMs: Long
)

data class UserProfile(
    val displayName: String = "Ouvinte Spotycraft",
    val photoUrl: String? = null,
    val preferredGenre: String = "Tudo",
    val eqPreset: String = EqPreset.FLAT.name,
    val eqBands: List<Long> = listOf(0L, 0L, 0L, 0L, 0L),
    val bassBoostStrength: Long = 0L,
    val playbackSpeed: Double = 1.0,
    val crossfadeSeconds: Int = 0,
    val isOfflineMode: Boolean = false,
    val audioQuality: String = AudioQualityOption.HIGH.name,
    val wifiOnlyDownloads: Boolean = false,
    val normalizeVolume: Boolean = false,
    val totalListeningSeconds: Long = 0L,
    val tracksPlayedCount: Long = 0L
)

data class LikedTrack(
    val id: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SourceType.AUDIUS.name,
    val genre: String = ""
) {
    fun toAudioTrack(): AudioTrack = AudioTrack(
        id = trackId.ifBlank { id },
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = SourceType.fromRaw(sourceType),
        genre = genre.ifBlank { "Música" }
    )
}

data class UserPlaylist(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val coverUrl: String = "",
    val trackCount: Long = 0L,
    val isOnlineSynced: Boolean = false,
    val isPublicOnline: Boolean = false,
    val isOfflineEnabled: Boolean = false,
    val cloudId: String = "",
    val ownerName: String = ""
)

data class PlaylistTrack(
    val id: String = "",
    val playlistId: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SourceType.AUDIUS.name,
    val genre: String = "",
    val position: Long = 0L
) {
    fun toAudioTrack(): AudioTrack = AudioTrack(
        id = trackId.ifBlank { id },
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = SourceType.fromRaw(sourceType),
        genre = genre.ifBlank { "Música" }
    )
}

data class ListeningEntry(
    val id: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val artworkUrl: String = "",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SourceType.AUDIUS.name,
    val genre: String = ""
) {
    fun toAudioTrack(): AudioTrack = AudioTrack(
        id = trackId.ifBlank { id },
        title = title,
        artist = artist,
        album = "",
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = SourceType.fromRaw(sourceType),
        genre = genre.ifBlank { "Música" }
    )
}

fun sanitizeFirestoreId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").trim('_').take(120)
    return cleaned.ifBlank { "track_${raw.hashCode().toUInt()}" }
}

@androidx.annotation.Keep
@com.google.firebase.firestore.IgnoreExtraProperties
data class PublishedTrack(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val publisherId: String = "",
    val publisherName: String = "",
    val title: String = "",
    val artistName: String = "",
    val album: String = "",
    val genre: String = "Pop",
    val description: String = "",
    val audioUrl: String = "",
    val coverUrl: String = "",
    val durationMs: Long = 0L,
    val visibility: String = "public",
    val playsCount: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: com.google.firebase.Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: com.google.firebase.Timestamp? = null
) {
    fun toAudioTrack(): AudioTrack = AudioTrack(
        id = "pub_$id",
        title = title,
        artist = artistName.ifBlank { publisherName },
        album = album,
        artworkUrl = coverUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = SourceType.COMMUNITY,
        genre = genre.ifBlank { "Comunidade" },
        popularityScore = playsCount + 5000L,
        releaseDateMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@androidx.annotation.Keep
@com.google.firebase.firestore.IgnoreExtraProperties
data class PublicPlaylist(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val name: String = "",
    val description: String = "",
    val coverUrl: String = "",
    val genre: String = "Mix",
    val trackCount: Long = 0L,
    val visibility: String = "public",
    val likesCount: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: com.google.firebase.Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: com.google.firebase.Timestamp? = null
)

@androidx.annotation.Keep
@com.google.firebase.firestore.IgnoreExtraProperties
data class PublicPlaylistTrack(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val ownerId: String = "",
    val playlistId: String = "",
    val visibility: String = "public",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SourceType.AUDIUS.name,
    val genre: String = "",
    val position: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: com.google.firebase.Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: com.google.firebase.Timestamp? = null
) {
    fun toAudioTrack(): AudioTrack = AudioTrack(
        id = trackId.ifBlank { id },
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioUrl = audioUrl,
        durationMs = durationMs,
        sourceType = SourceType.fromRaw(sourceType),
        genre = genre.ifBlank { "Música" }
    )
}


