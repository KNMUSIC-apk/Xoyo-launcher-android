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

#ifdef __cplusplus
}
#endif
