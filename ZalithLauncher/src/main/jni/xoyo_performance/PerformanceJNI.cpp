// JNI entry points for com.movtery.zalithlauncher.bridge.XoyoPerformanceNative.
// Named exports (Java_...) are used on purpose: libpojavexec already exposes its
// JNI surface this way (e.g. Java_org_lwjgl_glfw_CallbackBridge_getCurrentFps),
// and R8 keep rules for the Kotlin class are declared in proguard-rules.pro.
#include <jni.h>

#include "XoyoPerformance.h"

extern "C" {

JNIEXPORT jint JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeInit(
        JNIEnv* env, jclass clazz, jboolean enabled, jboolean affinityExperimental,
        jboolean debugLog) {
    (void)env;
    (void)clazz;
    return xoyo_perf_init(enabled ? 1 : 0, affinityExperimental ? 1 : 0, debugLog ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeShutdown(
        JNIEnv* env, jclass clazz) {
    (void)env;
    (void)clazz;
    xoyo_perf_shutdown();
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeSetPaused(
        JNIEnv* env, jclass clazz, jboolean paused) {
    (void)env;
    (void)clazz;
    xoyo_perf_set_paused(paused ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeSetThermalStatus(
        JNIEnv* env, jclass clazz, jint status) {
    (void)env;
    (void)clazz;
    xoyo_perf_set_thermal_status(static_cast<int32_t>(status));
}

JNIEXPORT jint JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeGetState(
        JNIEnv* env, jclass clazz) {
    (void)env;
    (void)clazz;
    return xoyo_perf_get_state();
}

JNIEXPORT jint JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeGetFrameStats(
        JNIEnv* env, jclass clazz, jfloatArray out) {
    (void)clazz;
    if (out == nullptr) return 0;
    float buf[10];
    jint written = xoyo_perf_get_frame_stats(buf, 10);
    if (written <= 0) return 0;
    jsize length = env->GetArrayLength(out);
    if (length < written) written = length;
    if (written > 0) {
        env->SetFloatArrayRegion(out, 0, written, buf);
    }
    return written;
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeSetAffinityPolicy(
        JNIEnv* env, jclass clazz, jint policy) {
    (void)env;
    (void)clazz;
    xoyo_perf_set_affinity_policy(static_cast<int32_t>(policy));
}

JNIEXPORT jint JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeGetLifecycleState(
        JNIEnv* env, jclass clazz) {
    (void)env;
    (void)clazz;
    return xoyo_perf_get_lifecycle_state();
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_XoyoPerformanceNative_nativeDumpStats(
        JNIEnv* env, jclass clazz) {
    (void)env;
    (void)clazz;
    xoyo_perf_dump_stats();
}

}  // extern "C"
