/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.version.mod.health

import java.io.File
import java.util.Locale

enum class ModHealthSeverity { ERROR, WARNING, INFO }

enum class ModHealthCode {
    /** File .jar không mở được như zip, thường do tải về bị cắt. */
    UNREADABLE_JAR,

    /** Hai file đang bật cùng khai báo một mod id. */
    DUPLICATE_MOD_ID,

    /** Hai file đang bật trùng tên sau khi bỏ hậu tố .disabled. */
    DUPLICATE_FILE_NAME,

    /** Mod đang bật yêu cầu một mod không có trong thư mục. */
    MISSING_DEPENDENCY,

    /** Mod yêu cầu có trong thư mục nhưng đang tắt. */
    DISABLED_DEPENDENCY,

    /** Mod được đóng gói cho loader khác với loader của phiên bản. */
    LOADER_MISMATCH,

    /** Không phát hiện vấn đề nào từ metadata. */
    NO_ISSUES
}

/**
 * Một vấn đề tìm thấy khi đọc metadata.
 * @param subject id mod, tên file hoặc tên phụ thuộc tùy theo [code]
 * @param detail danh sách file liên quan, đã sắp xếp, có thể rỗng
 */
data class ModHealthIssue(
    val code: ModHealthCode,
    val severity: ModHealthSeverity,
    val subject: String,
    val detail: List<String> = emptyList()
)

data class ModHealthReport(
    val scanned: Int,
    val enabled: Int,
    val issues: List<ModHealthIssue>
) {
    val errorCount: Int get() = issues.count { it.severity == ModHealthSeverity.ERROR }
    val warningCount: Int get() = issues.count { it.severity == ModHealthSeverity.WARNING }
    val hasProblems: Boolean get() = issues.any { it.code != ModHealthCode.NO_ISSUES }
}

/**
 * Bộ phân tích tĩnh trên metadata đã đọc. Không đọc đĩa, không gọi mạng, không dùng AI:
 * mỗi kết quả là một quan hệ suy ra trực tiếp từ id, phụ thuộc và loader đã khai báo.
 *
 * Không báo thiếu mod khi phiên bản không có mod loader: khi đó toàn bộ mod không chạy,
 * và vấn đề thật là thiếu loader, không phải từng phụ thuộc.
 */
object ModHealthAnalyzer {

    fun analyze(
        mods: List<ModFileInfo>,
        instanceLoader: ModHealthLoader? = null
    ): ModHealthReport {
        val enabledMods = mods.filter { it.enabled }
        val issues = mutableListOf<ModHealthIssue>()

        mods.filter { !it.readable }.forEach { mod ->
            issues += ModHealthIssue(
                ModHealthCode.UNREADABLE_JAR,
                ModHealthSeverity.WARNING,
                mod.fileName
            )
        }

        reportDuplicateIds(enabledMods, issues)
        reportDuplicateFileNames(enabledMods, issues)

        if (instanceLoader != null && instanceLoader != ModHealthLoader.UNKNOWN) {
            reportLoaderMismatch(enabledMods, instanceLoader, issues)
        }

        reportDependencies(enabledMods, mods.filterNot { it.enabled }, issues)

        if (issues.isEmpty()) {
            issues += ModHealthIssue(ModHealthCode.NO_ISSUES, ModHealthSeverity.INFO, "")
        }

        return ModHealthReport(
            scanned = mods.size,
            enabled = enabledMods.size,
            issues = issues.sortedWith(
                compareBy(
                    { it.severity.ordinal },
                    { it.code.ordinal },
                    { it.subject.lowercase(Locale.ROOT) }
                )
            )
        )
    }

    private fun reportDuplicateIds(
        enabledMods: List<ModFileInfo>,
        issues: MutableList<ModHealthIssue>
    ) {
        val filesById = mutableMapOf<String, MutableSet<String>>()
        enabledMods.forEach { mod ->
            mod.modIds.forEach { id ->
                filesById.getOrPut(id) { mutableSetOf() }.add(mod.fileName)
            }
        }
        filesById.filterValues { it.size > 1 }.forEach { (id, files) ->
            issues += ModHealthIssue(
                ModHealthCode.DUPLICATE_MOD_ID,
                ModHealthSeverity.ERROR,
                id,
                files.sorted()
            )
        }
    }

