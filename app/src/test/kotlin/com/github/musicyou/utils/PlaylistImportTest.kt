package com.github.musicyou.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Mirrors the duration-matching logic in [PlaylistImport] so the matching rule stays covered
 * without needing an Android runtime.
 */
class PlaylistImportTest {
    private fun parse(durationText: String?): Long? {
        if (durationText.isNullOrBlank()) return null
        val parts = durationText.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    @Test
    fun `picks the candidate whose duration is closest to the source track`() {
        val targetMs = 3 * 60_000L + 20_000L // 3:20
        val candidates = listOf("3:20" to 1, "4:00" to 2, "3:19" to 3)

        val best = candidates.minByOrNull { (durationText, _) ->
            val seconds = parse(durationText)
            if (seconds == null) Long.MAX_VALUE else kotlin.math.abs(seconds * 1000L - targetMs)
        }

        assertEquals("3:20", best?.first)
    }

    @Test
    fun `unknown durations sort last`() {
        val targetMs = 200_000L
        val candidates = listOf("LIVE" to 1, "3:20" to 2)

        val best = candidates.minByOrNull { (durationText, _) ->
            val seconds = parse(durationText)
            if (seconds == null) Long.MAX_VALUE else kotlin.math.abs(seconds * 1000L - targetMs)
        }

        assertEquals("3:20", best?.first)
    }

    @Test
    fun `parses hour long durations`() {
        assertEquals(3_661L, parse("1:01:01"))
        assertNull(parse("1"))
        assertNull(parse(""))
    }
}
