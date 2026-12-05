/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.version.mod.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModHealthAnalyzerTest {

    private fun tempDir(): File = Files.createTempDirectory("xoyo-mod-health").toFile()

    private fun jar(dir: File, name: String, entries: Map<String, String>): File {
        val file = File(dir, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return file
    }

    private fun fabricJar(
        dir: File,
        name: String,
        id: String,
        depends: String = "",
        environment: String = "*"
    ): File = jar(
        dir, name,
        mapOf(
            "fabric.mod.json" to """
                {
                  "schemaVersion": 1,
                  "id": "$id",
                  "name": "$id",
                  "version": "1.0.0",
                  "environment": "$environment"
                  ${if (depends.isBlank()) "" else ""","depends": { $depends }"""}
                }
            """.trimIndent()
        )
    )

    private fun report(
        files: List<File>,
        loader: ModHealthLoader? = null
    ): ModHealthReport {
        val mods = files.map { ModJarInspector.inspect(it, enabled = !it.name.endsWith(".disabled")) }
        return ModHealthAnalyzer.analyze(mods, loader)
    }

    private fun List<ModHealthIssue>.codes() = map { it.code }

    @Test
    fun `duplicate mod id across two enabled jars is an error`() {
        val dir = tempDir()
        val a = fabricJar(dir, "a.jar", "sodium")
        val b = fabricJar(dir, "b.jar", "sodium")

        val result = report(listOf(a, b))

        val issue = result.issues.first { it.code == ModHealthCode.DUPLICATE_MOD_ID }
        assertEquals(ModHealthSeverity.ERROR, issue.severity)
        assertEquals("sodium", issue.subject)
        assertEquals(listOf("a.jar", "b.jar"), issue.detail)
    }

    @Test
    fun `missing dependency of an enabled mod is an error`() {
        val dir = tempDir()
        val mod = fabricJar(dir, "sodium-extra.jar", "sodiumextra", depends = "\"sodium\": \">=0.5\"")

        val result = report(listOf(mod), ModHealthLoader.FABRIC)

        val issue = result.issues.first { it.code == ModHealthCode.MISSING_DEPENDENCY }
        assertEquals("sodium", issue.subject)
        assertEquals(ModHealthSeverity.ERROR, issue.severity)
    }

    @Test
    fun `dependency that exists but is disabled is a warning`() {
        val dir = tempDir()
        val sodium = fabricJar(dir, "sodium.jar.disabled", "sodium")
        val extra = fabricJar(dir, "sodium-extra.jar", "sodiumextra", depends = "\"sodium\": \"*\"")

        val result = report(listOf(sodium, extra), ModHealthLoader.FABRIC)

        assertTrue(result.issues.any { it.code == ModHealthCode.DISABLED_DEPENDENCY && it.subject == "sodium" })
        assertFalse(result.issues.any { it.code == ModHealthCode.MISSING_DEPENDENCY })
    }

    @Test
    fun `satisfied and built-in dependencies produce no findings`() {
        val dir = tempDir()
        val api = fabricJar(dir, "fabric-api.jar", "fabric-api")
        val mod = fabricJar(
            dir, "sodium.jar", "sodium",
            depends = "\"minecraft\": \">=1.20\", \"fabricloader\": \">=0.15\", \"fabric-api\": \"*\""
        )

        val result = report(listOf(api, mod), ModHealthLoader.FABRIC)

        assertEquals(ModHealthCode.NO_ISSUES, result.issues.single().code)
        assertFalse(result.hasProblems)
        assertEquals(2, result.scanned)
        assertEquals(2, result.enabled)
    }

    @Test
    fun `optional fabric dependency is not reported`() {
        val dir = tempDir()
        val text = """
            {"schemaVersion":1,"id":"mod","name":"mod","version":"1",
             "recommends":{"embeddium":"*","iris":"*"}}
        """.trimIndent()
        val mod = jar(dir, "mod.jar", mapOf("fabric.mod.json" to text))

        val result = report(listOf(mod), ModHealthLoader.FABRIC)

        assertTrue(result.issues.none { it.code == ModHealthCode.MISSING_DEPENDENCY })
    }

    @Test
    fun `forge mod inside a fabric instance is a loader mismatch`() {
        val dir = tempDir()
        val forge = jar(
            dir, "create.jar",
            mapOf(
                "META-INF/mods.toml" to """
                    modLoader="javafml"
                    loaderVersion="[47,)"
                    [[mods]]
                    modId="create"
                    version="0.5"
                    displayName="Create"
                    [[dependencies.create]]
                    modId="forge"
                    mandatory=true
                    [[dependencies.create]]
                    modId="flywheel"
                    mandatory=true
                """.trimIndent()
            )
        )

        val result = report(listOf(forge), ModHealthLoader.FABRIC)

        assertTrue(result.issues.any { it.code == ModHealthCode.LOADER_MISMATCH })
        // Phụ thuộc flywheel thiếu vẫn được báo, để người dùng thấy cả hai vấn đề.
        assertTrue(result.issues.any { it.code == ModHealthCode.MISSING_DEPENDENCY && it.subject == "flywheel" })
    }

    @Test
    fun `quilt instance accepts fabric and quilt mods`() {
        val dir = tempDir()
        val fabric = fabricJar(dir, "a.jar", "fabricmod")
        val quilt = jar(
            dir, "b.jar",
            mapOf(
                "quilt.mod.json" to """
                    {"schema_version":1,"quilt_loader":{"id":"quiltmod","version":"1",
                      "depends":[{"id":"quilt_loader","versions":">=0.20"},{"id":"other","optional":true}]}}
                """.trimIndent()
            )
        )

        val result = report(listOf(fabric, quilt), ModHealthLoader.QUILT)

        assertFalse(result.issues.any { it.code == ModHealthCode.LOADER_MISMATCH })
        assertFalse(result.issues.any { it.code == ModHealthCode.MISSING_DEPENDENCY })
    }

    @Test
    fun `broken jar is reported instead of crashing the scan`() {
        val dir = tempDir()
        val broken = File(dir, "half-downloaded.jar").apply {
            writeText("PK\u0003\u0004 truncated")
        }

        val result = report(listOf(broken))

        assertTrue(result.issues.any { it.code == ModHealthCode.UNREADABLE_JAR })
    }

    @Test
    fun `scanner reads jar and disabled jar from directory and ignores other files`() {
        val dir = tempDir()
        fabricJar(dir, "on.jar", "enabledmod")
        fabricJar(dir, "off.jar.disabled", "disabledmod")
        File(dir, "notes.txt").writeText("ignore me")

        val result = ModHealthScanner.scan(dir, ModHealthLoader.FABRIC)

        assertEquals(2, result.scanned)
        assertEquals(1, result.enabled)
        assertEquals(ModHealthCode.NO_ISSUES, result.issues.single().code)
    }

    @Test
    fun `server only dependency is not required on client`() {
        val dir = tempDir()
        val forge = jar(
            dir, "server.jar",
            mapOf(
                "META-INF/mods.toml" to """
                    modLoader="javafml"
                    loaderVersion="[47,)"
                    [[mods]]
                    modId="servermod"
                    version="1"
                    displayName="Server Mod"
                    [[dependencies.servermod]]
                    modId="lithium"
                    mandatory=true
                    side="SERVER"
                """.trimIndent()
            )
        )

        val result = report(listOf(forge), ModHealthLoader.FORGE)

        assertFalse(result.issues.any { it.code == ModHealthCode.MISSING_DEPENDENCY })
    }
}
