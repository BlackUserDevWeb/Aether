package com.example.di

import android.content.Context
import com.example.BuildConfig
import com.example.data.artwork.ArtworkRepository
import com.example.data.local.db.AetherDatabase
import com.example.data.lyrics.GeniusMetadataProvider
import com.example.data.lyrics.LocalLrcProvider
import com.example.data.lyrics.LrcLibProvider
import com.example.data.lyrics.LyricsRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.CoverArtArchiveApi
import com.example.data.remote.DeezerSearchApi
import com.example.data.remote.GeniusApi
import com.example.data.remote.ITunesSearchApi
import com.example.data.remote.LrcLibApi
import com.example.data.remote.MusicBrainzApi
import com.example.data.repository.MusicLibraryRepository
import com.example.data.repository.StatsRepository
import com.example.data.scanner.MediaStoreScanner
import com.example.player.PlaybackController
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: AetherDatabase = AetherDatabase.getInstance(appContext)
    val preferencesRepository = UserPreferencesRepository(appContext)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json".toMediaType()

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "AetherMusic/${BuildConfig.VERSION_NAME} (aether-music-player@proton.me)")
                    .build()
                chain.proceed(request)
            }
            .addInterceptor(logging)
            .build()
    }

    private val apiOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private val lrcLibApi: LrcLibApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://lrclib.net/")
            .client(apiOkHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(LrcLibApi::class.java)
    }

    private val musicBrainzApi: MusicBrainzApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://musicbrainz.org/")
            .client(apiOkHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(MusicBrainzApi::class.java)
    }

    private val coverArtArchiveApi: CoverArtArchiveApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://coverartarchive.org/")
            .client(apiOkHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(CoverArtArchiveApi::class.java)
    }

    private val iTunesSearchApi: ITunesSearchApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://itunes.apple.com/")
            .client(apiOkHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(ITunesSearchApi::class.java)
    }

    private val deezerSearchApi: DeezerSearchApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.deezer.com/")
            .client(apiOkHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(DeezerSearchApi::class.java)
    }

    private val geniusOkHttpClient: OkHttpClient by lazy {
        apiOkHttpClient.newBuilder()
            .addInterceptor { chain ->
                val token = BuildConfig.GENIUS_ACCESS_TOKEN
                val req = chain.request().newBuilder().apply {
                    if (token.isNotBlank() && token != "MY_GENIUS_ACCESS_TOKEN") {
                        header("Authorization", "Bearer $token")
                    }
                }.build()
                chain.proceed(req)
            }
            .build()
    }

    private val geniusApi: GeniusApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.genius.com/")
            .client(geniusOkHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(GeniusApi::class.java)
    }

    val mediaStoreScanner = MediaStoreScanner(appContext, database.trackDao())

    val libraryRepository = MusicLibraryRepository(
        trackDao = database.trackDao(),
        playlistDao = database.playlistDao()
    )

    val statsRepository = StatsRepository(
        statsDao = database.statsDao(),
        trackDao = database.trackDao()
    )

    val artworkRepository = ArtworkRepository(
        context = appContext,
        trackDao = database.trackDao(),
        artworkDao = database.artworkDao(),
        musicBrainzApi = musicBrainzApi,
        coverArtArchiveApi = coverArtArchiveApi,
        iTunesSearchApi = iTunesSearchApi,
        deezerSearchApi = deezerSearchApi,
        okHttpClient = okHttpClient
    )

    val lyricsRepository = LyricsRepository(
        lyricsDao = database.lyricsDao(),
        trackDao = database.trackDao(),
        providers = listOf(
            LocalLrcProvider(),
            LrcLibProvider(lrcLibApi)
            // Future licensed providers (e.g. Musixmatch) can be plugged in here
        ),
        metadataProvider = GeniusMetadataProvider(geniusApi)
    )

    val playbackController by lazy {
        PlaybackController(
            context = appContext,
            libraryRepository = libraryRepository,
            artworkRepository = artworkRepository,
            preferencesRepository = preferencesRepository
        )
    }
}
