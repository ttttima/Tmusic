package com.ttttima.tmusic.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 6.4: equal, newer patch/minor/major, older, a v prefix, 1.10.0 vs 1.9.0. */
class VersionsTest {
    @Test fun equal() {
        assertEquals(0, compareVersions("1.2.3", "1.2.3"))
        assertFalse(isNewer("1.2.3", "1.2.3"))
    }

    @Test fun newerPatch() = assertTrue(isNewer("1.2.4", "1.2.3"))
    @Test fun newerMinor() = assertTrue(isNewer("1.3.0", "1.2.9"))
    @Test fun newerMajor() = assertTrue(isNewer("2.0.0", "1.99.99"))

    @Test fun older() {
        assertFalse(isNewer("1.2.2", "1.2.3"))
        assertFalse(isNewer("0.9.0", "1.0.0"))
    }

    @Test fun vPrefix() {
        assertTrue(isNewer("v1.0.1", "1.0.0"))
        assertEquals(0, compareVersions("v1.0.0", "1.0.0"))
    }

    @Test fun numericNotLexicographic() {
        assertTrue(isNewer("1.10.0", "1.9.0"))
        assertFalse(isNewer("1.9.0", "1.10.0"))
    }

    @Test fun shortForm() = assertEquals(0, compareVersions("1.4", "1.4.0"))

    @Test fun garbageIsNeverNewer() {
        assertFalse(isNewer("latest", "1.0.0"))
        assertFalse(isNewer("", "1.0.0"))
    }

    @Test fun versionCode() {
        assertEquals(10_402, versionCodeOf("v1.4.2"))
        assertEquals(11_000, versionCodeOf("1.10.0"))
        assertEquals(1, versionCodeOf("0.0.1"))
    }
}
