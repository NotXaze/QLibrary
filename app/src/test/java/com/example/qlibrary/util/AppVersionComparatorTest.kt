package com.example.qlibrary.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionComparatorTest {

    @Test
    fun `strips v prefix and compares major minor patch`() {
        assertTrue(AppVersionComparator.isNewer(remote = "v1.1.0", current = "1.0"))
        assertTrue(AppVersionComparator.isNewer(remote = "v1.0.1", current = "1.0"))
        assertTrue(AppVersionComparator.isNewer(remote = "v1.10.0", current = "1.2.0"))
        assertTrue(AppVersionComparator.isNewer(remote = "2.0.0", current = "1.9.9"))
    }

    @Test
    fun `treats equivalent trailing zeros as equal`() {
        assertFalse(AppVersionComparator.isNewer(remote = "v1.0.0", current = "1.0"))
        assertFalse(AppVersionComparator.isNewer(remote = "1.0", current = "v1.0.0"))
        assertEquals(0, AppVersionComparator.compare("v1.2.0", "1.2"))
    }

    @Test
    fun `older remote version is not newer`() {
        assertFalse(AppVersionComparator.isNewer(remote = "v1.0.0", current = "1.1.0"))
        assertFalse(AppVersionComparator.isNewer(remote = "v0.9.9", current = "1.0"))
    }

    @Test
    fun `stable release is newer than prerelease of same core`() {
        assertTrue(AppVersionComparator.isNewer(remote = "v1.2.0", current = "1.2.0-beta.1"))
        assertFalse(AppVersionComparator.isNewer(remote = "v1.2.0-beta.1", current = "1.2.0"))
        assertTrue(AppVersionComparator.isNewer(remote = "v1.2.0-beta.2", current = "1.2.0-beta.1"))
    }

    @Test
    fun `invalid versions return false safely`() {
        assertFalse(AppVersionComparator.isNewer(remote = "invalid", current = "1.0"))
        assertFalse(AppVersionComparator.isNewer(remote = "v1.2.0", current = ""))
    }
}
