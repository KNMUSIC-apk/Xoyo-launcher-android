/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModHealthAnalyzerTest {

    private val fabric = InstanceProfile(InstanceLoader.FABRIC, "1.20.1")

    private fun mod(
        name: String,
        ids: List<String> = listOf(name),
        version: String = "1.0.0",
        enabled: Boolean = true,
        platform: ModPlatform = ModPlatform.FABRIC,
        mcRange: String? = null,
        deps: List<ModDependency> = emptyList(),
        issue: ModReadIssue? = null
    ) = ScannedMod(
        fileName = "$name.jar",
        enabled = enabled,
        modIds = ids,
        name = name,
        version = version,
        platform = platform,
        minecraftRange = mcRange,
        dependencies = deps,
        readIssue = issue
    )

    @Test
    fun reportsMissingRequiredDependency() {
        val report = ModHealthAnalyzer.analyze(
            listOf(mod("sodium-extra", deps = listOf(ModDependency("sodium")))),
            fabric
        )
        val finding = report.findings.single()
        assertEquals(ModHealthIssueType.MISSING_DEPENDENCY, finding.type)
        assertEquals(ModHealthSeverity.CRITICAL, finding.severity)
        assertTrue(finding.detail!!.contains("sodium"))
        assertEquals(1, report.issueCount)
    }

    @Test
    fun missingDependencyIsFineWhenLoaderProvidesIt() {
        val report = ModHealthAnalyzer.analyze(
            listOf(
                mod(
                    "example",
                    deps = listOf(
                        ModDependency("minecraft", ">=1.20"),
                        ModDependency("fabricloader"),
                        ModDependency("java", ">=17")
                    )
                )
            ),
            fabric
        )
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun disabledDependencyIsReportedDifferently() {
        val report = ModHealthAnalyzer.analyze(
            listOf(
                mod("sodium-extra", deps = listOf(ModDependency("sodium"))),
                mod("sodium", enabled = false)
            ),
            fabric
        )
        val finding = report.findings.single()
        assertEquals(ModHealthIssueType.DISABLED_DEPENDENCY, finding.type)
        assertEquals(ModHealthSeverity.WARNING, finding.severity)
    }

    @Test
    fun duplicateModIdAcrossFilesIsReported() {
        val first = ScannedMod(fileName = "sodium.jar", enabled = true, modIds = listOf("sodium"))
        val second = ScannedMod(
            fileName = "sodium-copy.jar",
            enabled = true,
            modIds = listOf("sodium")
        )
        val report = ModHealthAnalyzer.analyze(listOf(first, second), fabric)
        val duplicate = report.findings.first { it.type == ModHealthIssueType.DUPLICATE_ID }
        assertTrue(duplicate.detail!!.contains("sodium.jar"))
        assertTrue(duplicate.detail.contains("sodium-copy.jar"))
    }

    @Test
    fun dependencyVersionMismatchIsReported() {
        val report = ModHealthAnalyzer.analyze(
            listOf(
                mod("sodium", version = "0.4.11"),
                mod(
                    "sodium-extra",
                    deps = listOf(ModDependency("sodium", ">=0.5.0"))
                )
            ),
            fabric
        )
        assertTrue(report.findings.any { it.type == ModHealthIssueType.DEPENDENCY_VERSION })
    }

    @Test
    fun dependencyVersionMismatchIsNotReportedWhenRangeMatches() {
        val report = ModHealthAnalyzer.analyze(
            listOf(
                mod("sodium", version = "0.5.8"),
                mod("sodium-extra", deps = listOf(ModDependency("sodium", ">=0.5.0 <0.6")))
            ),
            fabric
        )
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun modForAnotherLoaderIsReported() {
        val report = ModHealthAnalyzer.analyze(
            listOf(mod("jei", platform = ModPlatform.FORGE)),
            fabric
        )
        assertTrue(report.findings.any { it.type == ModHealthIssueType.LOADER_MISMATCH })
    }

    @Test
    fun quiltAcceptsFabricMods() {
        val report = ModHealthAnalyzer.analyze(
            listOf(mod("sodium", platform = ModPlatform.FABRIC)),
            InstanceProfile(InstanceLoader.QUILT, "1.20.1")
        )
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun modForAnotherMinecraftVersionIsReported() {
        val report = ModHealthAnalyzer.analyze(
            listOf(mod("future", mcRange = ">=1.21 <1.22")),
            fabric
        )
        assertTrue(report.findings.any { it.type == ModHealthIssueType.MC_VERSION_MISMATCH })
    }

    @Test
    fun damagedFileAndMissingMetadataAreReported() {
        val report = ModHealthAnalyzer.analyze(
            listOf(
                mod("broken", issue = ModReadIssue.UNREADABLE),
                mod("library", issue = ModReadIssue.NO_METADATA)
            ),
            fabric
        )
        assertTrue(report.findings.any { it.type == ModHealthIssueType.UNREADABLE_MOD })
        assertTrue(report.findings.any { it.type == ModHealthIssueType.NO_METADATA })
        assertEquals(1, report.issueCount)
    }

    @Test
    fun emptyInstanceHasNoModsFinding() {
        val report = ModHealthAnalyzer.analyze(emptyList(), fabric)
        assertEquals(ModHealthIssueType.NO_MODS, report.findings.single().type)
        assertEquals(0, report.scannedCount)
    }

    @Test
    fun fabricMetadataIsParsedWithDependencies() {
        val parsed = ModMetadataParsers.parseFabric(
            """
            {
              "schemaVersion": 1,
              "id": "sodium-extra",
              "name": "Sodium Extra",
              "version": "0.5.4",
              "provides": ["sodium_extra_api"],
              "depends": {
                "fabricloader": ">=0.14.21",
                "minecraft": [">=1.20", "<1.21"],
                "sodium": ">=0.5.0",
                "optional_dep": {"version": "*", "optional": true}
              }
            }
            """.trimIndent()
        )!!
        assertEquals("sodium-extra", parsed.id)
        assertEquals("Sodium Extra", parsed.name)
        assertEquals(">=1.20 || <1.21", parsed.minecraftRange)
        assertEquals(listOf("sodium_extra_api"), parsed.provides)
        assertTrue(parsed.dependencies.any { it.modId == "sodium" && it.range == ">=0.5.0" })
    }

    @Test
    fun malformedFabricMetadataReturnsNull() {
        assertNull(ModMetadataParsers.parseFabric("{}"))
        assertNull(ModMetadataParsers.parseFabric("not json"))
    }

    @Test
    fun quiltMetadataIsParsed() {
        val parsed = ModMetadataParsers.parseQuilt(
            """
            {
              "schema_version": 1,
              "quilt_loader": {
                "id": "example_quilt",
                "version": "2.1.0",
                "metadata": {"name": "Example Quilt Mod"},
                "depends": [
                  {"id": "quilt_loader", "versions": ">=0.20.0"},
                  {"id": "minecraft", "versions": "1.20.x"},
                  {"id": "optional_api", "versions": "*", "optional": true}
                ]
              }
            }
            """.trimIndent()
        )!!
        assertEquals("example_quilt", parsed.id)
        assertEquals("Example Quilt Mod", parsed.name)
        assertEquals(ModPlatform.QUILT, parsed.platform)
        assertEquals("1.20.x", parsed.minecraftRange)
        assertEquals(3, parsed.dependencies.size)
        assertTrue(parsed.dependencies.first { it.modId == "optional_api" }.mandatory.not())
    }

    @Test
    fun forgeMetadataIsParsedWithDependencies() {
        val parsed = ModMetadataParsers.parseForge(
            """
            modLoader="javafml"
            loaderVersion="[47,)"
            [[mods]]
            modId="examplemod"
            version="1.0.0"
            displayName="Example Mod"

            [[dependencies.examplemod]]
            modId="forge"
            mandatory=true
            versionRange="[47,)"
            ordering="NONE"
            side="BOTH"

            [[dependencies.examplemod]]
            modId="minecraft"
            mandatory=true
            versionRange="[1.20,1.21)"
            ordering="NONE"
            side="BOTH"
            """.trimIndent(),
            ModPlatform.FORGE
        )
        val mod = parsed.single()
        assertEquals("examplemod", mod.id)
        assertEquals("Example Mod", mod.name)
        assertEquals("[1.20,1.21)", mod.minecraftRange)
        assertEquals(2, mod.dependencies.size)
        assertEquals("forge", mod.dependencies.first().modId)
    }

    @Test
    fun legacyForgeMetadataIsParsed() {
        val parsed = ModMetadataParsers.parseMcmodInfo(
            """
            [{
              "modid": "oldmod",
              "name": "Old Mod",
              "version": "1.2",
              "mcversion": "1.12.2",
              "requiredMods": ["forge", "other:1.0"]
            }]
            """.trimIndent()
        )!!
        assertEquals("oldmod", parsed.id)
        assertEquals(ModPlatform.LEGACY_FORGE, parsed.platform)
        assertEquals("1.12.2", parsed.minecraftRange)
        assertEquals(listOf("forge", "other"), parsed.dependencies.map { it.modId })
    }
}
