/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 *
 * Lớp phủ điều khiển XOYO cho Rust Edition (SPEC mục 2.5): bố cục LayerController mà Java Edition
 * đang dùng, đặt trong một cửa sổ của launcher nằm trên cửa sổ game. Engine không vẽ điều khiển
 * cảm ứng của nó khi lớp phủ này bật; mọi thứ người chơi bấm đi qua RustInput.
 *
 * Nút "XOYO" nhỏ ở góc là cửa sổ thứ hai, luôn chạm được: tắt lớp phủ thì chạm đi xuống game
 * (menu của engine dùng được) và engine vẽ lại điều khiển của nó.
 */
package com.movtery.zalithlauncher.rust

import android.app.Activity
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.movtery.layer_controller.ControlBoxLayout
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.event.EventHandler
import com.movtery.layer_controller.layout.loadLayoutFromFile
import com.movtery.layer_controller.observable.ObservableControlLayout
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.ControlSettings
import com.movtery.zalithlauncher.ui.theme.ZalithLauncherTheme
import java.io.File

object RustControlOverlay {
    private var host: WindowManager? = null
    private var controls: View? = null
    private var controlsParams: WindowManager.LayoutParams? = null
    private var handle: View? = null
    private var owner: OverlayOwner? = null
    private var showing = false

    /** Phím đang giữ trên bố cục, để nhả hết khi tắt lớp phủ giữa chừng. */
    private val PRESSED = mutableSetOf<String>()

    /**
     * Đặt lớp phủ lên cửa sổ của game (`StarlingActivity.onResume`). Không có engine, không có
     * bố cục, hay đã đặt rồi thì thôi: game giữ nguyên điều khiển của nó.
     */
    fun install(activity: Activity) {
        if (!RustInput.available) return
        val manager = activity.windowManager
        if (controls != null && host === manager) return
        remove()
        val layout = runCatching { loadLayoutFromFile(layoutFile() ?: return) }.getOrNull() ?: return
        val token = activity.window.decorView.windowToken ?: return

        val state = OverlayOwner().apply { start() }
        // Bố cục của người chơi được thiết kế trên cả màn hình (trình soạn bố cục), nhưng cửa sổ
        // game có thể nhỏ hơn màn hình: engine đặt tỉ lệ khung hình và tránh camera cutout, nên
        // cửa sổ lùi vào trong một chút. Vẽ bố cục theo toạ độ màn hình rồi dời vào cửa sổ, để
        // nút ở mép trái/phải đứng đúng chỗ đã đặt chứ không lệch vào trong.
        val origin = IntArray(2)
        activity.window.decorView.getLocationOnScreen(origin)
        val display = Point()
        // Cả màn hình, không phải cửa sổ: engine đặt lại kích thước cửa sổ game theo tỉ lệ khung
        // hình, nên `currentWindowMetrics` đã là cửa sổ đó rồi.
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay.getRealSize(display)
        val density = activity.resources.displayMetrics.density
        val compose = ComposeView(activity).apply {
            setViewTreeLifecycleOwner(state)
            setViewTreeSavedStateRegistryOwner(state)
            setViewTreeViewModelStoreOwner(state)
            setContent {
                val observable = remember { ObservableControlLayout(layout) }
                ZalithLauncherTheme {
                    RustControls(
                        layout = observable,
                        canvasX = -origin[0] / density,
                        canvasY = -origin[1] / density,
                        canvasWidth = display.x / density,
                        canvasHeight = display.y / density,
                    )
                }
            }
        }
        val params = windowParams(token, touchable = true)
        val knob = handleView(activity) { setShowing(manager, !showing) }

        runCatching {
            manager.addView(compose, params)
            manager.addView(knob, windowParams(token, touchable = true).apply {
                width = (44 * activity.resources.displayMetrics.density).toInt()
                height = width
                gravity = Gravity.TOP or Gravity.START
                x = width
                y = width
            })
        }.onFailure {
            state.stop()
            return
        }
        host = manager
        controls = compose
        controlsParams = params
        handle = knob
        owner = state
        // Lớp phủ vừa bật: engine không vẽ điều khiển của nó, và FPS bắt đầu ở trạng thái tắt
        // (engine tự nhớ lớp FPS của nó giữa các lần chạy, nên phải nói rõ trạng thái đầu).
        showing = true
        RustInput.overlay(true)
        RustInput.fps(false)
    }

    /** Bỏ lớp phủ khỏi cửa sổ game; engine vẽ lại điều khiển cảm ứng của nó. */
    fun remove() {
        val manager = host ?: return
        controls?.let { view -> runCatching { manager.removeView(view) } }
        handle?.let { view -> runCatching { manager.removeView(view) } }
        owner?.stop()
        RustInput.overlay(false)
        host = null
        controls = null
        controlsParams = null
        handle = null
        owner = null
        showing = false
    }

