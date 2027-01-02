package com.movtery.zalithlauncher.ai.actions

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModDependencyPlannerTest {
    private fun mod(project: String, version: String, file: String, deps: List<ModrinthDependency> = emptyList()) =
        ModrinthPlanCandidate(project, version, version, listOf("1.20.1"), listOf("fabric"), "listed", true,
            "2025-01-01T00:00:00Z", file, 1, "a".repeat(128), deps)
    private val dep = mod("BBBBBBBB", "VVVVVVVV", "dep.jar")
    private fun required(project: String? = dep.projectId, version: String? = null) = ModrinthDependency("REQUIRED", project, version, null)
    private val root = mod("AAAAAAAA", "WWWWWWWW", "root.jar", listOf(required()))

    @Test fun resolvesRequiredAndDeduplicatesCycles() = runBlocking {
        val cycle = dep.copy(dependencies = listOf(required(root.projectId)))
        val plan = ModDependencyPlanner.resolve(root, { if (it == root.projectId) root else cycle }, { null })
        assertEquals(listOf(root, cycle), plan)
    }
    @Test fun rejectsMissingAndVersionMismatch() = runBlocking {
        try { ModDependencyPlanner.resolve(root, { null }, { null }); fail() } catch (_: ModDependencyPlanner.Unresolved) { }
        val pinned = root.copy(dependencies = listOf(required(dep.projectId, "XXXXXXXX")))
        try { ModDependencyPlanner.resolve(pinned, { null }, { dep }); fail() } catch (_: ModDependencyPlanner.Unresolved) { }
    }
    @Test fun rejectsFilenameCollisionAndDeclaredIncompatibility() = runBlocking {
        try { ModDependencyPlanner.resolve(root, { dep.copy(fileName = root.fileName) }, { null }); fail() } catch (_: ModDependencyPlanner.Unresolved) { }
        val conflicting = root.copy(dependencies = root.dependencies + ModrinthDependency("INCOMPATIBLE", dep.projectId, null, null))
        try { ModDependencyPlanner.resolve(conflicting, { dep }, { null }); fail() } catch (_: ModDependencyPlanner.Unresolved) { }
    }
}
