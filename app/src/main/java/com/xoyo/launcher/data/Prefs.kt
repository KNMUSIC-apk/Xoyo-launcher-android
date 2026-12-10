package com.xoyo.launcher.data

import android.content.Context

/**
 * Toàn bộ tùy chọn giao diện của launcher.
 * Lưu bằng SharedPreferences nên không phụ thuộc thư viện ngoài và không mất khi xoay màn hình.
 */
class Prefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Thanh bên thu gọn chỉ còn icon (chỉ áp dụng cho bố cục rộng). */
    var sidebarCollapsed: Boolean
        get() = prefs.getBoolean(KEY_SIDEBAR_COLLAPSED, false)
        set(value) = prefs.edit().putBoolean(KEY_SIDEBAR_COLLAPSED, value).apply()

    /** Tắt hiệu ứng xuất hiện / chuyển trang để tiết kiệm tài nguyên. */
    var reducedMotion: Boolean
        get() = prefs.getBoolean(KEY_REDUCED_MOTION, false)
        set(value) = prefs.edit().putBoolean(KEY_REDUCED_MOTION, value).apply()

    /** Người dùng đã tự bật/tắt thanh bên hay chưa (để không tự thu gọn lại). */
    var sidebarChosenByUser: Boolean
        get() = prefs.getBoolean(KEY_SIDEBAR_USER_SET, false)
        set(value) = prefs.edit().putBoolean(KEY_SIDEBAR_USER_SET, value).apply()

    /** Độ đậm lớp phủ tối trên ảnh nền, 45..95 (%). */
    var backgroundDim: Int
        get() = prefs.getInt(KEY_BACKGROUND_DIM, 86)
        set(value) = prefs.edit().putInt(KEY_BACKGROUND_DIM, value.coerceIn(45, 95)).apply()

    private companion object {
        const val NAME = "xoyo_ui_prefs"
        const val KEY_SIDEBAR_COLLAPSED = "sidebar_collapsed"
        const val KEY_SIDEBAR_USER_SET = "sidebar_user_set"
        const val KEY_REDUCED_MOTION = "reduced_motion"
        const val KEY_BACKGROUND_DIM = "background_dim"
    }
}
