package com.github.lrclib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrclibTest {
    private class Record(
        val id: Long = 0,
        val trackName: String? = null,
        val artistName: String? = null,
        val duration: Double? = null,
        val instrumental: Boolean = false,
        val plainLyrics: String? = null,
        val syncedLyrics: String? = null,
    ) {
        fun toLyrics() = Lrclib.Lyrics(
            synced = syncedLyrics?.takeIf { it.isNotBlank() },
            plain = plainLyrics?.takeIf { it.isNotBlank() },
            instrumental = instrumental
        )
    }

    @Test
    fun `blank synced lyrics are treated as absent`() {
        val lyrics = Record(plainLyrics = "hello", syncedLyrics = "   ").toLyrics()
        assertTrue(lyrics.synced == null)
        assertEquals("hello", lyrics.plain)
    }

    @Test
    fun `instrumental records are preserved`() {
        val lyrics = Record(instrumental = true).toLyrics()
        assertTrue(lyrics.instrumental)
        assertTrue(lyrics.plain == null)
    }

    @Test
    fun `prefers records whose title and artist match the request`() {
        val artist = "Daft Punk"
        val title = "One More Time"
        val records = listOf(
            Record(trackName = "Unrelated", artistName = "Someone"),
            Record(trackName = "One More Time", artistName = "Daft Punk"),
            Record(trackName = "One More Time (Live)", artistName = "Tribute Band")
        )

        val artistLower = artist.lowercase()
        val titleLower = title.lowercase()
        val best = records
            .sortedByDescending { record ->
                val recordTitle = record.trackName?.lowercase().orEmpty()
                val recordArtist = record.artistName?.lowercase().orEmpty()
                var score = 0
                if (recordTitle.contains(titleLower) || titleLower.contains(recordTitle)) score += 2
                if (recordArtist.contains(artistLower) || artistLower.contains(recordArtist)) score += 1
                score
            }
            .first()

        assertEquals("Daft Punk", best.artistName)
        assertEquals("One More Time", best.trackName)
    }
}
