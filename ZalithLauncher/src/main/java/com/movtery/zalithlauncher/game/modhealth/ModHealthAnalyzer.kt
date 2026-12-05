/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

/**
 * Soi một danh sách mod đã quét và tìm vấn đề có thể khiến game không khởi động được.
 *
 * Chỉ dựa trên metadata khai báo trong file mod. Không chạy thử mod, không gọi mạng.
 * Mỗi kết quả là một khả năng, không phải kết luận chắc chắn.
 */
object ModHealthAnalyzer {

    /** Id do loader hoặc môi trường cung cấp, không cần cài thành file mod. */
    private val loaderProvidedIds = setOf(
        "minecraft",
        "java",
        "forge",
        "neoforge",
        "fabricloader",
        "fabric-loader",
        "fabric_loader",
        "quilt_loader",
        "quilt-loader",
        "quilt_base"
    )

    fun analyze(mods: List<ScannedMod>, instance: InstanceProfile): ModHealthReport {
        val enabled = mods.filter { it.enabled }
        if (mods.isEmpty()) {
            return ModHealthReport(
                scannedCount = 0,
                enabledCount = 0,
                findings = listOf(
                    ModHealthFinding(ModHealthIssueType.NO_MODS, ModHealthSeverity.INFO)
                )
            )
        }

        val findings = mutableListOf<ModHealthFinding>()

        enabled.forEach { mod ->
            when (mod.readIssue) {
                ModReadIssue.UNREADABLE -> findings += ModHealthFinding(
                    ModHealthIssueType.UNREADABLE_MOD,
                    ModHealthSeverity.WARNING,
                    mod.fileName
                )
                ModReadIssue.NO_METADATA -> findings += ModHealthFinding(
                    ModHealthIssueType.NO_METADATA,
                    ModHealthSeverity.INFO,
                    mod.fileName
                )
                null -> Unit
            }
            if (mod.platform != ModPlatform.UNKNOWN &&
                !platformFits(mod.platform, instance.loader)
            ) {
                findings += ModHealthFinding(
                    ModHealthIssueType.LOADER_MISMATCH,
                    ModHealthSeverity.WARNING,
                    mod.fileName,
                    "${mod.name} (${mod.platform.name})"
                )
            }
            val range = mod.minecraftRange
            val minecraftVersion = instance.minecraftVersion
            if (!range.isNullOrBlank() &&
                VersionRange.isComparable(minecraftVersion) &&
                !VersionRange.satisfies(range, minecraftVersion)
            ) {
                findings += ModHealthFinding(
                    ModHealthIssueType.MC_VERSION_MISMATCH,
                    ModHealthSeverity.WARNING,
                    mod.fileName,
                    "${mod.name}: $range → ${instance.minecraftVersion}"
                )
            }
        }

        val enabledById = mutableMapOf<String, ScannedMod>()
        enabled.forEach { mod ->
            (mod.modIds + mod.provides).forEach { id -> enabledById.putIfAbsent(id, mod) }
        }
        val disabledIds = mods.asSequence()
            .filterNot { it.enabled }
            .flatMap { (it.modIds + it.provides).asSequence() }
            .toSet()

        val filesById = mutableMapOf<String, MutableList<String>>()
        enabled.forEach { mod ->
            mod.modIds.forEach { id -> filesById.getOrPut(id) { mutableListOf() }.add(mod.fileName) }
        }
        filesById.filterValues { files -> files.distinct().size > 1 }
            .forEach { (id, files) ->
                findings += ModHealthFinding(
                    ModHealthIssueType.DUPLICATE_ID,
                    ModHealthSeverity.WARNING,
                    fileName = null,
                    detail = "$id: ${files.distinct().joinToString(", ")}"
                )
            }

        enabled.forEach { mod ->
            mod.dependencies.filter { it.mandatory }.forEach dependencyLoop@ { dependency ->
                val id = dependency.modId
                if (id in loaderProvidedIds) return@dependencyLoop

                val present = enabledById[id]
                if (present == null) {
                    findings += if (id in disabledIds) {
                        ModHealthFinding(
                            ModHealthIssueType.DISABLED_DEPENDENCY,
                            ModHealthSeverity.WARNING,
                            mod.fileName,
                            "${mod.name} → $id"
                        )
                    } else {
                        ModHealthFinding(
                            ModHealthIssueType.MISSING_DEPENDENCY,
                            ModHealthSeverity.CRITICAL,
                            mod.fileName,
                            "${mod.name} → $id"
                        )
                    }
                    return@dependencyLoop
                }

                val range = dependency.range
                val version = present.version
                if (!range.isNullOrBlank() && VersionRange.isComparable(version) &&
                    !VersionRange.satisfies(range, version)
                ) {
                    findings += ModHealthFinding(
                        ModHealthIssueType.DEPENDENCY_VERSION,
                        ModHealthSeverity.WARNING,
                        present.fileName,
                        "${present.name} $version | $id $range (${mod.name})"
                    )
                }
            }
        }

        return ModHealthReport(
            scannedCount = mods.size,
            enabledCount = enabled.size,
            findings = findings.sortedWith(
                compareBy(
                    { it.severity.ordinal },
                    { it.type.ordinal },
                    { it.fileName.orEmpty() }
                )
            )
        )
    }

    /**
     * Mod Fabric chạy được trên Quilt. Mod Forge không chạy trên Fabric/NeoForge hiện đại.
     * Khi chưa xác định được loader ([InstanceLoader.OTHER]) thì không báo gì để tránh báo sai.
     */
    private fun platformFits(platform: ModPlatform, loader: InstanceLoader): Boolean = when (loader) {
        InstanceLoader.FABRIC -> platform == ModPlatform.FABRIC
        InstanceLoader.QUILT -> platform == ModPlatform.FABRIC || platform == ModPlatform.QUILT
        InstanceLoader.FORGE -> platform == ModPlatform.FORGE || platform == ModPlatform.LEGACY_FORGE
        InstanceLoader.NEOFORGE -> platform == ModPlatform.NEOFORGE
        InstanceLoader.OTHER -> true
    }
}
