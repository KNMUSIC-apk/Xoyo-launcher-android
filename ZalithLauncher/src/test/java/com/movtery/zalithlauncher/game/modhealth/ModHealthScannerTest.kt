/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModHealthScannerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val fabric = InstanceProfile(InstanceLoader.FABRIC, "1.20.1")

    private fun writeJar(dir: File, name: String, entries: Map<String, String>) {
        dir.mkdirs()
        ZipOutputStream(FileOutputStream(File(dir, name))).use { zip ->
            entries.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    private fun fabricMod(id: String, version: String, depends: String = "{}") = """
        {
          "schemaVersion": 1,
          "id": "$id",
          "name": "$id",
          "version": "$version",
          "depends": $depends
        }
    """.trimIndent()

    @Test
    fun scanFindsNothingWhenDependenciesAreInstalled() {
        val dir = temp.newFolder("mods")
        writeJar(
            dir,
            "sodium.jar",
            mapOf("fabric.mod.json" to fabricMod("sodium", "0.5.8"))
        )
        writeJar(
            dir,
            "sodium-extra.jar",
            mapOf(
                "fabric.mod.json" to fabricMod(
                    "sodium-extra",
                    "0.5.4",
                    """{"sodium": ">=0.5.0", "minecraft": ">=1.20 <1.21"}"""
                )
            )
        )

        val report = ModHealthScanner.scan(dir, fabric)

        assertEquals(2, report.scannedCount)
        assertEquals(0, report.issueCount)
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun scanReportsMissingDependencyFromRealFiles() {
        val dir = temp.newFolder("mods")
        writeJar(
            dir,
            "sodium-extra.jar",
            mapOf(
                "fabric.mod.json" to fabricMod(
                    "sodium-extra",
                    "0.5.4",
                    """{"sodium": ">=0.5.0"}"""
                )
            )
        )

        val report = ModHealthScanner.scan(dir, fabric)

        val finding = report.findings.first { it.type == ModHealthIssueType.MISSING_DEPENDENCY }
        assertEquals(ModHealthSeverity.CRITICAL, finding.severity)
        assertEquals("sodium-extra.jar", finding.fileName)
    }

    @Test
    fun scanReportsDependencyThatIsDisabled() {
        val dir = temp.newFolder("mods")
        writeJar(
            dir,
            "sodium.jar.disabled",
            mapOf("fabric.mod.json" to fabricMod("sodium", "0.5.8"))
        )
        writeJar(
            dir,
            "sodium-extra.jar",
            mapOf(
                "fabric.mod.json" to fabricMod("sodium-extra", "0.5.4", """{"sodium": "*"}""")
            )
        )

        val report = ModHealthScanner.scan(dir, fabric)

        assertTrue(report.findings.any { it.type == ModHealthIssueType.DISABLED_DEPENDENCY })
        assertEquals(1, report.enabledCount)
    }

    @Test
    fun scanReportsDamagedFileWithoutStopping() {
        val dir = temp.newFolder("mods")
        File(dir, "broken.jar").writeText("not a zip file")
        writeJar(
            dir,
            "sodium.jar",
            mapOf("fabric.mod.json" to fabricMod("sodium", "0.5.8"))
        )

        val report = ModHealthScanner.scan(dir, fabric)

        assertEquals(2, report.scannedCount)
        assertTrue(report.findings.any {
            it.type == ModHealthIssueType.UNREADABLE_MOD && it.fileName == "broken.jar"
        })
    }

    @Test
    fun scanReadsForgeMetadataAndFlagsWrongLoader() {
        val dir = temp.newFolder("mods")
        writeJar(
            dir,
            "examplemod.jar",
            mapOf(
                "META-INF/mods.toml" to """
                    modLoader="javafml"
                    loaderVersion="[47,)"
                    [[mods]]
                    modId="examplemod"
                    version="1.0.0"
                    displayName="Example Mod"

                    [[dependencies.examplemod]]
                    modId="minecraft"
                    mandatory=true
                    versionRange="[1.21,1.22)"
                """.trimIndent()
            )
        )

        val report = ModHealthScanner.scan(dir, fabric)

        assertTrue(report.findings.any { it.type == ModHealthIssueType.LOADER_MISMATCH })
        assertTrue(report.findings.any { it.type == ModHealthIssueType.MC_VERSION_MISMATCH })
    }

    @Test
    fun scanOfMissingFolderReturnsNoMods() {
        val report = ModHealthScanner.scan(File(temp.root, "missing"), fabric)
        assertEquals(ModHealthIssueType.NO_MODS, report.findings.single().type)
    }

    @Test
    fun scanIgnoresNonModFiles() {
        val dir = temp.newFolder("mods")
        File(dir, "readme.txt").writeText("hello")
        File(dir, "config.json").writeText("{}")

        val report = ModHealthScanner.scan(dir, fabric)

        assertEquals(0, report.scannedCount)
        assertEquals(ModHealthIssueType.NO_MODS, report.findings.single().type)
    }
}
