package com.xoyo.launcher.ui

import android.content.Context
import android.view.View
import com.xoyo.launcher.MainActivity

/** Màn hình trong launcher. Mỗi màn hình chỉ dựng view một lần để chuyển trang không tải lại dữ liệu. */
abstract class Screen(val host: MainActivity) {

    private var cachedView: View? = null

    fun view(): View = cachedView ?: create().also { cachedView = it }

    protected abstract fun create(): View

    open fun onShow() {}

    open fun onHide() {}

    /** Lọc trực tiếp khi người dùng đang gõ. */
    /** Activity sắp bị hủy: dừng mọi tác vụ nền và bộ đo để không rò rỉ. */
    open fun onDestroy() {}

    open fun onSearch(query: String) {}

    /** Người dùng bấm tìm / Enter. Mặc định dùng chung với lọc trực tiếp. */
    open fun onSearchSubmit(query: String) {
        onSearch(query)
    }

    protected val context: Context get() = host
}
