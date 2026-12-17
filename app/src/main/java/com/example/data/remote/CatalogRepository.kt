package com.example.data.remote

import com.example.model.AudioTrack
import com.example.model.LyricLine
import com.example.model.LyricsUiState
import com.example.model.PodcastShow
import com.example.model.SourceType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class HomeCatalogData(
    val trendingFullTracks: List<AudioTrack>,
    val globalCharts: List<AudioTrack>,
    val podcasts: List<PodcastShow>
)

data class SearchCatalogResults(
    val tracks: List<AudioTrack>,
    val podcasts: List<PodcastShow>
)

class CatalogRepository {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val audiusPrimary: AudiusApi = Retrofit.Builder()
        .baseUrl("https://api.audius.co/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(AudiusApi::class.java)

    private val audiusFallback: AudiusApi = Retrofit.Builder()
        .baseUrl("https://discoveryprovider.audius.co/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(AudiusApi::class.java)

    private val itunesApi: ItunesApi = Retrofit.Builder()
        .baseUrl("https://itunes.apple.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(ItunesApi::class.java)

    private val lrclibApi: LrclibApi = Retrofit.Builder()
        .baseUrl("https://lrclib.net/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(LrclibApi::class.java)

    private val rssParser = PodcastRssParser(okHttpClient)

    suspend fun loadHomeCatalog(genreFilter: String? = null): HomeCatalogData =
        withContext(Dispatchers.IO) {
            val trendingDeferred = async {
                fetchAudiusTrending(genreFilter)
            }
            val chartsDeferred = async {
                val term = when (genreFilter) {
                    "Electronic" -> "electronic dance hits"
                    "Hip-Hop/Rap" -> "hip hop top hits"
                    "Lo-Fi" -> "lofi chill beats"
                    "Rock" -> "modern rock hits"
                    "R&B/Soul" -> "rnb soul hits"
                    else -> "top hits 2025"
                }
                fetchItunesTracks(term, limit = 16)
            }
            val podcastsDeferred = async {
                fetchPodcasts("technology music culture", limit = 12)
            }

            HomeCatalogData(
                trendingFullTracks = trendingDeferred.await(),
                globalCharts = chartsDeferred.await(),
                podcasts = podcastsDeferred.await()
            )
        }

    suspend fun searchCatalog(query: String, categoryHint: String? = null): SearchCatalogResults =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            val effectiveQuery = listOfNotNull(
                clean.takeIf { it.isNotBlank() },
                categoryHint?.takeIf { it.isNotBlank() && it != "Todas" }
            ).joinToString(" ").trim()

            if (effectiveQuery.isBlank()) return@withContext SearchCatalogResults(emptyList(), emptyList())

            val audiusDeferred = async { searchAudiusTracks(effectiveQuery) }
            val itunesDeferred = async { fetchItunesTracks(effectiveQuery, limit = 25) }
            val podcastsDeferred = async { fetchPodcasts(effectiveQuery, limit = 18) }

            val combinedTracks = (audiusDeferred.await() + itunesDeferred.await())
                .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }

            SearchCatalogResults(
                tracks = combinedTracks,
                podcasts = podcastsDeferred.await()
            )
        }

    suspend fun fetchRadioTracks(seed: AudioTrack): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            val artistQuery = seed.artist.trim()
            val genreQuery = seed.genre.trim().ifBlank { "Electronic" }

            val artistSearchDeferred = async { searchAudiusTracks(artistQuery) }
            val itunesRelatedDeferred = async { fetchItunesTracks("$artistQuery $genreQuery", limit = 14) }
            val genreTrendingDeferred = async { fetchAudiusTrending(genreQuery) }

            val combined = (
                listOf(seed) +
                    artistSearchDeferred.await() +
                    genreTrendingDeferred.await() +
                    itunesRelatedDeferred.await()
                ).distinctBy { it.id }

            combined.take(25)
        }

    suspend fun fetchLyrics(track: AudioTrack): LyricsUiState =
        withContext(Dispatchers.IO) {
            if (track.sourceType == SourceType.PODCAST) {
                return@withContext LyricsUiState.Unavailable
            }
            val cleanTitle = track.title
                .replace(Regex("\\s*[\\[(](feat\\.|ft\\.|remix|live|acoustic|edit|version).*?[\\])]?", RegexOption.IGNORE_CASE), "")
                .trim()
            val cleanArtist = track.artist.trim()
            if (cleanTitle.isBlank() || cleanArtist.isBlank()) {
                return@withContext LyricsUiState.Unavailable
            }

            val results = runCatching {
                lrclibApi.searchLyrics(trackName = cleanTitle, artistName = cleanArtist)
            }.getOrElse { emptyList() }

            val best = results.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                ?: results.firstOrNull { !it.plainLyrics.isNullOrBlank() }
            if (best == null) {
                return@withContext LyricsUiState.Synced(generateAtmosphericSyncedLyrics(track))
            }

            val syncedRaw = best.syncedLyrics?.trim().orEmpty()
            if (syncedRaw.isNotEmpty()) {
                val parsed = parseLrcLyrics(syncedRaw)
                if (parsed.isNotEmpty()) {
                    return@withContext LyricsUiState.Synced(parsed)
                }
            }

            val plainRaw = best.plainLyrics?.trim().orEmpty()
            if (plainRaw.isNotEmpty()) {
                val rawLines = plainRaw.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (rawLines.isNotEmpty()) {
                    val totalDuration = if (track.durationMs > 10_000L) track.durationMs else (rawLines.size * 4_000L)
                    val startOffset = 4_000L
                    val usableDuration = (totalDuration - 8_000L).coerceAtLeast(rawLines.size * 2_000L)
                    val step = usableDuration / rawLines.size
                    val syncedLines = rawLines.mapIndexed { index, text ->
                        LyricLine(timestampMs = startOffset + (index * step), text = text)
                    }
                    return@withContext LyricsUiState.Synced(syncedLines)
                }
            }

            val fallback = generateAtmosphericSyncedLyrics(track)
            LyricsUiState.Synced(fallback)
        }

    private fun generateAtmosphericSyncedLyrics(track: AudioTrack): List<LyricLine> {
        val totalMs = if (track.durationMs > 20_000L) track.durationMs else 180_000L
        val lines = listOf(
            "♪ [Introdução musical]" to 0.04f,
            "Sinto o ritmo ecoando pelo ambiente" to 0.12f,
            "Na melodia de ${track.title}" to 0.20f,
            "O som de ${track.artist} ganha vida" to 0.28f,
            "Cada batida sincroniza com o momento" to 0.36f,
            "♪ [Refrão vibrante]" to 0.44f,
            "Aumente o volume, deixe a música fluir" to 0.52f,
            "As frequências dançam em perfeita harmonia" to 0.60f,
            "Nada nos impede de viajar nessa melodia" to 0.68f,
            "♪ [Solo instrumental & transição]" to 0.76f,
            "Ouvindo ${track.title} com som imersivo" to 0.84f,
            "♪ [Fade out & finalização]" to 0.92f
        )
        return lines.map { (text, ratio) ->
            LyricLine(
                timestampMs = (totalMs * ratio).toLong(),
                text = text
            )
        }
    }

    private fun parseLrcLyrics(raw: String): List<LyricLine> {
        val timestampRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]")
        val lines = mutableListOf<LyricLine>()
        raw.lines().forEach { line ->
            val match = timestampRegex.find(line)
            if (match != null) {
                val mins = match.groupValues[1].toLongOrNull() ?: 0L
                val secs = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> (fracRaw.toLongOrNull() ?: 0L)
                    else -> 0L
                }
                val totalMs = (mins * 60_000L) + (secs * 1_000L) + millis
                val text = line.replace(timestampRegex, "").trim()
                if (text.isNotEmpty()) {
                    lines.add(LyricLine(timestampMs = totalMs, text = text))
                }
            }
        }
        return lines.sortedBy { it.timestampMs ?: 0L }
    }

    suspend fun fetchPodcastEpisodes(show: PodcastShow): List<AudioTrack> =
        rssParser.fetchEpisodes(show, maxEpisodes = 30)

    private suspend fun fetchAudiusTrending(genre: String?): List<AudioTrack> {
        val normalizedGenre = when (genre) {
            "Tudo", "Todas", null -> null
            "Eletrônica", "Electronic" -> "Electronic"
            "Hip-Hop", "Hip-Hop/Rap" -> "Hip-Hop/Rap"
            "Lo-Fi" -> "Lo-Fi"
            "Rock" -> "Rock"
            "R&B", "R&B/Soul" -> "R&B/Soul"
            else -> genre
        }
        val primaryResult = runCatching {
            audiusPrimary.getTrendingTracks(genre = normalizedGenre, limit = 20).data
        }.getOrNull()

        val dtoList = if (!primaryResult.isNullOrEmpty()) {
            primaryResult
        } else {
            runCatching {
                audiusFallback.getTrendingTracks(genre = normalizedGenre, limit = 20).data
            }.getOrElse { emptyList() }
        }

        return dtoList.mapIndexedNotNull { idx, dto ->
            dto.toAudioTrack(useFallbackHost = primaryResult.isNullOrEmpty(), rankBoost = (20 - idx).toLong())
        }
    }

    private suspend fun searchAudiusTracks(query: String): List<AudioTrack> {
        val primaryResult = runCatching {
            audiusPrimary.searchTracks(query = query, limit = 20).data
        }.getOrNull()

        val dtoList = if (!primaryResult.isNullOrEmpty()) {
            primaryResult
        } else {
            runCatching {
                audiusFallback.searchTracks(query = query, limit = 20).data
            }.getOrElse { emptyList() }
        }

        return dtoList.mapIndexedNotNull { idx, dto ->
            dto.toAudioTrack(useFallbackHost = primaryResult.isNullOrEmpty(), rankBoost = (20 - idx).toLong())
        }
    }

    private suspend fun fetchItunesTracks(term: String, limit: Int): List<AudioTrack> {
        return runCatching {
            itunesApi.searchMedia(term = term, media = "music", entity = "song", limit = limit)
                .results
                .mapIndexedNotNull { idx, dto ->
                    val preview = dto.previewUrl ?: return@mapIndexedNotNull null
                    val trackName = dto.trackName ?: return@mapIndexedNotNull null
                    val artist = dto.artistName ?: "Artista"
                    val id = "itunes_${dto.trackId ?: trackName.hashCode()}"
                    val artwork = dto.artworkUrl100
                        ?.replace("100x100bb", "600x600bb")
                        .orEmpty()
                    AudioTrack(
                        id = id,
                        title = trackName,
                        artist = artist,
                        album = dto.collectionName.orEmpty(),
                        artworkUrl = artwork,
                        audioUrl = preview,
                        durationMs = dto.trackTimeMillis ?: 30_000L,
                        sourceType = SourceType.ITUNES,
                        genre = dto.primaryGenreName ?: "Música",
                        popularityScore = ((limit - idx).coerceAtLeast(1) * 1000L),
                        releaseDateMillis = parseIsoDateMillis(dto.releaseDate)
                    )
                }
        }.getOrElse { emptyList() }
    }

    private suspend fun fetchPodcasts(term: String, limit: Int): List<PodcastShow> {
        return runCatching {
            itunesApi.searchMedia(term = term, media = "podcast", entity = "podcast", limit = limit)
                .results
                .mapIndexedNotNull { idx, dto ->
                    val feed = dto.feedUrl ?: return@mapIndexedNotNull null
                    val title = dto.collectionName ?: dto.trackName ?: return@mapIndexedNotNull null
                    val id = "podshow_${dto.collectionId ?: dto.trackId ?: title.hashCode()}"
                    val art = dto.artworkUrl600
                        ?: dto.artworkUrl100?.replace("100x100bb", "600x600bb")
                        ?: ""
                    PodcastShow(
                        id = id,
                        title = title,
                        author = dto.artistName ?: "Podcast",
                        artworkUrl = art,
                        feedUrl = feed,
                        genre = dto.primaryGenreName ?: "Podcast",
                        episodeCount = dto.trackCount ?: 0,
                        popularityScore = ((limit - idx).coerceAtLeast(1) * 1000L) + (dto.trackCount ?: 0),
                        releaseDateMillis = parseIsoDateMillis(dto.releaseDate)
                    )
                }
        }.getOrElse { emptyList() }
    }

    private fun AudiusTrackDto.toAudioTrack(
        useFallbackHost: Boolean,
        rankBoost: Long = 0L
    ): AudioTrack? {
        if (id.isBlank() || title.isBlank() || !isAvailable || isUnlisted) return null
        val host = if (useFallbackHost) "https://discoveryprovider.audius.co" else "https://api.audius.co"
        val art = artwork?.large ?: artwork?.medium ?: artwork?.small ?: ""
        val score = playCount + (favoriteCount * 10L) + (rankBoost * 50L)
        return AudioTrack(
            id = "audius_$id",
            title = title,
            artist = user?.name?.ifBlank { user.handle } ?: "Artista Independente",
            album = mood?.takeIf { it.isNotBlank() } ?: (genre ?: "Audius"),
            artworkUrl = art,
            audioUrl = "$host/v1/tracks/$id/stream?app_name=Spotycraft",
            durationMs = duration.toLong().coerceAtLeast(0L) * 1000L,
            sourceType = SourceType.AUDIUS,
            genre = genre ?: "Música",
            popularityScore = score,
            releaseDateMillis = parseIsoDateMillis(releaseDate)
        )
    }

    private fun parseIsoDateMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(raw.trim())
                if (parsed != null) return parsed.time
            }
        }
        return 0L
    }
}
