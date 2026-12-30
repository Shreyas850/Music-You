package com.github.scrobbler

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrobblerTest {
    @Test
    fun `ScrobbleTrack carries the provided timestamp`() {
        val track = ScrobbleTrack(artist = "a", title = "t", timestampSeconds = 1_700_000_000L)
        assertEquals(1_700_000_000L, track.timestampSeconds)
    }

    @Test
    fun `ScrobbleTrack defaults optional fields`() {
        val track = ScrobbleTrack(artist = "a", title = "t")
        assertEquals(null, track.album)
        assertEquals(null, track.durationSeconds)
    }
}
