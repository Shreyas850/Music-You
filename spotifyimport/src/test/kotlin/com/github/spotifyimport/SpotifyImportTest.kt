package com.github.spotifyimport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyImportTest {
    @Test
    fun `extracts playlist id from public links`() {
        assertEquals(
            "37i9dQZF1DXcBWIGoYBM5M",
            SpotifyImport.extractPlaylistId("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc")
        )
        assertEquals(
            "37i9dQZF1DXcBWIGoYBM5M",
            SpotifyImport.extractPlaylistId("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M")
        )
        assertNull(SpotifyImport.extractPlaylistId("https://example.com/nothing"))
    }

    @Test
    fun `parses artist and title lines`() {
        val tracks = SpotifyImport.parseTrackList(
            """
            # a comment
            Daft Punk - One More Time
            Radiohead - Paranoid Android

            Daft Punk – Something About Us
            """.trimIndent()
        )

        assertEquals(3, tracks.size)
        assertEquals("One More Time", tracks[0].title)
        assertEquals("Daft Punk", tracks[0].artist)
        assertEquals("Paranoid Android", tracks[1].title)
        assertEquals("Radiohead", tracks[1].artist)
        assertEquals("Something About Us", tracks[2].title)
        assertEquals("Daft Punk", tracks[2].artist)
    }

    @Test
    fun `blank lines and comments are ignored`() {
        assertTrue(SpotifyImport.parseTrackList("\n\n# only comments\n").isEmpty())
    }

    @Test
    fun `parses the embed page track list`() = runBlocking {
        val html = """
            <html><body><script id="__NEXT_DATA__" type="application/json">
            {"props":{"pageProps":{"entity":{"name":"My Playlist","trackList":[
              {"title":"Song A","subtitle":"Artist A","duration":123000},
              {"title":"Song B","subtitle":"Artist B"}
            ]}}}}
            </script></body></html>
        """.trimIndent()

        val playlist = SpotifyImport.parsePlaylistPage(html, fallbackName = "fallback")
        assertEquals("My Playlist", playlist?.name)
        assertEquals(2, playlist?.tracks?.size)
        assertEquals("Song A", playlist?.tracks?.get(0)?.title)
        assertEquals("Artist A", playlist?.tracks?.get(0)?.artist)
        assertEquals(123000L, playlist?.tracks?.get(0)?.durationMs)
        assertEquals(null, playlist?.tracks?.get(1)?.durationMs)
    }

    @Test
    fun `returns null when the page has no embedded json`() = runBlocking {
        assertNull(SpotifyImport.parsePlaylistPage("<html>nothing here</html>", "x"))
    }
}
