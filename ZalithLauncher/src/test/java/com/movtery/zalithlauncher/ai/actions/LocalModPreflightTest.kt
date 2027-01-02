package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CancellationException

class LocalModPreflightTest {
    @get:Rule val folder = TemporaryFolder()
    private val bytes = "synthetic".toByteArray()
    private val hash = MessageDigest.getInstance("SHA-512").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    private val item = ModrinthPlanCandidate("AbCd1234", "ZyXw9876", "1", listOf("1.20.1"), listOf("fabric"), "listed", true,
        "2025", "mod.jar", bytes.size.toLong(), hash, emptyList())

    @Test fun recognizesIdenticalDifferentNamesAndDetectsConflict() {
        val game = folder.newFolder(); val mods = File(game, "mods").apply { mkdir() }
        File(mods, "other.jar").writeBytes(bytes)
        File(mods, "mod.jar").writeBytes("different".toByteArray())
        val result = LocalModPreflight.inspect(game, listOf(item)).items.single()
        assertEquals(listOf("other.jar"), result.matches)
        assertEquals(listOf("mod.jar"), result.filenameConflicts)
    }
    @Test fun disabledCopyIsReportedNotTreatedAsEnabled() {
        val game = folder.newFolder(); val mods = File(game, "mods").apply { mkdir() }
        File(mods, "mod.jar.disabled").writeBytes(bytes)
        assertEquals(listOf("mod.jar.disabled"), LocalModPreflight.inspect(game, listOf(item)).items.single().matches)
    }
    @Test fun absentModsFolderDoesNotCreateIt() {
        val game = folder.newFolder()
        assertFalse(LocalModPreflight.inspect(game, listOf(item)).modsDirectoryExists)
        assertFalse(File(game, "mods").exists())
    }
    @Test fun rejectsSymlinkedModsDirectoryAndPropagatesCancellation() {
        val game = folder.newFolder(); val other = folder.newFolder()
        Files.createSymbolicLink(File(game, "mods").toPath(), other.toPath())
        try { LocalModPreflight.inspect(game, listOf(item)); fail() } catch (_: IllegalArgumentException) { }
        val game2 = folder.newFolder(); File(game2, "mods").mkdir(); File(game2, "mods/a.jar").writeBytes(bytes)
        try { LocalModPreflight.inspect(game2, listOf(item)) { throw CancellationException() }; fail() } catch (_: CancellationException) { }
    }
}
