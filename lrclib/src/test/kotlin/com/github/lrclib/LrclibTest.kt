package com.github.lrclib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrclibTest {
    private fun record(
        trackName: String? = "One More Time",
        artistName: String? = "Daft Punk",
        duration: Double? = 320.0,
        instrumental: Boolean = false,
        plainLyrics: String? = "plain",
        syncedLyrics: String? = "synced"
    ) = Lrclib.Record(
        trackName = trackName,
        artistName = artistName,
        duration = duration,
        instrumental = instrumental,
        plainLyrics = plainLyrics,
        syncedLyrics = syncedLyrics
    )

    @Test
    fun `user agent identifies the client with a version and project url`() {
        // LRCLIB requires a descriptive User-Agent of the form `AppName/Version (URL)`.
        val regex = Regex("^Music You/\\d+\\.\\d+\\.\\d+ \\(https://\\S+\\)$")
        assertTrue(
            "unexpected User-Agent: ${Lrclib.USER_AGENT}",
            regex.matches(Lrclib.USER_AGENT)
        )
        assertTrue(Lrclib.USER_AGENT.contains(Lrclib.VERSION))
    }

    @Test
    fun `blank synced lyrics are dropped but plain lyrics survive`() {
        val lyrics = record(syncedLyrics = "   ").toLyrics()
        assertNull(lyrics.synced)
        assertEquals("plain", lyrics.plain)
    }

    @Test
    fun `instrumental records are kept with no text`() {
        val lyrics = record(instrumental = true, plainLyrics = null, syncedLyrics = null).toLyrics()
        assertTrue(lyrics.instrumental)
        assertNull(lyrics.plain)
        assertNull(lyrics.synced)
    }

    @Test
    fun `rank prefers the record whose title and artist match the request`() {
        val records = listOf(
            record(trackName = "Unrelated", artistName = "Someone Else"),
            record(trackName = "One More Time", artistName = "Daft Punk"),
            record(trackName = "One More Time (Live)", artistName = "Tribute Band")
        )

        val ranked = Lrclib.rank(records, artist = "Daft Punk", title = "One More Time", durationSeconds = 320)

        assertEquals("Daft Punk", ranked.first().artistName)
        assertEquals("One More Time", ranked.first().trackName)
    }

    @Test
    fun `rank uses the closest duration to break a title and artist tie`() {
        val records = listOf(
            record(duration = 200.0),
            record(duration = 320.0),
            record(duration = 500.0)
        )

        val ranked = Lrclib.rank(records, artist = "Daft Punk", title = "One More Time", durationSeconds = 318)

        assertEquals(320.0, ranked.first().duration!!, 0.0)
    }

    @Test
    fun `rank drops records without any lyrics`() {
        val empty = record(plainLyrics = null, syncedLyrics = null)
        val withLyrics = record()
        val ranked = Lrclib.rank(listOf(empty, withLyrics), "Daft Punk", "One More Time", 320)

        assertEquals(1, ranked.size)
        assertEquals("plain", ranked.first().plainLyrics)
    }

    @Test
    fun `rank still returns matches when the duration is unknown`() {
        val records = listOf(record(duration = null), record(duration = 320.0))
        val ranked = Lrclib.rank(records, "Daft Punk", "One More Time", durationSeconds = 0)
        assertEquals(2, ranked.size)
    }
}
