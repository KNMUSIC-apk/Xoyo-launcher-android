// XLPE swap-interval policy: see xlpe_policy.h for the policy semantics.
//
// Applies the decided interval through the mechanism the active renderer
// already uses: br_swap_interval for GL4ES (eglSwapInterval) and the
// OSMesa-bridge Zink path (ANativeWindow), virglSwapInterval for VirGL, plus
// the raw ANativeWindow setter on window-ready events (producer state resets
// with a new window). The pure-Vulkan renderer is never touched.
#include "xlpe_policy.h"

#include <stdlib.h>
#include <string.h>

#include <android/log.h>

#include <environ/environ.h>
#include "renderer_config.h"
#include "virgl_bridge.h"

// Defined by bridge_tbl.h, which is included only by egl_bridge.c (it defines
// the bridge-table function pointers). Declaring the extern here avoids
// pulling those definitions into a second translation unit (-fno-common).
extern void (*br_swap_interval)(int swapInterval);

// Raw ANativeWindow setter (swap_interval_no_egl.c): applies the interval
// exactly as given, after magic/version checks.
extern void setNativeWindowSwapIntervalRaw(struct ANativeWindow* nativeWindow, int swapInterval);

// XACS effective (hysteresis-filtered) thermal status: -1 unknown, 0..6.
// Same library (libpojavexec); lock-free snapshot.
extern int32_t xoyo_perf_get_thermal_status(void);

#define XLPE_TAG "XLPE"

// Lock-free cell access: writers are the game thread (swap requests) and the
// init/UI threads (window events); readers are the same set. Rare events, so
// relaxed atomics via GCC builtins are plenty and keep this dependency-free.
static int32_t g_policy = XLPE_POLICY_DEFAULT;
static int32_t g_vsyncInZinkEnv = 0;
static int32_t g_gameInterval = -1;    // last interval requested by the game
static int32_t g_appliedInterval = -1; // last interval actually applied

static int32_t xlpe_load(const int32_t* cell) {
    return __atomic_load_n(cell, __ATOMIC_ACQUIRE);
}

static void xlpe_store(int32_t* cell, int32_t value) {
    __atomic_store_n(cell, value, __ATOMIC_RELEASE);
}

static int32_t xlpe_legacy_async_force(void) {
    // All VK_ZINK variants use the OSMesa bridge table, whose legacy setter
    // forces interval 0 while POJAV_VSYNC_IN_ZINK is unset. DEFAULT policy
    // preserves that; explicit policies override it.
    return (pojav_environ != NULL && pojav_environ->config_renderer == RENDERER_VK_ZINK) ? 1 : 0;
}

static int32_t xlpe_is_vulkan(void) {
    return pojav_environ != NULL && pojav_environ->config_renderer == RENDERER_VULKAN;
}

static int32_t xlpe_current_desired(void) {
    return xlpe_compute_desired(xlpe_load(&g_policy), xlpe_load(&g_vsyncInZinkEnv),
                                xlpe_legacy_async_force(), xlpe_load(&g_gameInterval),
                                xoyo_perf_get_thermal_status());
}

static void xlpe_apply_via_renderer(int32_t desired) {
    if (pojav_environ == NULL) return;
    switch (pojav_environ->config_renderer) {
        case RENDERER_GL4ES:
        case RENDERER_VK_ZINK:
            if (br_swap_interval != NULL) br_swap_interval(desired);
            break;
        case RENDERER_VIRGL:
            virglSwapInterval(desired);
            break;
        case RENDERER_VULKAN:
        default:
            break;  // never force an EGL/native-window policy here
    }
}

static void xlpe_apply(int32_t desired, struct ANativeWindow* window) {
    if (desired < 0 || xlpe_is_vulkan()) return;
    xlpe_apply_via_renderer(desired);
    // Window-ready events also pin the producer mode of the (possibly new)
    // native window itself; this is the mechanism the legacy code used at
    // init/recreation time for every non-Vulkan renderer.
    if (window != NULL) setNativeWindowSwapIntervalRaw(window, desired);
    xlpe_store(&g_appliedInterval, desired);
}

void xlpe_init(void) {
    int32_t policy = XLPE_POLICY_DEFAULT;
    const char* requested = getenv("XOYO_SWAP_POLICY");
    if (requested != NULL) {
        if (strcmp(requested, "low_latency") == 0) {
            policy = XLPE_POLICY_LOW_LATENCY;
        } else if (strcmp(requested, "power_saving") == 0) {
            policy = XLPE_POLICY_POWER_SAVING;
        } else if (strcmp(requested, "adaptive") == 0) {
            policy = XLPE_POLICY_ADAPTIVE;
        }
    }
    xlpe_store(&g_policy, policy);
    xlpe_store(&g_vsyncInZinkEnv, getenv("POJAV_VSYNC_IN_ZINK") != NULL ? 1 : 0);
    xlpe_store(&g_gameInterval, -1);
    xlpe_store(&g_appliedInterval, -1);
    __android_log_print(ANDROID_LOG_INFO, XLPE_TAG,
                        "swap policy=%d vsyncInZinkEnv=%d",
                        policy, xlpe_load(&g_vsyncInZinkEnv));
}

void xlpe_on_terminate(void) {
    // No stale interval may leak into the next session's window setup.
    xlpe_store(&g_gameInterval, -1);
    xlpe_store(&g_appliedInterval, -1);
}

int32_t xlpe_current_policy(void) {
    return xlpe_load(&g_policy);
}

void xlpe_on_game_swap_interval(int32_t interval) {
    xlpe_store(&g_gameInterval, interval);
    if (xlpe_is_vulkan()) return;  // record only; never force Vulkan presents
    xlpe_apply(xlpe_current_desired(), NULL);
}

void xlpe_on_window_ready(struct ANativeWindow* window) {
    if (xlpe_is_vulkan()) return;
    xlpe_apply(xlpe_current_desired(), window);
}
