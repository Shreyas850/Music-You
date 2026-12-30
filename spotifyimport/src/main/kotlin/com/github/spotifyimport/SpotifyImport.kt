package com.github.spotifyimport

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.BrowserUserAgent
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.compression.deflate
import io.ktor.client.plugins.compression.gzip
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Imports public Spotify playlists by reading the public embed page (no account required).
 *
 * The embed page ships a `__NEXT_DATA__` JSON document that contains the playlist name and its
 * track list (title + artist). Tracks are then resolved to playable songs by the caller.
 */
object SpotifyImport {
    private val client by lazy {
        HttpClient(OkHttp) {
            BrowserUserAgent()
            expectSuccess = false
            install(ContentEncoding) {
                gzip()
                deflate()
            }
        }
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Track(
        val title: String,
        val artist: String,
        val durationMs: Long? = null
    )

    data class Playlist(
        val name: String,
        val tracks: List<Track>
    )

    private val playlistIdRegex = Regex("playlist[/:]([A-Za-z0-9]+)")

    fun extractPlaylistId(url: String): String? =
        playlistIdRegex.find(url.trim())?.groupValues?.getOrNull(1)

    /** Parses free-form `Artist - Title` (or `Title - Artist`) lines into tracks. */
    fun parseTrackList(text: String): List<Track> =
        text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull(::parseLine)

    private fun parseLine(line: String): Track? {
        val separators = listOf(" - ", " – ", " — ", "\t", "|")
        for (separator in separators) {
            val index = line.indexOf(separator)
            if (index > 0 && index < line.length - separator.length) {
                val artist = line.substring(0, index).trim()
                val title = line.substring(index + separator.length).trim()
                if (artist.isNotEmpty() && title.isNotEmpty()) return Track(title = title, artist = artist)
            }
        }
        return Track(title = line, artist = "")
    }

    suspend fun fetchPlaylist(url: String): Result<Playlist?> = runCatching {
        val id = extractPlaylistId(url) ?: return@runCatching null
        val response = client.get("https://open.spotify.com/embed/playlist/$id")
        if (!response.status.isSuccess()) return@runCatching null
        parsePlaylistPage(response.bodyAsText(), id)
    }

    internal suspend fun parsePlaylistPage(html: String, fallbackName: String = "Imported playlist"): Playlist? =
        withContext(Dispatchers.Default) {
            val jsonStart = html.indexOf("__NEXT_DATA__")
            if (jsonStart == -1) return@withContext null
            val scriptStart = html.indexOf('>', jsonStart).takeIf { it != -1 } ?: return@withContext null
            val scriptEnd = html.indexOf("</script>", scriptStart).takeIf { it != -1 } ?: return@withContext null
            val document = runCatching { json.parseToJsonElement(html.substring(scriptStart + 1, scriptEnd)) }.getOrNull()
                ?: return@withContext null

            val entity = findEntity(document) ?: return@withContext null
            val name = entity["name"]?.jsonPrimitive?.contentOrNull() ?: fallbackName
            val trackList = entity["trackList"] as? JsonArray ?: return@withContext Playlist(name, emptyList())

            val tracks = trackList.mapNotNull { element ->
                val track = element as? JsonObject ?: return@mapNotNull null
                val title = track["title"]?.jsonPrimitive?.contentOrNull() ?: return@mapNotNull null
                val artist = track["subtitle"]?.jsonPrimitive?.contentOrNull().orEmpty()
                val duration = track["duration"]?.jsonPrimitive?.contentOrNull()?.toLongOrNull()
                Track(title = title, artist = artist, durationMs = duration)
            }

            Playlist(name = name, tracks = tracks)
        }

    /** Walks the JSON tree until it finds an object that holds a `trackList` array. */
    private fun findEntity(element: kotlinx.serialization.json.JsonElement): JsonObject? {
        val objectValue = element as? JsonObject ?: run {
            (element as? JsonArray)?.forEach { child ->
                findEntity(child)?.let { return it }
            }
            return null
        }

        if (objectValue.containsKey("trackList")) return objectValue

        objectValue.values.forEach { value ->
            findEntity(value)?.let { return it }
        }
        return null
    }

    private fun kotlinx.serialization.json.JsonPrimitive.contentOrNull(): String? =
        content.takeIf { it.isNotBlank() && it != "null" }
}
