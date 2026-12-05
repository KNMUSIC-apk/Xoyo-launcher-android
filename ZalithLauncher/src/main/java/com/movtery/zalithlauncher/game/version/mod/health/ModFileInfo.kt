/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.version.mod.health

/**
 * Loader ghi trong metadata của file mod. Khác với loader của phiên bản đang cài:
 * dùng để phát hiện mod Forge nằm trong phiên bản Fabric và ngược lại.
 */
enum class ModHealthLoader {
    FABRIC,
    QUILT,
    FORGE,
    NEOFORGE,
    LITELOADER,
    UNKNOWN
}

/** Phía mà mod cần một phụ thuộc. Phụ thuộc chỉ dành cho server không ảnh hưởng client. */
enum class ModHealthSide {
    CLIENT,
    SERVER,
    BOTH
}

/**
 * Một phụ thuộc khai báo trong metadata của mod.
 * @param id id mod được yêu cầu (đã chuẩn hóa chữ thường)
 * @param required false nếu metadata ghi là tùy chọn (Fabric recommends/suggests, Quilt optional)
 * @param side phía áp dụng
 */
data class ModDependency(
    val id: String,
    val required: Boolean,
    val side: ModHealthSide = ModHealthSide.BOTH
)

/**
 * Ảnh chụp metadata của một file mod, không giữ tham chiếu tới file.
 * @param modIds các id mod trong file (file Forge cũ có thể chứa nhiều mod)
 */
data class ModFileInfo(
    val fileName: String,
    val enabled: Boolean,
    val loader: ModHealthLoader,
    val modIds: List<String>,
    val dependencies: List<ModDependency>,
    val readable: Boolean
) {
    /** Tên file không tính hậu tố .disabled, dùng để so trùng tên. */
    val baseName: String
        get() = fileName.removeSuffix(DISABLED_SUFFIX)
            .removeSuffix(DISABLED_SUFFIX.uppercase())

    companion object {
        const val DISABLED_SUFFIX = ".disabled"
    }
}
