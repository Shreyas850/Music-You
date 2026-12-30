package com.github.musicyou.ui.styling

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumArtThemeTest {
    private fun assertChannelEquals(expected: Float, actual: Float) {
        // Compose Color packs channels as 8-bit values, so allow one step of quantisation.
        assertTrue(
            "expected $expected but was $actual",
            kotlin.math.abs(expected - actual) <= 1f / 255f + 1e-4f
        )
    }

    @Test
    fun `blend with full weight returns the base colour`() {
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        val blended = blend(base, other, 1f)
        assertChannelEquals(base.red, blended.red)
        assertChannelEquals(base.green, blended.green)
        assertChannelEquals(base.blue, blended.blue)
        assertChannelEquals(1f, blended.alpha)
    }

    @Test
    fun `blend with zero weight returns the other colour`() {
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        val blended = blend(base, other, 0f)
        assertEquals(other, blended)
    }

    @Test
    fun `blend mixes channels linearly`() {
        val blended = blend(Color(0xFF000000), Color(0xFFFFFFFF), 0.5f)
        assertChannelEquals(0.5f, blended.red)
        assertChannelEquals(0.5f, blended.green)
        assertChannelEquals(0.5f, blended.blue)
        assertChannelEquals(1f, blended.alpha)
    }

    @Test
    fun `blend clamps weights outside the unit range`() {
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(base, blend(base, other, 2f))
        assertEquals(other, blend(base, other, -1f))
    }
}
