// Xoyo Adaptive CPU Scheduler (XACS) - public C ABI.
//
// Frame hooks are called from the present paths inside libpojavexec / libexithook
// (see egl_bridge.c pojavSwapBuffers(), sdl_hook.c proxyEglSwapBuffers() and the
// Vulkan VK_updateFps entry). They run on the Minecraft render thread and must stay
// allocation-free and lock-free. All heavy work happens on the XACS control thread.
#pragma once

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Called right before the real present (eglSwapBuffers / bridge swap) on the
// render thread. Computes the completed work window of the previous frame and,
// when an ADPF session is active, reports its elapsed duration.
void xoyo_perf_on_swap_before(void);

// Called right after the present call returns on the render thread.
void xoyo_perf_on_swap_after(void);

// Frame-boundary marker for the pure-Vulkan path, where presentation happens
// inside the Vulkan loader and no CPU work window around present is observable.
// Records frame intervals only; never reports ADPF work durations.
void xoyo_perf_on_frame_boundary(void);

// Lifecycle. init is idempotent; shutdown is idempotent. Return 0 on success.
int xoyo_perf_init(int enabled, int affinityExperimental, int debugLog);
void xoyo_perf_shutdown(void);

// Pause/resume for game background/foreground transitions.
void xoyo_perf_set_paused(int paused);

// Thermal status from android.os.PowerManager (THERMAL_STATUS_*), or -1 when the
// thermal API is unavailable/unknown. Intermediate values are clamped.
void xoyo_perf_set_thermal_status(int32_t status);

// Scheduler state ordinal (mirrors SchedulerState in AdaptiveScheduler.h).
int32_t xoyo_perf_get_state(void);

// Fills up to maxOut floats with statistics of the current observation window:
// [0] avgFps [1] median interval ms [2] p95 interval ms [3] p99 interval ms
// [4] 1% low FPS [5] avg work elapsed ms [6] avg work CPU ms [7] sample count
// [8] stutter count (>50ms intervals) [9] scheduler state ordinal
// Returns the number of values written (0 when unavailable).
int xoyo_perf_get_frame_stats(float* out, int maxOut);

// Affinity policy selection (0 AUTO, 1 BALANCED, 2 PERFORMANCE, 3 THERMAL_AWARE).
// Out-of-range values clamp to AUTO. Safe to call at any time; takes effect on
// the next control-tick decision. An already-applied trial is never torn down
// from here: it completes its normal evaluation/rollback cycle.
void xoyo_perf_set_affinity_policy(int32_t policy);
int32_t xoyo_perf_get_affinity_policy(void);

// Lifecycle state ordinal:
// 0 UNINITIALIZED, 1 INITIALIZING, 2 TOPOLOGY_DETECTION (transient internal:
// topology is probed inside the first control tick), 3 READY, 4 MONITORING,
// 5 ADPF_SESSION_ACTIVE, 6 AFFINITY_TRIAL, 7 THERMAL_RECOVERY, 8 PAUSED,
// 9 SHUTTING_DOWN, 10 STOPPED, 11 ERROR (control thread failed to start).
int32_t xoyo_perf_get_lifecycle_state(void);

// Effective (hysteresis-filtered) thermal status: -1 unknown, 0..6 mirroring
// PowerManager THERMAL_STATUS_*. Lock-free; safe from any thread (used by XLPE
// for its ADAPTIVE policy and safety clamps).
int32_t xoyo_perf_get_thermal_status(void);

// Writes one summary line with the current frame statistics to logcat
// (tag "XoyoPerfStats") for on-device benchmarking. Sorting happens on the
// caller thread: call only from pause/shutdown/settings paths, never per-frame.
void xoyo_perf_dump_stats(void);

#ifdef __cplusplus
}
#endif