    private fun setShowing(manager: WindowManager, on: Boolean) {
        showing = on
        val view = controls ?: return
        val params = controlsParams ?: return
        params.flags = if (on) {
            baseFlags
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        runCatching { manager.updateViewLayout(view, params) }
        view.alpha = if (on) 1f else 0f
        RustInput.overlay(on)
        if (!on) {
            // Tắt lớp phủ giữa một lần bấm: nhả mọi phím đang giữ, để nhân vật không chạy mãi.
            for (token in PRESSED.toList()) {
                RustInput.token(token, false)
                PRESSED.remove(token)
            }
        }
    }

    private fun windowParams(token: android.os.IBinder, touchable: Boolean): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            baseFlags or if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { this.token = token }

    /**
     * Một cửa sổ panel nằm trong khung cửa sổ game, không `FLAG_LAYOUT_IN_SCREEN`: khung đó đã
     * trừ vùng camera cutout và phần viền khi game đặt tỉ lệ khung hình, nên toạ độ bố cục trùng
     * với vùng vẽ của game. Để cờ này thì lớp phủ phủ cả màn hình và lệch đúng phần khung đó.
     */
    private val baseFlags: Int
        get() = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

    /** Bố cục đang chọn trong launcher; chưa chọn thì lấy file đầu tiên có trong thư mục. */
    private fun layoutFile(): File? {
        val selected = ControlSettings.controlLayout.getValue()
        if (selected.isNotEmpty()) {
            val file = File(PathManager.DIR_CONTROL_LAYOUTS, selected)
            if (file.isFile) return file
        }
        return PathManager.DIR_CONTROL_LAYOUTS.listFiles()
            ?.filter { it.isFile && it.extension == "json" }
            ?.minByOrNull { it.name }
    }

    private fun handleView(activity: Activity, onClick: () -> Unit): View =
        TextView(activity).apply {
            text = "XOYO"
            setTextColor(Color.WHITE)
            textSize = 11f
            gravity = Gravity.CENTER
            alpha = 0.55f
            background = GradientDrawable().apply {
                cornerRadius = 44f
                setColor(Color.argb(150, 0, 0, 0))
            }
            setOnClickListener { onClick() }
        }

    @Composable
    private fun RustControls(
        layout: ObservableControlLayout,
        canvasX: Float,
        canvasY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
    ) {
        val handler = remember {
            EventHandler { event, pressed -> onLayoutEvent(event, pressed) }
        }
        var fps by remember { mutableStateOf(false) }
        var dragged by remember { mutableStateOf<Offset?>(null) }
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .offset(x = canvasX.dp, y = canvasY.dp)
                    .requiredSize(width = canvasWidth.dp, height = canvasHeight.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Kéo ở chỗ trống là xoay camera, như ngón tay trên điều khiển của Starling:
                        // chỉ nhận những điểm mà bố cục không lấy.
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    val change = event.changes.firstOrNull { it.pressed }
                                    if (change == null || event.changes.any { it.isConsumed }) {
                                        dragged = null
                                        continue
                                    }
                                    val previous = dragged
                                    dragged = change.position
                                    if (previous != null) {
                                        RustInput.look(
                                            change.position.x - previous.x,
                                            change.position.y - previous.y,
                                        )
                                    }
                                }
                            }
                        }
                ) {
                    ControlBoxLayout(
                        modifier = Modifier.fillMaxSize(),
                        observedLayout = layout,
                        eventHandler = handler,
                        isCursorGrabbing = true,
                        checkOccupiedPointers = { false },
                    ) {}
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (fps) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                    )
                    .clickable {
                        fps = !fps
                        RustInput.fps(fps)
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                // "FPS" là nhãn ngắn, không phải câu chữ cần dịch; chuỗi đầy đủ ở
                // R.string.game_menu_option_switch_fps của Java Edition.
                Text(
                    text = "FPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (fps) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }

    private fun onLayoutEvent(event: ClickEvent, pressed: Boolean) {
        // Bố cục dùng cả `Key` (phím) và `LauncherEvent` (nút chuột, cuộn, "Virtual Mouse");
        // cả hai đi qua bảng token của engine. Chỉ sự kiện của riêng launcher (mở bàn phím,
        // mở menu) là chưa có đường tương ứng trong Rust Edition.
        val token = RustInput.tokenFor(event) ?: return
        if (pressed) PRESSED.add(token) else PRESSED.remove(token)
        RustInput.token(token, pressed)
    }
}

/**
 * Chủ sở hữu vòng đời cho ComposeView trong một cửa sổ không phải Activity: Compose cần chủ vòng
 * đời, saved state và ViewModel store, và cửa sổ của launcher không có cái nào trong ba thứ đó.
 */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore: ViewModelStore = ViewModelStore()

    fun start() {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }
}
