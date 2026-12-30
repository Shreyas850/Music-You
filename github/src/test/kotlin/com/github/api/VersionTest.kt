package com.github.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun `compares patch versions numerically`() {
        assertTrue(compareVersions("1.2.4", "1.2.3") > 0)
        assertTrue(compareVersions("1.2.3", "1.2.4") < 0)
        assertEquals(0, compareVersions("1.2.4", "1.2.4"))
    }

    @Test
    fun `ten is newer than nine even as text`() {
        assertTrue(isNewerVersion("1.10.0", "1.9.0"))
        assertFalse(isNewerVersion("1.9.0", "1.10.0"))
        assertTrue(isNewerVersion("1.10.0", "1.2.0"))
    }

    @Test
    fun `missing components count as zero`() {
        assertEquals(0, compareVersions("1.3", "1.3.0"))
        assertTrue(isNewerVersion("1.3.1", "1.3"))
        assertTrue(isNewerVersion("2", "1.9.9"))
    }

    @Test
    fun `ignores a leading v and prerelease suffixes`() {
        assertEquals(0, compareVersions("v1.2.4", "1.2.4"))
        assertEquals(0, compareVersions("1.2.4-rc1", "1.2.4"))
        assertEquals(0, compareVersions("1.2.4+build7", "1.2.4"))
    }

    @Test
    fun `malformed input is treated as older instead of crashing`() {
        assertFalse(isNewerVersion(null, "1.2.4"))
        assertFalse(isNewerVersion("", "1.2.4"))
        assertFalse(isNewerVersion("nightly", "1.2.4"))
        assertTrue(isNewerVersion("1.2.4", null))
    }
}
