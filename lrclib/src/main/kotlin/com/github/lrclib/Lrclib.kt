package com.github.lrclib

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

/**
 * Client for [LRCLIB](https://lrclib.net), a free and open lyrics database that provides both
 * plain and time-synchronised lyrics.
 *
 * The API requires clients to identify themselves through the `User-Agent` header.
 */
object Lrclib {
    /**
     * LRCLIB asks clients to identify themselves; keep this in sync with `versionName` in
     * `app/build.gradle.kts` (the user agent is part of their identification policy).
     */
    const val VERSION = "1.2.4"
    internal const val USER_AGENT = "Music You/$VERSION (https://github.com/Shreyas850/Music-You)"

    private val client by lazy {
        HttpClient(OkHttp) {
            expectSuccess = false

            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        explicitNulls = false
                    }
                )
            }

            install(ContentEncoding) {
                gzip()
                deflate()
            }

            defaultRequest {
                url("https://lrclib.net")
                header("User-Agent", USER_AGENT)
                header("Lrclib-Client", USER_AGENT)
            }
        }
    }

    data class Lyrics(
        val synced: String?,
        val plain: String?,
        val instrumental: Boolean
    )

    @Serializable
    internal data class Record(
        val id: Long = 0,
        val trackName: String? = null,
        val artistName: String? = null,
        val albumName: String? = null,
        val duration: Double? = null,
        val instrumental: Boolean = false,
        val plainLyrics: String? = null,
        val syncedLyrics: String? = null,
    ) {
        fun toLyrics() = Lyrics(
            synced = syncedLyrics?.takeIf { it.isNotBlank() },
            plain = plainLyrics?.takeIf { it.isNotBlank() },
            instrumental = instrumental
        )
    }

    /**
     * Ranks search hits for a request. Kept internal so it can be unit tested without HTTP:
     * the `/api/search` fallback depends on "best title/artist match first, then closest
     * duration", and that ordering is the only thing that decides which lyrics a user gets.
     */
    internal fun rank(
        records: List<Record>,
        artist: String,
        title: String,
        durationSeconds: Long
    ): List<Record> {
        val titleLower = title.lowercase()
        val artistLower = artist.lowercase()
        return records
            .filter { it.syncedLyrics != null || it.plainLyrics != null || it.instrumental }
            .sortedWith(
                compareByDescending<Record> { record ->
                    val recordTitle = record.trackName?.lowercase().orEmpty()
                    val recordArtist = record.artistName?.lowercase().orEmpty()
                    var score = 0
                    if (recordTitle.contains(titleLower) || titleLower.contains(recordTitle)) score += 2
                    if (recordArtist.contains(artistLower) || artistLower.contains(recordArtist)) score += 1
                    score
                }.thenBy { record ->
                    if (durationSeconds > 0 && record.duration != null) {
                        abs(record.duration - durationSeconds)
                    } else {
                        0.0
                    }
                }
            )
    }

    /**
     * Looks up lyrics for a track. First tries a precise `/api/get` match (artist + title +
     * duration), then falls back to `/api/search` and picks the closest duration match.
     *
     * @param duration duration of the track in seconds, or `0` when unknown.
     */
    suspend fun lyrics(
        artist: String,
        title: String,
        album: String? = null,
        duration: Long = 0
    ): Result<Lyrics?> = runCatching {
        if (artist.isBlank() || title.isBlank()) return@runCatching null

        val exact = client.get("/api/get") {
            parameter("artist_name", artist)
            parameter("track_name", title)
            album?.takeIf { it.isNotBlank() }?.let { parameter("album_name", it) }
            if (duration > 0) parameter("duration", duration)
        }

        if (exact.status.isSuccess()) {
            val record = exact.body<Record>().toLyrics()
            if (record.synced != null || record.plain != null || record.instrumental) {
                return@runCatching record
            }
        }

        val search = client.get("/api/search") {
            parameter("q", "$artist $title")
        }

        if (!search.status.isSuccess()) return@runCatching null

        rank(search.body<List<Record>>(), artist, title, duration)
            .firstOrNull()
            ?.toLyrics()
    }.recoverIfCancelled()

    private fun <T> Result<T>.recoverIfCancelled(): Result<T> =
        exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
            .let { this }
}
