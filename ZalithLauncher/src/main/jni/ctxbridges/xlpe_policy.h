// XLPE swap-interval policy layer.
//
// Historically the swap interval was decided in scattered places: pojavInit
// forced ANativeWindow interval 0 unless POJAV_VSYNC_IN_ZINK was set, the
// OSMesa-bridge setter forced 0 again, pojavSwapInterval passed the game's
// request straight to eglSwapInterval, and window recreation re-applied a
// racy, never-cleared `lastSwapInterval`. This module centralizes the
// decision:
//
//   DEFAULT        Respect the game's requested interval, preserving the
//                  legacy semantics per path: on the OSMesa-bridge Zink path
//                  interval stays forced to 0 while POJAV_VSYNC_IN_ZINK is
//                  unset, and nothing is applied before the game's first
//                  request when the env IS set. GL4ES/VirGL always pass the
//                  game's interval through.
//   LOW_LATENCY    Force interval 0 (async producer mode) through the active
//                  renderer's own mechanism. Opt-in only: interval 0 does NOT
//                  guarantee higher FPS (CPU/GPU-bound scenes gain nothing
//                  and may tear). Safety clamp: interval 1 at SEVERE thermal.
//   POWER_SAVING   Force interval 1 (presents capped at the refresh rate).
//   ADAPTIVE       Respect the game's interval, but cap at 1 once the device
//                  reaches MODERATE thermal. Evaluated only at request/window
//                  events (never polled on the render thread).
//
// The pure-Vulkan renderer is never forced: window-client presentation
// settings are owned by the game/loader, so requests are only recorded.
//
// State is lock-free (atomics): the game thread writes the requested
// interval, the UI/init threads read it on window events. No allocation, no
// locks, no syscalls beyond the underlying interval call itself.
#ifndef POJAVLAUNCHER_XLPE_POLICY_H
#define POJAVLAUNCHER_XLPE_POLICY_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

struct ANativeWindow;

// Policy ids. Wire values mirror XlpeSwapPolicy.nativeId in Kotlin and the
// XOYO_SWAP_POLICY environment variable parsed by xlpe_init() ("low_latency",
// "power_saving", "adaptive"; absent/unknown = DEFAULT).
enum {
    XLPE_POLICY_DEFAULT = 0,
    XLPE_POLICY_LOW_LATENCY = 1,
    XLPE_POLICY_POWER_SAVING = 2,
    XLPE_POLICY_ADAPTIVE = 3
};

// Thermal status mirror (android.os.PowerManager THERMAL_STATUS_*; -1 unknown).
enum {
    XLPE_THERMAL_NONE = 0,
    XLPE_THERMAL_LIGHT = 1,
    XLPE_THERMAL_MODERATE = 2,
    XLPE_THERMAL_SEVERE = 3,
    XLPE_THERMAL_CRITICAL = 4
};

// Pure policy decision (host-unit-testable, no platform calls):
//   policy            one of XLPE_POLICY_*
//   vsyncInZinkEnv    POJAV_VSYNC_IN_ZINK present (legacy Zink vsync toggle)
//   legacyAsyncForce  true on the OSMesa-bridge Zink path, whose legacy code
//                     forces interval 0 while the env is unset
//   gameInterval      last interval requested by the game, -1 = none yet
//   thermalStatus     -1 unknown, 0..6
// Returns the desired swap interval, or -1 for "apply nothing (yet)".
static inline int32_t xlpe_compute_desired(int32_t policy, int32_t vsyncInZinkEnv,
                                           int32_t legacyAsyncForce,
                                           int32_t gameInterval, int32_t thermalStatus) {
    switch (policy) {
        case XLPE_POLICY_LOW_LATENCY:
            return thermalStatus >= XLPE_THERMAL_SEVERE ? 1 : 0;
        case XLPE_POLICY_POWER_SAVING:
            return 1;
        case XLPE_POLICY_ADAPTIVE:
            if (thermalStatus >= XLPE_THERMAL_MODERATE) return 1;
            if (gameInterval >= 0) return gameInterval;
            return vsyncInZinkEnv ? -1 : 0;
        case XLPE_POLICY_DEFAULT:
        default:
            if (gameInterval < 0) return vsyncInZinkEnv ? -1 : 0;
            if (legacyAsyncForce && !vsyncInZinkEnv) return 0;
            return gameInterval;
    }
}

// Desired interval before the game has issued any request.
static inline int32_t xlpe_compute_initial(int32_t policy, int32_t vsyncInZinkEnv,
                                           int32_t legacyAsyncForce) {
    return xlpe_compute_desired(policy, vsyncInZinkEnv, legacyAsyncForce, -1, -1);
}

int32_t xlpe_current_policy(void);

// Session lifecycle (called from egl_bridge.c).
void xlpe_init(void);         // parse XOYO_SWAP_POLICY + reset per-session state
void xlpe_on_terminate(void); // clear last-game/applied intervals (no stale state)

// Called when the game requests a swap interval (pojavSwapInterval, game
// thread). Stores the request atomically, then applies the policy decision
// through the active renderer's own mechanism. For the pure-Vulkan renderer
// the request is recorded only.
void xlpe_on_game_swap_interval(int32_t interval);

// Called once the first window is ready (pojavInit) and whenever the window
// is recreated (rotation/split-screen): re-applies the current desired
// interval so producer state does not silently reset to driver defaults.
// No-op for the pure-Vulkan renderer.
void xlpe_on_window_ready(struct ANativeWindow* window);

#ifdef __cplusplus
}
#endif

#endif  // POJAVLAUNCHER_XLPE_POLICY_H
