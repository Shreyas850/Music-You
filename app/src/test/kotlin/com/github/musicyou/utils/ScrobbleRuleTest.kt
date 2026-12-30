package com.github.musicyou.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrobbleRuleTest {
    @Test
    fun `short tracks need half of their duration`() {
        assertEquals(15_000L, scrobbleThresholdMs(30_000L))
        assertEquals(20_000L, scrobbleThresholdMs(40_000L))
    }

    @Test
    fun `long tracks are capped at 30 seconds`() {
        assertEquals(30_000L, scrobbleThresholdMs(120_000L))
        assertEquals(30_000L, scrobbleThresholdMs(600_000L))
    }

    @Test
    fun `unknown duration falls back to 30 seconds`() {
        assertEquals(30_000L, scrobbleThresholdMs(0L))
        assertEquals(30_000L, scrobbleThresholdMs(-1L))
    }

    @Test
    fun `a track must play longer than the threshold to be scrobbled`() {
        // A 60 s track has a 30 s threshold.
        assertFalse(shouldScrobble(playedMs = 30_000L, durationMs = 60_000L))
        assertTrue(shouldScrobble(playedMs = 30_001L, durationMs = 60_000L))
        // A 30 s track only needs 15 s.
        assertFalse(shouldScrobble(playedMs = 15_000L, durationMs = 30_000L))
        assertTrue(shouldScrobble(playedMs = 15_001L, durationMs = 30_000L))
        // Unknown duration falls back to the flat 30 s threshold.
        assertFalse(shouldScrobble(playedMs = 29_000L, durationMs = -1L))
        assertTrue(shouldScrobble(playedMs = 31_000L, durationMs = -1L))
    }
}
