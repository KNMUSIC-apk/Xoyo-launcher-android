package org.lwjgl.glfw;

import static com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_DISABLED;
import static com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_ENABLED;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.MotionEvent;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

import com.movtery.inputmap.keycodes.LwjglGlfwKeycode;
import com.movtery.zalithlauncher.BuildKeys;
import com.movtery.zalithlauncher.bridge.CursorShape;
import com.movtery.zalithlauncher.bridge.LoggerBridge;
import com.movtery.zalithlauncher.bridge.NativeLibraryLoader;
import com.movtery.zalithlauncher.bridge.ZLBridgeStates;
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker;
import com.movtery.zalithlauncher.context.ContextsKt;
import com.movtery.zalithlauncher.game.input.EfficientAndroidLWJGLKeycode;
import com.movtery.zalithlauncher.game.sdl.DirectGamepadEnableHandler;
import com.movtery.zalithlauncher.game.sdl.SdlBridge;

import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLSurface;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import dalvik.annotation.optimization.CriticalNative;

@Keep
public class CallbackBridge {
    private static final int GLFW_IBEAM_CURSOR = 0x36002;
    private static final int GLFW_HAND_CURSOR = 0x36004;
    private static final int GLFW_CROSSHAIR_CURSOR = 0x36003;
    private static final int GLFW_RESIZE_NS_CURSOR = 0x36006;
    private static final int GLFW_RESIZE_EW_CURSOR = 0x36005;
    private static final int GLFW_RESIZE_ALL_CURSOR = 0x36009;
    private static final int GLFW_NOT_ALLOWED_CURSOR = 0x3600A;
    private static final int GLFW_ARROW_CURSOR = 0x36001;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile ClipboardManager sClipboardManager;
    private static volatile boolean isGrabbing = false;
    private static final Consumer<Boolean> grabListener = isGrabbing ->
            ZLBridgeStates.changeCursorMode(isGrabbing ? CURSOR_DISABLED : CURSOR_ENABLED);

    private static int cursorShape = GLFW_ARROW_CURSOR;
    private static final Consumer<CursorShape> cursorShapeListener = ZLBridgeStates::changeCursorShape;

    private static void postFrameCallbackDelayed(Choreographer.FrameCallback callback, long delayMillis) {
        MAIN_HANDLER.post(() -> Choreographer.getInstance().postFrameCallbackDelayed(callback, delayMillis));
    }
    
    public static final int CLIPBOARD_COPY = 2000;
    public static final int CLIPBOARD_PASTE = 2001;
    public static final int CLIPBOARD_OPEN = 2002;

    // SDL launcher integration. See the AAMC reference implementation:
    // https://github.com/AngelAuraMC/Amethyst-Android
    // Notification types
    public static final int NOTIF_TYPE_SDL = 0;

    // Notification actions
    public static final int ACTION_INIT_LAUNCHER_INTEGRATION = 0;
    public static final int ACTION_SEND_TEXTBOX_RECT = 1;

    // org.lwjgl.sdl.SDLInit 通过这两个常量调用 nativeNotifyLauncher
    public static final int SDL = NOTIF_TYPE_SDL;
    public static final int INIT = ACTION_INIT_LAUNCHER_INTEGRATION;

