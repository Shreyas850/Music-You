package com.github.scrobbler

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.security.MessageDigest

data class ScrobbleTrack(
    val artist: String,
    val title: String,
    val album: String? = null,
    val durationSeconds: Int? = null,
    val timestampSeconds: Long = System.currentTimeMillis() / 1000
)

/** A service that accepts "now playing" scrobbles. */
interface Scrobbler {
    suspend fun test(): Result<Unit>
    suspend fun scrobble(track: ScrobbleTrack): Result<Unit>
}

private val json = Json { ignoreUnknownKeys = true }

private fun String.md5(): String =
    MessageDigest.getInstance("MD5").digest(toByteArray()).joinToString("") { "%02x".format(it) }

private suspend fun HttpResponse.requireSuccess(message: String) {
    if (!status.isSuccess()) error("$message (${status.value})")
}

/** Scrobbles listens to [ListenBrainz](https://listenbrainz.org) using a user token. */
class ListenBrainzScrobbler(
    private val token: String,
    private val baseUrl: String = "https://api.listenbrainz.org"
) : Scrobbler {
    private val client = HttpClient(OkHttp) {
        expectSuccess = false
        install(ContentNegotiation) { json(json) }
    }

    @Serializable
    private data class Payload(val listen_type: String, val payload: List<Listen>)

    @Serializable
    private data class Listen(
        val listened_at: Long,
        val track_metadata: TrackMetadata
    )

    @Serializable
    private data class TrackMetadata(
        val artist_name: String,
        val track_name: String,
        val release_name: String? = null,
        val additional_info: AdditionalInfo? = null
    )

    @Serializable
    private data class AdditionalInfo(val duration_ms: Long? = null)

    override suspend fun test(): Result<Unit> = runCatching {
        val response = client.post("$baseUrl/1/validate-token") {
            header("Authorization", "Token $token")
        }
        response.requireSuccess("ListenBrainz token is invalid")
    }.recoverIfCancelled()

    override suspend fun scrobble(track: ScrobbleTrack): Result<Unit> = runCatching {
        if (track.artist.isBlank() || track.title.isBlank()) return@runCatching

        val response = client.post("$baseUrl/1/submit-listens") {
            header("Authorization", "Token $token")
            contentType(ContentType.Application.Json)
            setBody(
                Payload(
                    listen_type = "single",
                    payload = listOf(
                        Listen(
                            listened_at = track.timestampSeconds,
                            track_metadata = TrackMetadata(
                                artist_name = track.artist,
                                track_name = track.title,
                                release_name = track.album,
                                additional_info = track.durationSeconds?.let {
                                    AdditionalInfo(duration_ms = it * 1000L)
                                }
                            )
                        )
                    )
                )
            )
        }
        response.requireSuccess("ListenBrainz rejected the scrobble")
    }.recoverIfCancelled()
}

/** Scrobbles listens to Last.fm using a desktop session key. */
class LastFmScrobbler(
    private val apiKey: String,
    private val apiSecret: String,
    private var sessionKey: String = ""
) : Scrobbler {
    private val client = HttpClient(OkHttp) {
        expectSuccess = false
        install(ContentNegotiation) { json(json) }
    }

    @Serializable
    private data class AuthResponse(val session: Session? = null) {
        @Serializable
        data class Session(val key: String, val name: String? = null)
    }

    @Serializable
    private data class ErrorResponse(val error: Int? = null, val message: String? = null)

    private fun signature(params: Map<String, String>): String =
        (params.toSortedMap().entries.joinToString("") { (key, value) -> "$key$value" } + apiSecret).md5()

    private fun encode(pairs: Map<String, String>): String =
        pairs.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }

    /**
     * Authenticates with a username and password (`auth.getMobileSession`) and returns the
     * resulting session key.
     */
    suspend fun authenticate(username: String, password: String): Result<String> = runCatching {
        val params = mapOf(
            "api_key" to apiKey,
            "method" to "auth.getMobileSession",
            "password" to password,
            "username" to username
        )
        val response = client.post("https://ws.audioscrobbler.com/2.0/") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(encode(params + mapOf("api_sig" to signature(params), "format" to "json")))
        }
        response.requireSuccess("Last.fm authentication failed")
        val key = response.body<AuthResponse>().session?.key
            ?: response.body<ErrorResponse>().message?.let { error("Last.fm: $it") }
            ?: error("Last.fm did not return a session")
        sessionKey = key
        key
    }.recoverIfCancelled()

    override suspend fun test(): Result<Unit> = runCatching {
        if (sessionKey.isBlank()) error("Not signed in to Last.fm")
        val params = mapOf(
            "api_key" to apiKey,
            "method" to "user.getInfo",
            "sk" to sessionKey
        )
        val response = client.post("https://ws.audioscrobbler.com/2.0/") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(encode(params + mapOf("api_sig" to signature(params), "format" to "json")))
        }
        response.requireSuccess("Last.fm rejected the session")
    }.recoverIfCancelled()

    override suspend fun scrobble(track: ScrobbleTrack): Result<Unit> = runCatching {
        if (sessionKey.isBlank()) error("Not signed in to Last.fm")
        if (track.artist.isBlank() || track.title.isBlank()) return@runCatching

        val params = buildMap {
            put("api_key", apiKey)
            put("artist", track.artist)
            put("track", track.title)
            put("timestamp", track.timestampSeconds.toString())
            put("sk", sessionKey)
            put("method", "track.scrobble")
            track.album?.takeIf { it.isNotBlank() }?.let { put("album", it) }
            track.durationSeconds?.let { put("duration", it.toString()) }
        }

        val response = client.post("https://ws.audioscrobbler.com/2.0/") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(encode(params + mapOf("api_sig" to signature(params), "format" to "json")))
        }
        response.requireSuccess("Last.fm rejected the scrobble")
    }.recoverIfCancelled()
}

private fun <T> Result<T>.recoverIfCancelled(): Result<T> {
    exceptionOrNull()?.let { if (it is CancellationException) throw it }
    return this
}
