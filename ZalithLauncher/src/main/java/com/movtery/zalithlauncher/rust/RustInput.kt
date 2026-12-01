/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 *
 * Kênh nhập của lớp phủ điều khiển XOYO cho Rust Edition (SPEC mục 2.5). Bố cục XOYO dùng
 * ControlEventKeycode ("GLFW_..."), engine dùng token kiểu "key.keyboard.w" của Minecraft, nên
 * mọi thứ đi qua bảng đổi tên ở đây. Engine nhận qua RustInput_* trong android_lib.rs.
 */
package com.movtery.zalithlauncher.rust

import com.movtery.inputmap.keycodes.ControlEventKeycode
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_DOWN
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_DOWN_SINGLE
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_UP
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_UP_SINGLE

object RustInput {
    private const val LIBRARY = "horizon_android"

    private val loaded: Boolean by lazy { runCatching { System.loadLibrary(LIBRARY) }.isSuccess }

    /** Có engine trong APK hay không. Không có thì lớp phủ không bật, game giữ điều khiển của nó. */
    val available: Boolean get() = loaded

    /** Một phím hoặc nút chuột của bố cục: giữ xuống (`down`) hay nhả ra. */
    @JvmStatic
    external fun token(token: String, down: Boolean)

    /** Kéo camera trên vùng trống của bố cục, tính bằng pixel màn hình. */
    @JvmStatic
    external fun look(dx: Float, dy: Float)

    /** Bật/tắt lớp FPS của engine (nút FPS trong lớp phủ). */
    @JvmStatic
    external fun fps(on: Boolean)

    /** Lớp phủ XOYO đang phủ lên game; tắt thì game vẽ lại điều khiển cảm ứng của nó. */
    @JvmStatic
    external fun overlay(on: Boolean)

    /** Token của engine cho một lần bấm của bố cục, `null` khi engine không có gì để làm.
     *
     * Bố cục dùng hai kiểu sự kiện: `Key` (phím GLFW) và `LauncherEvent` (nút chuột, cuộn, và
     * các nút engine như "Virtual Mouse"). Cả hai đều đổi được sang token của engine; chỉ những
     * sự kiện của chính launcher (bàn phím, menu) là không có đường tương ứng. */
    fun tokenFor(event: ClickEvent): String? = when (event.type) {
        ClickEvent.Type.Key -> GLFW_TOKENS[event.key] ?: engineToken(event.key)
        ClickEvent.Type.LauncherEvent -> GLFW_TOKENS[event.key] ?: launcherToken(event.key)
        else -> null
    }

    /** Bố cục ghi thẳng tên token của engine ("mouse.virtual.toggle", "key.keyboard.w"). */
    private fun engineToken(key: String): String? = key.takeIf {
        it.startsWith("key.") || it.startsWith("mouse.") || it.startsWith("action:")
    }

    /** Sự kiện launcher của Java Edition đổi sang token engine tương ứng. */
    private fun launcherToken(key: String): String? = when (key) {
        LAUNCHER_EVENT_SCROLL_UP, LAUNCHER_EVENT_SCROLL_UP_SINGLE -> "mouse.scroll.up"
        LAUNCHER_EVENT_SCROLL_DOWN, LAUNCHER_EVENT_SCROLL_DOWN_SINGLE -> "mouse.scroll.down"
        else -> engineToken(key)
    }

    private val GLFW_TOKENS: Map<String, String> = buildMap {
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ".forEach { c ->
            put("GLFW_KEY_$c", "key.keyboard.${c.lowercaseChar()}")
        }
        ('0'..'9').forEach { put("GLFW_KEY_$it", "key.keyboard.$it") }
        (1..12).forEach { put("GLFW_KEY_F$it", "key.keyboard.f$it") }
        putAll(
            mapOf(
                ControlEventKeycode.GLFW_KEY_SPACE to "key.keyboard.space",
                ControlEventKeycode.GLFW_KEY_APOSTROPHE to "key.keyboard.apostrophe",
                ControlEventKeycode.GLFW_KEY_COMMA to "key.keyboard.comma",
                ControlEventKeycode.GLFW_KEY_MINUS to "key.keyboard.minus",
                ControlEventKeycode.GLFW_KEY_PERIOD to "key.keyboard.period",
                ControlEventKeycode.GLFW_KEY_SLASH to "key.keyboard.slash",
                ControlEventKeycode.GLFW_KEY_SEMICOLON to "key.keyboard.semicolon",
                ControlEventKeycode.GLFW_KEY_EQUAL to "key.keyboard.equal",
                ControlEventKeycode.GLFW_KEY_LEFT_BRACKET to "key.keyboard.left.bracket",
                ControlEventKeycode.GLFW_KEY_BACKSLASH to "key.keyboard.backslash",
                ControlEventKeycode.GLFW_KEY_RIGHT_BRACKET to "key.keyboard.right.bracket",
                ControlEventKeycode.GLFW_KEY_GRAVE_ACCENT to "key.keyboard.grave.accent",
                ControlEventKeycode.GLFW_KEY_ESCAPE to "key.keyboard.escape",
                ControlEventKeycode.GLFW_KEY_ENTER to "key.keyboard.enter",
                ControlEventKeycode.GLFW_KEY_TAB to "key.keyboard.tab",
                ControlEventKeycode.GLFW_KEY_BACKSPACE to "key.keyboard.backspace",
                ControlEventKeycode.GLFW_KEY_INSERT to "key.keyboard.insert",
                ControlEventKeycode.GLFW_KEY_DELETE to "key.keyboard.delete",
                ControlEventKeycode.GLFW_KEY_RIGHT to "key.keyboard.right",
                ControlEventKeycode.GLFW_KEY_LEFT to "key.keyboard.left",
                ControlEventKeycode.GLFW_KEY_DOWN to "key.keyboard.down",
                ControlEventKeycode.GLFW_KEY_UP to "key.keyboard.up",
                ControlEventKeycode.GLFW_KEY_PAGE_UP to "key.keyboard.page.up",
                ControlEventKeycode.GLFW_KEY_PAGE_DOWN to "key.keyboard.page.down",
                ControlEventKeycode.GLFW_KEY_HOME to "key.keyboard.home",
                ControlEventKeycode.GLFW_KEY_END to "key.keyboard.end",
                ControlEventKeycode.GLFW_KEY_CAPS_LOCK to "key.keyboard.caps.lock",
                ControlEventKeycode.GLFW_KEY_LEFT_SHIFT to "key.keyboard.left.shift",
                ControlEventKeycode.GLFW_KEY_LEFT_CONTROL to "key.keyboard.left.control",
                ControlEventKeycode.GLFW_KEY_LEFT_ALT to "key.keyboard.left.alt",
                ControlEventKeycode.GLFW_KEY_LEFT_SUPER to "key.keyboard.left.win",
                ControlEventKeycode.GLFW_KEY_RIGHT_SHIFT to "key.keyboard.right.shift",
                ControlEventKeycode.GLFW_KEY_RIGHT_CONTROL to "key.keyboard.right.control",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_LEFT to "key.mouse.left",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_RIGHT to "key.mouse.right",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_MIDDLE to "key.mouse.middle",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_1 to "key.mouse.left",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_2 to "key.mouse.right",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_3 to "key.mouse.middle",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_4 to "key.mouse.4",
                ControlEventKeycode.GLFW_MOUSE_BUTTON_5 to "key.mouse.5",
            )
        )
    }
}