    /**
     * 由 JRE 侧（sdl_hook JNI）调用的通知入口。
     * @return 通知是否处理成功
     */
    @SuppressWarnings("unused")
    @Keep
    public static boolean notifyLauncher(int type, int... action) {
        if (action == null || action.length == 0) {
            LoggerBridge.append("ZalithLauncher: SDL notification has no action");
            return false;
        }
        switch (type) {
            case NOTIF_TYPE_SDL:
                if (action[0] == ACTION_INIT_LAUNCHER_INTEGRATION) {
                    if (!SdlBridge.markSdlInitialized()) {
                        return true;
                    }
                    try {
                        LoggerBridge.append("ZalithLauncher: loading SDL3");
                        System.loadLibrary("SDL3");
                        LoggerBridge.append("ZalithLauncher: loading SDL2");
                        System.loadLibrary("SDL2");
                        LoggerBridge.append("ZalithLauncher: setting up SDL JNI");
                        SdlBridge.setupJNI();
                        LoggerBridge.append("ZalithLauncher: binding SDL surface");
                        SdlBridge.setSdlEnabled(true);
                        SDLSurface surface = SDLActivity.getSDLSurface();
                        if (surface != null) {
                            surface.surfaceChanged();
                            if (windowWidth > 0 && windowHeight > 0) {
                                surface.nativeResize(windowWidth, windowHeight);
                            }
                        }
                        LoggerBridge.append("ZalithLauncher: SDL support enabled!");
                        return true;
                    } catch (Throwable e) {
                        SdlBridge.setSdlEnabled(false);
                        SdlBridge.clearSdlInitialized();
                        StringWriter trace = new StringWriter();
                        e.printStackTrace(new PrintWriter(trace));
                        LoggerBridge.append("ZalithLauncher: SDL launcher integration is unavailable:\n" + trace);
                    }
                }
                if (action[0] == ACTION_SEND_TEXTBOX_RECT) {
                    // TODO: 输入框位置同步（后续接入）
                }
        }
        return false;
    }

    /**
     * org.lwjgl.sdl.SDLInit（LWJGL 3.4.1 的 SDL Java 绑定）调用的入口，转发到 {@link #notifyLauncher}。
     * 注意：LWJGL 组件内声明为 native，运行时以本实现为准（避免依赖额外 C 符号）。
     */
    @SuppressWarnings("unused")
    @Keep
    public static void nativeNotifyLauncher(int type, int... action) {
        notifyLauncher(type, action);
    }
    
    public static volatile int windowWidth, windowHeight;
    public static volatile int physicalWidth, physicalHeight;
    public static float mouseX, mouseY, deltaX, deltaY;
    private static int sMouseButtonState = 0;

    // Aim assist (bật/tắt từ menu trong game): khi đang giữ chuột trái (đánh),
    // delta camera ở chế độ bắt chuột được giảm hệ số để chỉnh tâm mịn hơn,
    // bớt lố tay kiểu ADS trên mobile — không can thiệp vào game/entity.
    public static volatile boolean aimAssistEnabled = false;
    public static volatile float aimAssistStrength = 2.5f;
    private static volatile boolean aimLeftButtonDown = false;
    // Bộ định hình aim (chỉ khi đang giữ nút đánh): đầu ra đã làm mượt và
    // hướng lia gần nhất để ghìm các lần đảo hướng sửa tâm (flick quá đà).
    private static float aimSmoothX = 0f, aimSmoothY = 0f;
    private static float aimDirX = 0f, aimDirY = 0f;
    private static boolean aimHasDir = false;

    private static void aimResetShaping() {
        aimSmoothX = 0f;
        aimSmoothY = 0f;
        aimDirX = 0f;
        aimDirY = 0f;
        aimHasDir = false;
    }
    public volatile static boolean holdingAlt, holdingCapslock, holdingCtrl,
            holdingNumlock, holdingShift;

    // GLFW direct gamepad 共享缓冲
    public static final ByteBuffer sGamepadButtonBuffer;
    public static final FloatBuffer sGamepadAxisBuffer;
    public static boolean sGamepadDirectInput = false;
    // Use a weak reference here to avoid possibly statically referencing a Context.
    private static @Nullable WeakReference<DirectGamepadEnableHandler> sDirectGamepadEnableHandler;

    public static void putMouseEventWithCoords(int button, float x, float y) {
        sendCursorPos(x, y);
        putMouseEvent(button);
    }

    public static void putMouseEvent(int button) {
        putMouseEvent(button, true);
        postFrameCallbackDelayed(l -> putMouseEvent(button, false), 33);
    }
    
    public static void putMouseEvent(int button, boolean isDown) {
        sendMouseKeycode(button, CallbackBridge.getCurrentMods(), isDown);
    }


