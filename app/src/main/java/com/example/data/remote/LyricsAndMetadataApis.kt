package com.example.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class LrcLibResponse(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

interface LrcLibApi {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String,
        @Query("album_name") albumName: String? = null,
        @Query("duration") durationSeconds: Int? = null
    ): Response<LrcLibResponse>

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String
    ): Response<List<LrcLibResponse>>
}

@Serializable
data class MusicBrainzSearchResponse(
    val releases: List<MusicBrainzRelease> = emptyList()
)

@Serializable
data class MusicBrainzRelease(
    val id: String,
    val title: String? = null,
    val score: Int? = null,
    @SerialName("artist-credit") val artistCredit: List<MusicBrainzArtistCredit> = emptyList()
)

@Serializable
data class MusicBrainzArtistCredit(
    val name: String? = null
)

interface MusicBrainzApi {
    @GET("ws/2/release")
    suspend fun searchReleases(
        @Query("query") query: String,
        @Query("fmt") format: String = "json",
        @Query("limit") limit: Int = 5
    ): Response<MusicBrainzSearchResponse>
}

@Serializable
data class CoverArtArchiveResponse(
    val images: List<CoverArtImage> = emptyList()
)

@Serializable
data class CoverArtImage(
    val front: Boolean = false,
    val image: String? = null,
    val thumbnails: CoverArtThumbnails? = null
)

@Serializable
data class CoverArtThumbnails(
    @SerialName("250") val size250: String? = null,
    @SerialName("500") val size500: String? = null,
    @SerialName("1200") val size1200: String? = null,
    val large: String? = null,
    val small: String? = null
)

interface CoverArtArchiveApi {
    @GET("release/{mbid}")
    suspend fun getReleaseArtwork(
        @Path("mbid") mbid: String
    ): Response<CoverArtArchiveResponse>
}

@Serializable
data class GeniusSearchEnvelope(
    val response: GeniusSearchResponse? = null
)

@Serializable
data class GeniusSearchResponse(
    val hits: List<GeniusHit> = emptyList()
)

@Serializable
data class GeniusHit(
    val type: String? = null,
    val result: GeniusSongResult? = null
)

@Serializable
data class GeniusSongResult(
    val id: Long? = null,
    val title: String? = null,
    val url: String? = null,
    @SerialName("primary_artist") val primaryArtist: GeniusArtist? = null
)

@Serializable
data class GeniusArtist(
    val name: String? = null
)

interface GeniusApi {
    @GET("search")
    suspend fun searchSongs(
        @Query("q") query: String
    ): Response<GeniusSearchEnvelope>
}