    private fun reportDuplicateFileNames(
        enabledMods: List<ModFileInfo>,
        issues: MutableList<ModHealthIssue>
    ) {
        enabledMods.groupBy { it.baseName.lowercase(Locale.ROOT) }
            .filterValues { it.size > 1 }
            .forEach { (_, mods) ->
                issues += ModHealthIssue(
                    ModHealthCode.DUPLICATE_FILE_NAME,
                    ModHealthSeverity.WARNING,
                    mods.first().baseName,
                    mods.map { it.fileName }.sorted()
                )
            }
    }

    private fun reportLoaderMismatch(
        enabledMods: List<ModFileInfo>,
        instanceLoader: ModHealthLoader,
        issues: MutableList<ModHealthIssue>
    ) {
        enabledMods.forEach { mod ->
            if (mod.loader == ModHealthLoader.UNKNOWN) return@forEach
            if (!accepts(instanceLoader, mod.loader)) {
                issues += ModHealthIssue(
                    ModHealthCode.LOADER_MISMATCH,
                    ModHealthSeverity.WARNING,
                    mod.fileName,
                    listOf("${instanceLoader.name.lowercase(Locale.ROOT)} <- ${mod.loader.name.lowercase(Locale.ROOT)}")
                )
            }
        }
    }

    /** Quilt chạy được mod Fabric; các cặp còn lại không tương thích. */
    private fun accepts(instanceLoader: ModHealthLoader, modLoader: ModHealthLoader): Boolean =
        when (instanceLoader) {
            ModHealthLoader.FABRIC -> modLoader == ModHealthLoader.FABRIC
            ModHealthLoader.QUILT -> modLoader == ModHealthLoader.FABRIC || modLoader == ModHealthLoader.QUILT
            ModHealthLoader.FORGE -> modLoader == ModHealthLoader.FORGE
            ModHealthLoader.NEOFORGE -> modLoader == ModHealthLoader.NEOFORGE
            ModHealthLoader.LITELOADER -> modLoader == ModHealthLoader.LITELOADER
            ModHealthLoader.UNKNOWN -> true
        }

    private fun reportDependencies(
        enabledMods: List<ModFileInfo>,
        disabledMods: List<ModFileInfo>,
        issues: MutableList<ModHealthIssue>
    ) {
        val enabledIds = enabledMods.flatMap { it.modIds }.toSet()
        val disabledIds = disabledMods.flatMap { it.modIds }.toSet()

        enabledMods.forEach { mod ->
            val ownIds = mod.modIds.toSet()
            val reported = mutableSetOf<String>()
            mod.dependencies
                .filter { it.required && it.side != ModHealthSide.SERVER }
                .filter { it.id !in ModJarInspector.BUILT_IN_IDS }
                .filter { it.id !in ownIds }
                .forEach { dependency ->
                    if (dependency.id in enabledIds) return@forEach
                    if (!reported.add(dependency.id)) return@forEach

                    val disabled = dependency.id in disabledIds
                    issues += ModHealthIssue(
                        if (disabled) ModHealthCode.DISABLED_DEPENDENCY else ModHealthCode.MISSING_DEPENDENCY,
                        if (disabled) ModHealthSeverity.WARNING else ModHealthSeverity.ERROR,
                        dependency.id,
                        listOf(mod.fileName)
                    )
                }
        }
    }
}

/**
 * Quét thư mục mod trên luồng IO và trả về báo cáo sức khỏe.
 * Chỉ đọc metadata của file .jar; file khác (zip, txt) bị bỏ qua.
 */
object ModHealthScanner {
    fun scan(modsDir: File, instanceLoader: ModHealthLoader? = null): ModHealthReport {
        val files = modsDir.listFiles()?.filter { it.isFile } ?: emptyList()
        val mods = files.mapNotNull { file ->
            val lower = file.name.lowercase(Locale.ROOT)
            when {
                lower.endsWith(".jar") ->
                    ModJarInspector.inspect(file, enabled = true)
                lower.endsWith(".jar${ModFileInfo.DISABLED_SUFFIX}") ->
                    ModJarInspector.inspect(file, enabled = false)
                else -> null
            }
        }
        return ModHealthAnalyzer.analyze(mods, instanceLoader)
    }
}