    public static void sendCursorPos(float x, float y) {
        mouseX = x;
        mouseY = y;
        deltaX = 0f;
        deltaY = 0f;
        nativeSendCursorPos(mouseX, mouseY);
        if (!SdlBridge.getSdlEnabled()) return;
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE, x, y, false);
    }

    public static void sendCursorDelta(float x, float y) {
        if (aimAssistEnabled && aimLeftButtonDown) {
            float strength = aimAssistStrength < 0.6f ? 0.6f
                    : Math.min(aimAssistStrength, 5.0f);
            float base = 1.0f / strength;
            float sN = (strength - 0.6f) / 4.4f; // 0..1 theo thanh độ dính
            float mag = (float) Math.sqrt(x * x + y * y);

            // 1) Chống rung kiểu 1-euro: vuốt càng chậm càng được làm mượt mạnh,
            //    vuốt nhanh thì đáp ứng gần như tức thì — đỡ rung tay lúc chỉnh
            //    tâm mà không thêm độ trễ cho cú flick.
            float speedT = Math.min(1.0f, mag / 70.0f);
            float alphaLow = 0.75f - 0.35f * sN;
            float alphaHigh = 0.95f - 0.10f * sN;
            float alpha = alphaLow + (alphaHigh - alphaLow) * speedT;
            aimSmoothX += (x - aimSmoothX) * alpha;
            aimSmoothY += (y - aimSmoothY) * alpha;
            float sx = aimSmoothX, sy = aimSmoothY;
            float smag = (float) Math.sqrt(sx * sx + sy * sy);

            // 2) Ghìm đảo hướng: quay ngược so với hướng lia gần nhất (thường là
            //    flick quá đà đang sửa tâm) bị giảm thêm hệ số — tâm "dính" ở
            //    người địch thay vì giật qua giật lại hai bên.
            float revFactor = 1.0f;
            if (aimHasDir && smag > 0.01f) {
                float dot = (sx * aimDirX + sy * aimDirY) / smag;
                if (dot < 0f) {
                    revFactor = 1.0f + dot * (0.25f + 0.45f * sN);
                }
            }
            if (smag > 0.5f) {
                float ux = sx / smag, uy = sy / smag;
                if (!aimHasDir) {
                    aimDirX = ux;
                    aimDirY = uy;
                    aimHasDir = true;
                } else {
                    aimDirX = aimDirX * 0.85f + ux * 0.15f;
                    aimDirY = aimDirY * 0.85f + uy * 0.15f;
                    float dl = (float) Math.sqrt(aimDirX * aimDirX + aimDirY * aimDirY);
                    if (dl > 0.0001f) {
                        aimDirX /= dl;
                        aimDirY /= dl;
                    }
                }
            }

            // 3) Đường cong phi tuyến theo độ lớn sau làm mượt: lia thừa nhỏ bị
            //    triệt mạnh, flick lớn có chủ đích vẫn qua gần trọn.
            float curve = 0.32f + 0.68f * Math.min(1.0f, smag / 28.0f);
            float factor = base * curve * revFactor;
            x = sx * factor;
            y = sy * factor;
        } else {
            aimResetShaping();
        }
        deltaX = x;
        deltaY = y;
        mouseX += x;
        mouseY += y;
        nativeSendCursorPos(mouseX, mouseY);
        if (!SdlBridge.getSdlEnabled()) return;
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE, x, y, true);
    }

    public static void sendKeycode(int keycode, char keychar, int scancode, int modifiers, boolean isDown) {
        if (keycode > LwjglGlfwKeycode.GLFW_KEY_UNKNOWN && keycode <= LwjglGlfwKeycode.GLFW_KEY_LAST) {
            nativeSendKey(keycode, scancode, isDown ? 1 : 0, modifiers);
        }
        if (isDown && !Character.isISOControl(keychar)) {
            nativeSendCharMods(keychar, modifiers);
            nativeSendChar(keychar);
        }
        if (!SdlBridge.getSdlEnabled()) return;
        int androidKeycode = EfficientAndroidLWJGLKeycode.getSdlAndroidKeycode(keycode);
        if (androidKeycode == KeyEvent.KEYCODE_UNKNOWN) return;
        try {
            if (isDown) {
                SDLActivity.onNativeKeyDown(androidKeycode);
                // 游戏只在 SDL_EVENT_TEXT_INPUT 里插入字符，仅 KEYDOWN 不会有任何输入
                if (isTextEventChar(keychar, modifiers) && SDLActivity.isSDLTextInputActive()) {
                    SDLActivity.onNativeTextInput(String.valueOf(keychar));
                }
            } else {
                SDLActivity.onNativeKeyUp(androidKeycode);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isTextEventChar(char keychar, int modifiers) {
        if (Character.isISOControl(keychar)) return false;
        return (modifiers & LwjglGlfwKeycode.GLFW_MOD_CONTROL) == 0;
    }

    public static void sendChar(char keychar, int modifiers){
        nativeSendCharMods(keychar, modifiers);
        nativeSendChar(keychar);
        if (!SdlBridge.getSdlEnabled()) return;
        //输入法字符只能以 SDL 文本输入形式进入游戏，不能合成按键事件触发绑定
        if (isTextEventChar(keychar, modifiers) && SDLActivity.isSDLTextInputActive()) {
            SDLActivity.onNativeTextInput(String.valueOf(keychar));
        }
    }

    public static void sendKeyPress(int keyCode, int modifiers, boolean status) {
        sendKeyPress(keyCode, 0, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, int scancode, int modifiers, boolean status) {
        sendKeyPress(keyCode, '\u0000', scancode, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, char keyChar, int scancode, int modifiers, boolean status) {
        CallbackBridge.sendKeycode(keyCode, keyChar, scancode, modifiers, status);
    }

    public static void sendKeyPress(int keyCode) {
        sendKeyPress(keyCode, CallbackBridge.getCurrentMods(), true);
        sendKeyPress(keyCode, CallbackBridge.getCurrentMods(), false);
    }

    public static void sendMouseButton(int button, boolean status) {
        CallbackBridge.sendMouseKeycode(button, CallbackBridge.getCurrentMods(), status);
    }

    public static void sendMouseKeycode(int button, int modifiers, boolean isDown) {
        if (button == LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT) {
            aimLeftButtonDown = isDown;
            if (!isDown) aimResetShaping();
        }
        // if (isGrabbing()) DEBUG_STRING.append("MouseGrabStrace: " + android.util.Log.getStackTraceString(new Throwable()) + "\n");
        nativeSendMouseButton(button, isDown ? 1 : 0, modifiers);
        // SDL 输入双路（按键状态累积后一次性上报，SDL 需要 MotionEvent.getButtonState()）
        if (!SdlBridge.getSdlEnabled()) return;
        int aKey = -1;
        switch (button) {
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT:
                aKey = MotionEvent.BUTTON_PRIMARY;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT:
                aKey = MotionEvent.BUTTON_SECONDARY;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE:
                aKey = MotionEvent.BUTTON_TERTIARY;
                break;
            // Yes, back and forward are flipped, for some reason it's just flipped on SDL, don't ask
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_5:
                aKey = MotionEvent.BUTTON_BACK;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_4:
                aKey = MotionEvent.BUTTON_FORWARD;
                break;
        }
        if (aKey != -1) {
            if (isDown) {
                sMouseButtonState |= aKey;
            } else {
                sMouseButtonState &= ~aKey;
            }
            SDLActivity.onNativeMouse(sMouseButtonState, isDown ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP, mouseX, mouseY, false);
        }
    }

    public static void sendMouseKeycode(int keycode) {
        sendMouseKeycode(keycode, CallbackBridge.getCurrentMods(), true);
        sendMouseKeycode(keycode, CallbackBridge.getCurrentMods(), false);
    }
    
    public static void sendScroll(double xoffset, double yoffset) {
        nativeSendScroll(xoffset, yoffset);
        // SDL 输入双路
        if (!SdlBridge.getSdlEnabled()) return;
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_SCROLL, (float) xoffset, (float) yoffset, false);
    }

    public static void sendUpdateWindowSize(int w, int h) {
        windowWidth = w;
        windowHeight = h;
        nativeSendScreenSize(w, h);
    }

    public static boolean isGrabbing() {
        // Avoid going through the JNI each time.
        return isGrabbing;
    }

    public static void resetInputState() {
        nativeResetInputState();
        if (SdlBridge.getSdlEnabled() && sMouseButtonState != 0) {
            SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, mouseX, mouseY, false);
        }
        deltaX = 0f;
        deltaY = 0f;
        sMouseButtonState = 0;
        aimLeftButtonDown = false;
        aimResetShaping();
        holdingAlt = false;
        holdingCapslock = false;
        holdingCtrl = false;
        holdingNumlock = false;
        holdingShift = false;
    }

    // Called from JRE side
    @SuppressWarnings("unused")
    @Keep
    public static @Nullable String accessAndroidClipboard(int type, String copy) {
        String result = null;
        switch (type) {
            case CLIPBOARD_COPY: {
                ClipboardManager clipboard = getClipboardManager();
                if (clipboard != null) {
                    ClipData clip = ClipData.newPlainText(BuildKeys.INSTANCE.getLAUNCHER_IDENTIFIER(), copy);
                    clipboard.setPrimaryClip(clip);
                }
                break;
            }
            case CLIPBOARD_PASTE: {
                ClipboardManager clipboard = getClipboardManager();
                if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClipDescription().hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)) {
                    result = clipboard.getPrimaryClip().getItemAt(0).getText().toString();
                } else {
                    result = "";
                }
                break;
            }
            case CLIPBOARD_OPEN:
                ZLNativeInvoker.openLink(copy);
                break;
        }
        return result;
    }

    /**
     * On Android 8.x, the ClipboardManager constructor creates a Handler on the calling thread,
     * so obtaining the clipboard service from a looper-less thread (the game threads) throws
     * immediately. Build and cache the instance on the main thread once; afterwards calls from
     * any thread are safe, as they only post messages to the main looper.
     */
    private static @Nullable ClipboardManager getClipboardManager() {
        ClipboardManager clipboard = sClipboardManager;
        if (clipboard != null) return clipboard;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            clipboard = (ClipboardManager) ContextsKt.getGlobalContext().getSystemService(Context.CLIPBOARD_SERVICE);
            sClipboardManager = clipboard;
        } else {
            CountDownLatch latch = new CountDownLatch(1);
            MAIN_HANDLER.post(() -> {
                try {
                    sClipboardManager = (ClipboardManager) ContextsKt.getGlobalContext().getSystemService(Context.CLIPBOARD_SERVICE);
                } finally {
                    latch.countDown();
                }
            });
            try {
                latch.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            clipboard = sClipboardManager;
        }
        return clipboard;
    }

    public static int getCurrentMods() {
        int currMods = 0;
        if (holdingAlt) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_ALT;
        } if (holdingCapslock) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_CAPS_LOCK;
        } if (holdingCtrl) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_CONTROL;
        } if (holdingNumlock) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_NUM_LOCK;
        } if (holdingShift) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_SHIFT;
        }
        return currMods;
    }

    public static void setModifiers(int keyCode, boolean isDown){
        switch (keyCode){
            case LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT:
                CallbackBridge.holdingShift = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL:
                CallbackBridge.holdingCtrl = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT:
                CallbackBridge.holdingAlt = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_CAPS_LOCK:
                CallbackBridge.holdingCapslock = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_NUM_LOCK:
                CallbackBridge.holdingNumlock = isDown;
        }
    }

    public static void setDirectGamepadEnableHandler(@Nullable DirectGamepadEnableHandler handler) {
        sDirectGamepadEnableHandler = new WeakReference<>(handler);
    }

    public static void clearSdlBridgeState() {
        sGamepadDirectInput = false;
        sDirectGamepadEnableHandler = null;
        sMouseButtonState = 0;
        aimLeftButtonDown = false;
        aimResetShaping();
        deltaX = 0f;
        deltaY = 0f;
    }

    //Called from JRE side
    @SuppressWarnings("unused")
    @Keep
    private static void onDirectInputEnable() {
        LoggerBridge.append("ZalithLauncher: Direct gamepad input enabled");
        sGamepadDirectInput = true;
        DirectGamepadEnableHandler enableHandler =
                sDirectGamepadEnableHandler == null ? null : sDirectGamepadEnableHandler.get();
        if (enableHandler != null) {
            enableHandler.onDirectGamepadEnabled();
        }
    }

    //Called from JRE side
    @SuppressWarnings("unused")
    @Keep
    private static void onGrabStateChanged(final boolean grabbing) {
        System.out.println("Grab callback received: " + grabbing);
        isGrabbing = grabbing;
        deltaX = 0f;
        deltaY = 0f;
        postFrameCallbackDelayed((time) -> {
            // If the grab re-changed, skip notify process
            if(isGrabbing != grabbing) return;

            System.out.println("Grab changed : " + grabbing);
            synchronized (grabListener) {
                grabListener.accept(isGrabbing);
            }

        }, 16);
    }

    //Called from JRE side
    @SuppressWarnings("unused")
    @Keep
    private static void onCursorShapeChanged(final int shape) {
        cursorShape = shape;
        postFrameCallbackDelayed((time) -> {
            if (cursorShape != shape) return;

            synchronized (cursorShapeListener) {
                CursorShape shape1;
                switch (cursorShape) {
                    // IBeam
                    case GLFW_IBEAM_CURSOR:
                        shape1 = CursorShape.IBeam;
                        break;
                    // Hand
                    case GLFW_HAND_CURSOR:
                        shape1 = CursorShape.Hand;
                        break;
                    // Cross Hair
                    case GLFW_CROSSHAIR_CURSOR:
                        shape1 = CursorShape.CrossHair;
                        break;
                    // Resize NS
                    case GLFW_RESIZE_NS_CURSOR:
                        shape1 = CursorShape.ResizeNS;
                        break;
                    // Resize EW
                    case GLFW_RESIZE_EW_CURSOR:
                        shape1 = CursorShape.ResizeEW;
                        break;
                    // Resize All
                    case GLFW_RESIZE_ALL_CURSOR:
                        shape1 = CursorShape.ResizeAll;
                        break;
                    // Not Allowed
                    case GLFW_NOT_ALLOWED_CURSOR:
                        shape1 = CursorShape.NotAllowed;
                        break;
                    // Arrow
                    case GLFW_ARROW_CURSOR:
                    default:
                        shape1 = CursorShape.Arrow;
                }

                cursorShapeListener.accept(shape1);
            }
        }, 16);
    }

    private static GraphicOutputListener sGraphicOutputListener;
    public static void setGraphicOutputListener(GraphicOutputListener listener) {
        sGraphicOutputListener = listener;
    }

    //Called from JRE side
    @SuppressWarnings("unused")
    @Keep
    private static void onGraphicOutput() {
        if (sGraphicOutputListener != null) {
            sGraphicOutputListener.onGraphicOutput();
        }
    }

    @Keep @CriticalNative public static native void nativeSetUseInputStackQueue(boolean useInputStackQueue);

    @Keep @CriticalNative private static native boolean nativeSendChar(char codepoint);
    // GLFW: GLFWCharModsCallback deprecated, but is Minecraft still use?
    @Keep @CriticalNative private static native boolean nativeSendCharMods(char codepoint, int mods);
    @Keep @CriticalNative private static native void nativeSendKey(int key, int scancode, int action, int mods);
    // private static native void nativeSendCursorEnter(int entered);
    @Keep @CriticalNative private static native void nativeSendCursorPos(float x, float y);
    @Keep @CriticalNative private static native void nativeSendMouseButton(int button, int action, int mods);
    @Keep @CriticalNative private static native void nativeResetInputState();
    @Keep @CriticalNative private static native void nativeSendScroll(double xoffset, double yoffset);
    @Keep @CriticalNative private static native void nativeSendScreenSize(int width, int height);
    @Keep public static native void nativeSetWindowAttrib(int attrib, int value);
    @Keep public static native void nativeSetGrabbing(boolean grab);
    @Keep public static native int getCurrentFps();

    private static native ByteBuffer nativeCreateGamepadButtonBuffer();
    private static native ByteBuffer nativeCreateGamepadAxisBuffer();

    static {
        NativeLibraryLoader.loadPojavLib();
        sGamepadButtonBuffer = nativeCreateGamepadButtonBuffer();
        sGamepadAxisBuffer = nativeCreateGamepadAxisBuffer().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
    }
}

