/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

/** Loại mod loader mà một file mod khai báo. */
enum class ModPlatform { FABRIC, QUILT, FORGE, NEOFORGE, LEGACY_FORGE, UNKNOWN }

/** Mod loader của phiên bản đang chọn. [OTHER] nghĩa là chưa xác định, khi đó không báo sai loader. */
enum class InstanceLoader { FABRIC, QUILT, FORGE, NEOFORGE, OTHER }

/** Một phụ thuộc mod khai báo trong metadata. [range] null hoặc rỗng nghĩa là mọi phiên bản. */
data class ModDependency(
    val modId: String,
    val range: String? = null,
    val mandatory: Boolean = true
)

/** Lỗi khi đọc file mod. */
enum class ModReadIssue {
    /** File không mở được như zip (tải dở, hỏng header...). */
    UNREADABLE,

    /** File mở được nhưng không có metadata mod nào đã biết. */
    NO_METADATA
}

/**
 * Một file mod đã quét.
 * @param modIds mọi id mod mà file khai báo (một jar có thể chứa nhiều mod)
 * @param provides các id khác mà file đáp ứng được (ví dụ `provides` của Fabric)
 * @param minecraftRange khoảng phiên bản Minecraft mà mod yêu cầu, null nếu không khai báo
 */
data class ScannedMod(
    val fileName: String,
    val enabled: Boolean,
    val modIds: List<String> = emptyList(),
    val provides: List<String> = emptyList(),
    val name: String = fileName,
    val version: String? = null,
    val platform: ModPlatform = ModPlatform.UNKNOWN,
    val minecraftRange: String? = null,
    val dependencies: List<ModDependency> = emptyList(),
    val readIssue: ModReadIssue? = null
)

/** Bối cảnh phiên bản dùng để đối chiếu mod. */
data class InstanceProfile(
    val loader: InstanceLoader,
    val minecraftVersion: String?
)

enum class ModHealthSeverity { CRITICAL, WARNING, INFO }

enum class ModHealthIssueType {
    DUPLICATE_ID,
    MISSING_DEPENDENCY,
    DEPENDENCY_VERSION,
    DISABLED_DEPENDENCY,
    LOADER_MISMATCH,
    MC_VERSION_MISMATCH,
    UNREADABLE_MOD,
    NO_METADATA,
    NO_MODS
}

/**
 * Một vấn đề tìm thấy.
 * @param fileName file liên quan, null nếu vấn đề nằm giữa nhiều file
 * @param detail dữ liệu thô (tên file, id mod, phiên bản); giao diện chỉ dịch phần tiêu đề
 */
data class ModHealthFinding(
    val type: ModHealthIssueType,
    val severity: ModHealthSeverity,
    val fileName: String? = null,
    val detail: String? = null
)

data class ModHealthReport(
    val scannedCount: Int,
    val enabledCount: Int,
    val findings: List<ModHealthFinding>
) {
    val issueCount: Int
        get() = findings.count { it.severity != ModHealthSeverity.INFO }
}
