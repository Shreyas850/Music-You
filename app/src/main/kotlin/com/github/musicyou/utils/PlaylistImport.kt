package com.github.musicyou.utils

import com.github.innertube.Innertube
import com.github.innertube.requests.searchPage
import com.github.innertube.utils.from
import com.github.musicyou.database
import com.github.musicyou.models.Playlist
import com.github.musicyou.models.SongPlaylistMap
import com.github.spotifyimport.SpotifyImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Turns an external playlist (Spotify link or pasted `Artist - Title` list) into a local Music You
 * playlist, matching every entry against the YouTube Music catalogue.
 */
object PlaylistImport {
    data class ImportResult(
        val playlistId: Long,
        val matched: Int,
        val total: Int
    )

    sealed interface Source {
        data class SpotifyUrl(val url: String) : Source
        data class TrackList(val name: String, val text: String) : Source
    }

    suspend fun import(
        source: Source,
        onProgress: (matched: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<ImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = when (source) {
                is Source.SpotifyUrl -> SpotifyImport.fetchPlaylist(source.url).getOrNull()
                    ?: error("Could not read that Spotify playlist")

                is Source.TrackList -> SpotifyImport.Playlist(
                    name = source.name.takeIf { it.isNotBlank() } ?: "Imported playlist",
                    tracks = SpotifyImport.parseTrackList(source.text)
                )
            }

            require(playlist.tracks.isNotEmpty()) { "No tracks were found in that playlist" }

            val matchedSongIds = ArrayList<String>(playlist.tracks.size)
            var matched = 0

            playlist.tracks.forEach { track ->
                onProgress(matched, playlist.tracks.size)

                val query = listOf(track.title, track.artist)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")

                val best = resolveSong(query, track.durationMs)
                if (best != null) {
                    val mediaItem = best.asMediaItem
                    database.transaction {
                        database.insert(mediaItem)
                    }
                    matchedSongIds.add(mediaItem.mediaId)
                    matched++
                }
            }

            val playlistId = createPlaylist(playlist.name, matchedSongIds)

            onProgress(matched, playlist.tracks.size)
            ImportResult(playlistId = playlistId, matched = matched, total = playlist.tracks.size)
        }
    }

    private suspend fun resolveSong(query: String, durationMs: Long?): Innertube.SongItem? {
        if (query.isBlank()) return null

        val page = Innertube.searchPage(
            query = query,
            params = Innertube.SearchFilter.Song.value,
            fromMusicShelfRendererContent = Innertube.SongItem.Companion::from
        )?.getOrNull() ?: return null

        val candidates = page.items.orEmpty()
        if (candidates.isEmpty()) return null

        return if (durationMs != null && durationMs > 0) {
            candidates.minByOrNull { candidate ->
                val candidateSeconds = parseDurationSeconds(candidate.durationText)
                if (candidateSeconds == null) {
                    Long.MAX_VALUE
                } else {
                    abs(candidateSeconds * 1000L - durationMs)
                }
            }
        } else {
            candidates.first()
        }
    }

    private fun parseDurationSeconds(durationText: String?): Long? {
        if (durationText.isNullOrBlank()) return null
        val parts = durationText.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    /**
     * Inserts the playlist row and links every matched song to it. The database runs its
     * transactions on a single executor, so the id read-back below observes the committed row.
     */
    private suspend fun createPlaylist(name: String, songIds: List<String>): Long {
        database.transaction {
            database.insert(Playlist(name = name))
        }

        val playlistId = suspendCoroutine { continuation ->
            database.query {
                continuation.resume(database.playlistIdByName(name))
            }
        }

        if (playlistId == null || playlistId == -1L) return -1L

        var position = 0
        database.transaction {
            songIds.forEach { songId ->
                database.insert(
                    SongPlaylistMap(
                        songId = songId,
                        playlistId = playlistId,
                        position = position++
                    )
                )
            }
        }

        return playlistId
    }
}
