package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

interface AudiusApi {
    @GET("v1/tracks/trending")
    suspend fun getTrendingTracks(
        @Query("genre") genre: String? = null,
        @Query("time") time: String = "week",
        @Query("limit") limit: Int = 20,
        @Query("app_name") appName: String = "Spotycraft"
    ): AudiusTracksResponse

    @GET("v1/tracks/search")
    suspend fun searchTracks(
        @Query("query") query: String,
        @Query("limit") limit: Int = 25,
        @Query("app_name") appName: String = "Spotycraft"
    ): AudiusTracksResponse
}

@JsonClass(generateAdapter = true)
data class AudiusTracksResponse(
    val data: List<AudiusTrackDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudiusTrackDto(
    val id: String = "",
    val title: String = "",
    val duration: Int = 0,
    val genre: String? = null,
    val mood: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "play_count") val playCount: Long = 0L,
    @Json(name = "favorite_count") val favoriteCount: Long = 0L,
    @Json(name = "is_available") val isAvailable: Boolean = true,
    @Json(name = "is_unlisted") val isUnlisted: Boolean = false,
    val user: AudiusUserDto? = null,
    val artwork: AudiusArtworkDto? = null
)

@JsonClass(generateAdapter = true)
data class AudiusUserDto(
    val id: String = "",
    val name: String = "",
    val handle: String = ""
)

@JsonClass(generateAdapter = true)
data class AudiusArtworkDto(
    @Json(name = "150x150") val small: String? = null,
    @Json(name = "480x480") val medium: String? = null,
    @Json(name = "1000x1000") val large: String? = null
)

interface ItunesApi {
    @GET("search")
    suspend fun searchMedia(
        @Query("term") term: String,
        @Query("media") media: String = "music",
        @Query("entity") entity: String? = null,
        @Query("limit") limit: Int = 25,
        @Query("country") country: String = "US"
    ): ItunesSearchResponse
}

@JsonClass(generateAdapter = true)
data class ItunesSearchResponse(
    val resultCount: Int = 0,
    val results: List<ItunesItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ItunesItemDto(
    val trackId: Long? = null,
    val collectionId: Long? = null,
    val trackName: String? = null,
    val collectionName: String? = null,
    val artistName: String? = null,
    val previewUrl: String? = null,
    val feedUrl: String? = null,
    val artworkUrl100: String? = null,
    val artworkUrl600: String? = null,
    val trackTimeMillis: Long? = null,
    val primaryGenreName: String? = null,
    val releaseDate: String? = null,
    val trackCount: Int? = null
)

interface LrclibApi {
    @GET("api/search")
    suspend fun searchLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String
    ): List<LrclibRecordDto>
}

@JsonClass(generateAdapter = true)
data class LrclibRecordDto(
    val id: Long = 0L,
    val trackName: String? = null,
    val artistName: String? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)
