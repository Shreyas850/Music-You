package com.github.musicyou.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsFormatTest {
    private val sample = DiagnosticError(
        timestamp = 1_700_000_000_000L,
        errorCode = 2001,
        errorCodeName = "IO_NETWORK_CONNECTION_FAILED",
        type = "androidx.media3.exoplayer.ExoPlaybackException",
        message = "Source error: timeout",
        mediaId = "dQw4w9WgXcQ",
        stackTrace = "java.lang.IllegalStateException: boom\n\tat a.b(C.kt:1)\n\tat d.e(F.kt:2)"
    )

    @Test
    fun `round trips through the stored format`() {
        assertEquals(sample, decodeDiagnostic(encodeDiagnostic(sample)))
    }

    @Test
    fun `round trips messages containing newlines and colons`() {
        val tricky = sample.copy(
            message = "failed: 12\nat foo (bar)",
            stackTrace = "line1\nline2: with colon\n\tat a.b(C.kt:1)"
        )
        assertEquals(tricky, decodeDiagnostic(encodeDiagnostic(tricky)))
    }

    @Test
    fun `unit separators inside text are replaced instead of corrupting fields`() {
        val tricky = sample.copy(
            message = "bad \u001F char",
            stackTrace = "trace \u001F line"
        )
        val decoded = decodeDiagnostic(encodeDiagnostic(tricky))
        assertEquals("bad   char", decoded?.message)
        assertEquals("trace   line", decoded?.stackTrace)
        assertEquals(tricky.mediaId, decoded?.mediaId)
    }

    @Test
    fun `missing media id stays null`() {
        val decoded = decodeDiagnostic(encodeDiagnostic(sample.copy(mediaId = null)))
        assertNull(decoded?.mediaId)
    }

    @Test
    fun `rejects malformed or empty values`() {
        assertNull(decodeDiagnostic(null))
        assertNull(decodeDiagnostic(""))
        assertNull(decodeDiagnostic("not a record"))
        assertNull(decodeDiagnostic("1\u001F2\u001F3"))
    }

    @Test
    fun `renders a readable report block`() {
        val text = sample.asText()
        assertTrue(text.contains("IO_NETWORK_CONNECTION_FAILED (2001)"))
        assertTrue(text.contains("Source error: timeout"))
        assertTrue(text.contains("Media: dQw4w9WgXcQ"))
        assertTrue(text.contains("Stack trace:"))
    }

    @Test
    fun `unknown timestamps render as unknown`() {
        assertEquals("unknown", formatTimestamp(0L))
        assertEquals("unknown", formatTimestamp(-5L))
    }
}
