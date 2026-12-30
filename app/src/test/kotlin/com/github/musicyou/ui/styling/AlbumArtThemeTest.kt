package com.github.musicyou.ui.styling

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumArtThemeTest {
    @Test
    fun `blend with full weight returns the base colour`() {
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(base, blend(base, other, 1f))
    }

    @Test
    fun `blend with zero weight returns the other colour`() {
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(other.copy(alpha = 1f), blend(base, other, 0f))
    }

    @Test
    fun `blend mixes channels linearly`() {
        val blended = blend(Color(0xFF000000), Color(0xFFFFFFFF), 0.5f)
        assertEquals(0.5f, blended.red, 0.001f)
        assertEquals(0.5f, blended.green, 0.001f)
        assertEquals(0.5f, blended.blue, 0.001f)
        assertEquals(1f, blended.alpha, 0.001f)
    }

    @Test
    fun `blend clamps weights outside the unit range`() {
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(base, blend(base, other, 2f))
        assertEquals(other.copy(alpha = 1f), blend(base, other, -1f))
    }
}
