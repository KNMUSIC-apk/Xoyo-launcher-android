package com.movtery.zalithlauncher.game.account

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionAccountChoiceTest {
    @Test fun globalIsUsedWhenUnset() {
        assertEquals(VersionAccountChoice.Chosen("global"), resolveVersionAccountId(null, "global", setOf("global", "other")))
        assertEquals(VersionAccountChoice.Chosen("global"), resolveVersionAccountId("", "global", setOf("global")))
    }
    @Test fun overrideWinsWithoutChangingGlobal() {
        assertEquals(VersionAccountChoice.Chosen("other"), resolveVersionAccountId("other", "global", setOf("global", "other")))
    }
    @Test fun deletedOverrideNeverFallsBack() {
        assertEquals(VersionAccountChoice.MissingOverride, resolveVersionAccountId("deleted", "global", setOf("global")))
    }
    @Test fun absentGlobalIsReported() {
        assertEquals(VersionAccountChoice.NoAccount, resolveVersionAccountId(null, null, emptySet()))
    }
}
