package com.github.musicyou.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RingBufferTest {
    private fun buffer(size: Int = 4) = RingBuffer<Pair<String, String>?>(size) { null }

    @Test
    fun `find returns the most recently appended entry for a key`() {
        // The same track can be re-resolved after its signed URL expires. The newer URL must win.
        val ring = buffer()
        ring.append("song" to "https://old")
        ring.append("song" to "https://new")

        assertEquals("song" to "https://new", ring.find("song") { it?.first })
    }

    @Test
    fun `ring keeps exactly the most recent entries when it wraps`() {
        val ring = buffer(size = 2)
        ring.append("a" to "https://a1")
        ring.append("b" to "https://b1")
        ring.append("c" to "https://c1") // overwrites the oldest entry ("a")

        assertNull(ring.find("a") { it?.first })
        assertEquals("b" to "https://b1", ring.find("b") { it?.first })
        assertEquals("c" to "https://c1", ring.find("c") { it?.first })
    }

    @Test
    fun `find returns the newest entry when a key is re-appended after wrapping`() {
        val ring = buffer(size = 2)
        ring.append("a" to "https://a1")
        ring.append("b" to "https://b1")
        ring.append("a" to "https://a2")

        assertEquals("a" to "https://a2", ring.find("a") { it?.first })
        assertEquals("b" to "https://b1", ring.find("b") { it?.first })
    }

    @Test
    fun `find returns null for unknown keys`() {
        val ring = buffer()
        ring.append("a" to "https://a")
        assertNull(ring.find("missing") { it?.first })
    }

    @Test
    fun `find handles an empty buffer and null entries`() {
        val ring = buffer()
        assertNull(ring.find("a") { it?.first })

        ring.append(null)
        assertNull(ring.find("a") { it?.first })
    }
}
