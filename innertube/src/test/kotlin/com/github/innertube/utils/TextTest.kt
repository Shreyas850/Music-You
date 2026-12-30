package com.github.innertube.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextTest {
    @Test
    fun `parses minutes and seconds`() {
        assertEquals(0L, parseDurationSeconds("0:00"))
        assertEquals(59L, parseDurationSeconds("0:59"))
        assertEquals(125L, parseDurationSeconds("2:05"))
        assertEquals(3599L, parseDurationSeconds("59:59"))
    }

    @Test
    fun `parses hours minutes and seconds`() {
        assertEquals(3600L, parseDurationSeconds("1:00:00"))
        assertEquals(3661L, parseDurationSeconds("1:01:01"))
        assertEquals(25_200L, parseDurationSeconds("7:00:00"))
    }

    @Test
    fun `returns null for unknown or malformed durations`() {
        assertNull(parseDurationSeconds(null))
        assertNull(parseDurationSeconds(""))
        assertNull(parseDurationSeconds("   "))
        assertNull(parseDurationSeconds("4:05".replace(":", ":").let { "1:2:3:4" }))
        assertNull(parseDurationSeconds("1")) // single component is ambiguous
        assertNull(parseDurationSeconds("ab:cd"))
        assertNull(parseDurationSeconds("2:xx"))
    }
}
