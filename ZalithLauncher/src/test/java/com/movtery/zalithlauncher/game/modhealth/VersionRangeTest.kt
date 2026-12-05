/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionRangeTest {

    @Test
    fun emptyRangeAcceptsEveryVersion() {
        assertTrue(VersionRange.satisfies(null, "1.20.1"))
        assertTrue(VersionRange.satisfies("", "1.20.1"))
        assertTrue(VersionRange.satisfies("*", "1.20.1"))
    }

    @Test
    fun fabricRangeIsRangeOfConstraints() {
        assertTrue(VersionRange.satisfies(">=1.20 <1.21", "1.20.1"))
        assertTrue(VersionRange.satisfies(">=1.20 <1.21", "1.20"))
        assertFalse(VersionRange.satisfies(">=1.20 <1.21", "1.21"))
        assertFalse(VersionRange.satisfies(">=1.20 <1.21", "1.19.4"))
    }

    @Test
    fun alternativesAreSeparatedByDoublePipe() {
        assertTrue(VersionRange.satisfies("1.19.2 || 1.20.x", "1.20.4"))
        assertFalse(VersionRange.satisfies("1.19.2 || 1.20.x", "1.21"))
    }

    @Test
    fun wildcardMatchesVersionPrefix() {
        assertTrue(VersionRange.satisfies("1.20.x", "1.20.6"))
        assertFalse(VersionRange.satisfies("1.20.x", "1.21"))
        assertTrue(VersionRange.satisfies("1.*", "1.21.3"))
    }

    @Test
    fun tildeAllowsPatchUpdates() {
        assertTrue(VersionRange.satisfies("~1.20.1", "1.20.4"))
        assertFalse(VersionRange.satisfies("~1.20.1", "1.21"))
        assertFalse(VersionRange.satisfies("~1.20.1", "1.20.0"))
    }

    @Test
    fun caretAllowsMinorUpdates() {
        assertTrue(VersionRange.satisfies("^1.20", "1.21.4"))
        assertFalse(VersionRange.satisfies("^1.20", "2.0"))
        assertTrue(VersionRange.satisfies("^0.5", "0.5.9"))
        assertFalse(VersionRange.satisfies("^0.5", "0.6"))
    }

    @Test
    fun mavenRangesFromForgeAreSupported() {
        assertTrue(VersionRange.satisfies("[1.20,1.21)", "1.20.1"))
        assertFalse(VersionRange.satisfies("[1.20,1.21)", "1.21"))
        assertTrue(VersionRange.satisfies("[1.20.1]", "1.20.1"))
        assertFalse(VersionRange.satisfies("[1.20.1]", "1.20.2"))
        assertTrue(VersionRange.satisfies("[1.20,)", "1.22"))
        assertTrue(VersionRange.satisfies("(,1.21]", "1.20.9"))
        assertFalse(VersionRange.satisfies("(,1.21]", "1.21.1"))
        assertTrue(VersionRange.satisfies("(1.20,1.21)", "1.20.4"))
        assertFalse(VersionRange.satisfies("(1.20,1.21)", "1.20"))
    }

    @Test
    fun preReleaseIsOlderThanRelease() {
        assertTrue(VersionRange.compare("1.20.1", "1.20.1-rc1") > 0)
        assertTrue(VersionRange.compare("1.20.1-rc2", "1.20.1-rc1") > 0)
        assertTrue(VersionRange.compare("1.20", "1.20.0") == 0)
        assertTrue(VersionRange.compare("1.9", "1.10") < 0)
    }

    @Test
    fun uncomparableVersionsAreNeverAMatch() {
        assertFalse(VersionRange.satisfies(">=1.20", "24w14a"))
        assertFalse(VersionRange.isComparable("24w14a"))
        assertTrue(VersionRange.isComparable("1.20.1"))
    }
}
