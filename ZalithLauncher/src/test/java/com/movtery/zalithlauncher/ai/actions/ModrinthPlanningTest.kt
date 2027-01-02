package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.*
import org.junit.Test

class ModrinthPlanningTest {
    private val candidate = ModrinthPlanCandidate(
        "AbCd1234", "ZyXw9876", "1.0", listOf("1.20.1"), listOf("fabric"),
        "listed", true, "2025-01-01T00:00:00Z", "mod.jar", 100, "a".repeat(128), emptyList()
    )
    private fun select(vararg candidates: ModrinthPlanCandidate) =
        ModrinthPlanning.select("AbCd1234", "1.20.1", "fabric", candidates.toList())

    @Test fun selectsOnlyMatchingStableMetadata() {
        assertEquals(candidate, select(candidate))
        assertNull(select(candidate.copy(loaders = listOf("forge"))))
        assertNull(select(candidate.copy(gameVersions = listOf("1.21"))))
        assertNull(select(candidate.copy(status = "archived")))
        assertNull(select(candidate.copy(stable = false)))
        assertNull(select(candidate.copy(projectId = "Wxyz1234")))
    }
    @Test fun rejectsUnsafeOrIncompleteFiles() {
        assertNull(select(candidate.copy(fileName = "../mod.jar")))
        assertNull(select(candidate.copy(fileName = "x\\mod.jar")))
        assertNull(select(candidate.copy(sha512 = "")))
        assertNull(select(candidate.copy(size = 0)))
        assertNull(select(candidate.copy(size = 513L * 1024 * 1024)))
        assertNull(select(candidate.copy(versionId = "../../x")))
    }
    @Test fun selectsMostRecentlyPublishedMatch() {
        val newer = candidate.copy(versionId = "ABCDef12", published = "2026-01-01T00:00:00Z")
        assertEquals(newer, select(candidate, newer))
    }
    @Test fun searchInputIsBounded() {
        assertTrue(ModrinthPlanning.validQuery("Sodium"))
        assertFalse(ModrinthPlanning.validQuery(" "))
        assertFalse(ModrinthPlanning.validQuery("a".repeat(101)))
        assertFalse(ModrinthPlanning.validQuery("abc\nxyz"))
    }
}
