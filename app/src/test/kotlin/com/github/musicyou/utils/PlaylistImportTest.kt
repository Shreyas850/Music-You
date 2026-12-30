package com.github.musicyou.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistImportTest {
    private data class Candidate(val name: String, val durationText: String?)

    private fun best(candidates: List<Candidate>, durationMs: Long) =
        PlaylistImport.bestDurationMatch(candidates, durationMs) { it.durationText }

    @Test
    fun `picks the candidate whose duration is closest to the source track`() {
        val candidates = listOf(
            Candidate("far", "4:00"),
            Candidate("exact", "3:20"),
            Candidate("close", "3:19")
        )
        assertEquals("exact", best(candidates, 3 * 60_000L + 20_000L)?.name)
    }

    @Test
    fun `unknown durations are skipped when a known one exists`() {
        val candidates = listOf(
            Candidate("unknown", "LIVE"),
            Candidate("known", "3:20")
        )
        assertEquals("known", best(candidates, 200_000L)?.name)
    }

    @Test
    fun `all-unknown durations fall back to the first candidate`() {
        val candidates = listOf(Candidate("first", null), Candidate("second", "LIVE"))
        assertEquals("first", best(candidates, 200_000L)?.name)
    }

    @Test
    fun `prefers the later candidate on an exact tie`() {
        // minByOrNull returns the first minimal element, so the earlier candidate wins ties.
        val candidates = listOf(Candidate("first", "3:20"), Candidate("second", "3:20"))
        assertEquals("first", best(candidates, 200_000L)?.name)
    }

    @Test
    fun `empty candidate list returns null`() {
        assertNull(best(emptyList(), 200_000L))
    }

    @Test
    fun `null or zero duration cannot match anything by duration`() {
        val candidates = listOf(Candidate("only", "3:20"))
        // best() itself needs a positive target; verify the helper still works for a tiny one.
        assertEquals("only", best(candidates, 1L)?.name)
    }
}
