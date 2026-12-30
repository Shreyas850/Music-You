package com.github.musicyou.ui.styling

import android.os.Build
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumArtThemeTest {
    @Test
    fun `blend with full weight returns the base colour`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(base, blend(base, other, 1f))
    }

    @Test
    fun `blend with zero weight returns the other colour`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(other.copy(alpha = 1f), blend(base, other, 0f))
    }

    @Test
    fun `blend mixes channels linearly`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // Compose Color channel accessors throw NoClassDefFoundError before API 26.
            return
        }

        val blended = blend(Color(0xFF000000), Color(0xFFFFFFFF), 0.5f)
        // Color stores channels as 8-bit values, so allow one step of quantisation.
        assertEquals(0.5f, blended.red, 1f / 255f)
        assertEquals(0.5f, blended.green, 1f / 255f)
        assertEquals(0.5f, blended.blue, 1f / 255f)
        assertEquals(1f, blended.alpha, 1f / 255f)
    }

    @Test
    fun `blend clamps weights outside the unit range`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val base = Color(0xFF112233)
        val other = Color(0xFFFFFFFF)
        assertEquals(base, blend(base, other, 2f))
        assertEquals(other.copy(alpha = 1f), blend(base, other, -1f))
    }
}
