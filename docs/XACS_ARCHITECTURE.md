# XACS Architecture — Xoyo Adaptive CPU Scheduler

XACS is a native, measurement-driven CPU scheduling layer for Minecraft Java
Edition inside Xoyo Launcher. It combines Android Performance Hint (ADPF)
work-duration reporting, runtime frame-time statistics, CPU topology
detection, thermal awareness and — only under strict evidence gates —
experimental CPU affinity for the Minecraft render thread. Every mechanism
fails safe: when evidence is missing or performance regresses, XACS rolls
back to the stock Android scheduler behaviour.

## Design principles

1. **Stability first.** XACS never changes JVM arguments, RAM allocation,
   graphics settings, mods, or the Minecraft installation. It only observes
   frame timing and suggests CPU placement/work hints to the OS.
2. **ADPF is the primary mechanism where available.** Android's scheduler
   (EAS) already knows the hardware; XACS feeds it honest CPU work
   durations. Affinity is supplementary: on the MODERN backend (ADPF
   present) it stays experimental-off in Kotlin
   (`affinityExperimental = false`); on the LEGACY backend (ADPF
   unavailable, e.g. Android 10) gated affinity trials are the only
   active scheduling mechanism and run under the same evidence gates
   (work window, High-confidence heterogeneous topology, thermal,
   baseline + regression rollback). See XNPE_ARCHITECTURE.md.
3. **No fake measurements.** Swap-to-swap time is *never* reported to ADPF as
   work duration: it can include GPU wait, VSync, FPS-limiter sleeps and
   blocking presentation. On the pure-Vulkan path no trustworthy CPU work
   window exists around present, so XACS records frame intervals for
   statistics only and does not report work durations there.
4. **No render-thread cost.** The present-path hooks do two clock reads and
   one ring-buffer store. No allocation, no locking, no logging, no sysfs or
   `/proc` access on the render thread. All analysis runs on a 1 Hz native
   control thread.
5. **Rollback by default.** Affinity is applied only after warmup + baseline
   evidence, evaluated against that baseline, and automatically restored if
   the trial regresses, the thread identity changes, thermals worsen, or the
   game pauses/exits.

## Component map

All native code lives in `ZalithLauncher/src/main/jni/xoyo_performance/` and
is compiled into the existing `libpojavexec.so` (already loaded for every game
launch), so no new native library or permission is introduced.

| File | Responsibility |
|---|---|
| `XoyoPerformance.h` | Public C ABI consumed by the present-path hooks. |
| `XoyoPerformance.cpp` | Facade: control thread, policy application (ADPF session, affinity, rollback, cooldown/failure bookkeeping), identity-change handling, lifecycle exports. |
| `PerformanceJNI.cpp` | Named JNI exports for `XoyoPerformanceNative.kt`. |
| `FrameMonitor.{h,cpp}` | Lock-free SPSC ring buffer (8192 preallocated samples) fed by the present hooks; consumer-side snapshots for the control thread. |
| `FrameStatistics.{h,cpp}` | Pure statistics: avg FPS from total time, median/p95/p99 (interpolated), 1% low, stutter count (>50 ms), sane-sample filtering. |
| `ThreadRegistry.{h,cpp}` | Render-thread identity: Linux TID + `/proc/<pid>/task/<tid>/stat` field-22 start time + generation counter (detects replacement and TID reuse). |
| `CpuTopology.{h,cpp}` | Sysfs topology builder (`cpu_capacity` → max-freq fallback → online/possible lists → affinity-mask fallback), cluster grouping, confidence levels, performance-mask computation. |
| `CpuAffinity.{h,cpp}` | Safe `sched_setaffinity` by explicit TID: original mask saved once, applied mask sanitized to a subset of the original, read-back verification, restore on exit/identity change. |
| `PerformanceHint.{h,cpp}` | ADPF wrapper: `dlopen("libandroid.so")` + `dlsym` (no hard link to API-31 symbols, `minSdk` stays 26), serialized session create/close, refcount-guarded `reportWork` from the render thread. |
| `ThermalMonitor.{h,cpp}` | Maps `PowerManager.THERMAL_STATUS_*` ordinals to levels with 10 s improvement hysteresis; gates affinity (NONE/LIGHT only) and ADPF (up to SEVERE). |
| `AdaptiveScheduler.{h,cpp}` | Pure state machine (`decideScheduler`) plus the improvement evidence gate (`evaluationImproved`). Host-testable without Android. |
| `tests/xacs_host_tests.cpp` | Host unit tests for the pure logic (build/run instructions in the file header). |

Kotlin side:

| File | Responsibility |
|---|---|
| `bridge/XoyoPerformanceNative.kt` | JNI declarations (`@Keep`, named exports, proguard keep rules). |
| `bridge/XoyoPerformanceManager.kt` | Lifecycle owner: loads `libpojavexec`, calls `nativeInit` when the user setting is on, registers the `PowerManager` thermal listener (API 29+), maps `VMActivity` pause/resume/destroy to native calls. |
| `setting/LauncherSettings.kt` | `xoyoAdaptivePerformance` toggle (default on). |
| `ui/screens/content/settings/LauncherSettingsScreen.kt` | Settings switch with EN/VI strings. |

## Frame-work measurement semantics

For each presented frame N the monitor records:

- `intervalNs` — time between successive present boundaries (frame pacing).
- `workElapsedNs` — wall time from `afterSwap(N-1)` to `beforeSwap(N)`: the
  CPU-side work window, **excluding** the previous blocking present.
- `workCpuNs` — render-thread CPU busy time over the same window. This is
  the value reported to ADPF: the wall-clock window can contain FPS-limiter
  sleeps and mid-frame GPU stalls, which are not CPU work.
- `swapBlockNs` — how long the previous present call blocked (GPU/VSync wait);
  reported separately and **never** merged into work duration.

Only `workCpuNs` (positive, clamped to ≤250 ms, sanity-filtered) is reported
to ADPF; `workElapsedNs` feeds statistics only. Samples with unknown work
(pure-Vulkan boundary path) contribute to interval statistics only, and that
path — having no work window and an unverified TID — never creates an ADPF
session or applies affinity (`workWindowObserved` gate). An ADPF session is
also dropped when its observe window shows no proven benefit over the
pre-policy baseline (same evidence gate as the affinity trial).

## Present-path hook points (no behaviour change when XACS is off)

| Path | Hook location | Work window available? |
|---|---|---|
| Legacy GLFW, GL4ES / VK_ZINK | `pojavSwapBuffers()` around `br_swap_buffers()` in `egl_bridge.c` | Yes |
| Legacy GLFW, VirGL | `pojavSwapBuffers()` around `virglSwapBuffers()` in `egl_bridge.c` | Yes |
| SDL + EGL proxy | `proxyEglSwapBuffers()` around the original `eglSwapBuffers` in `sdl_hook.c` | Yes |
| Pure Vulkan | `VK_updateFps()` in `egl_bridge.c` → `xoyo_perf_on_frame_boundary()` | No — interval statistics only |

When XACS is disabled or uninitialized the hooks are a single atomic-flag
check and return immediately.

## Scheduler state machine

States: `Disabled`, `Initializing`, `WaitingForRenderThread`, `Warmup`,
`BaselineMonitoring`, `AdpfActive`, `AffinityEvaluation`, `Optimized`,
`ThermalRecovery`, `RegressionRecovery`, `Paused`, `Shutdown`.

Typical flow:

```
WaitingForRenderThread ──render TID──▶ Warmup (20 s, ≥200 samples)
Warmup ──▶ BaselineMonitoring (30 s, ≥600 samples)
BaselineMonitoring ──ADPF available──▶ AdpfActive (session + work reports)
BaselineMonitoring ──no ADPF, no affinity──▶ Optimized (monitoring only)
AdpfActive ──eligible──▶ AffinityEvaluation (apply perfMask, observe 30 s, ≥600 samples)
AffinityEvaluation ──improved──▶ Optimized (keep)
AffinityEvaluation ──regressed/failed──▶ RegressionRecovery (restore mask, 60 s cooldown, failure++)
AdpfActive/Optimized ──thermal SEVERE+──▶ ThermalRecovery (restore affinity; close ADPF at CRITICAL+)
ThermalRecovery ──cooled──▶ AdpfActive (recreate session) 
any ──pause──▶ Paused (restore affinity, close ADPF, keep monitors reset)
any ──shutdown──▶ Shutdown (restore affinity, close ADPF, stop control thread)
```

Affinity eligibility (all required): experimental flag on, topology
confidence **High**, heterogeneous topology, thermal NONE/LIGHT, fewer than
2 previous affinity failures, cooldown expired.

Improvement gate (`evaluationImproved`): phase must have ≥600 samples and
show **no material regression** (p95 ≤ +2%, p99 ≤ +5%, avg FPS ≥ −2%,
1% low ≥ −3%) **and** a clear improvement in at least one metric. Otherwise
XACS rolls back. Insufficient samples never count as improvement.

## Thread identity

The render thread is identified by Linux TID plus the start-time field from
`/proc/self/task/<tid>/stat` (parsed after the closing `)` of `comm`) and a
monotonic generation counter. Any change closes the ADPF session, resets
affinity state (restoring the original mask of the *old* thread first), and
returns the scheduler to `Warmup`. Java thread IDs and `pthread_t` are never
used.

## CPU topology

No chipset or cluster shape is hardcoded. Grouping uses `cpu_capacity`
values when at least half of the online CPUs report them (confidence High
only when all online CPUs report), otherwise `cpuinfo_max_freq`, otherwise a
single cluster. Offline CPUs, non-contiguous IDs and restricted affinity
masks are handled by construction (all masks are intersected with
online ∩ allowed). `scaling_cur_freq` is never used. The performance mask
contains clusters at ≥72% of the top cluster key.

## Thermal handling

Kotlin forwards `PowerManager` thermal status (API 29+; `UNKNOWN` below that
or when unavailable). Worsening applies immediately; improvement requires a
10 s continuous better status. Affinity is allowed only at NONE/LIGHT; ADPF
reporting continues up to SEVERE (the framework throttles anyway) and is
suspended at CRITICAL/EMERGENCY/SHUTDOWN. XACS never attempts to defeat
thermal throttling.

## Lifecycle

- `VMActivity.onCreate` → `XoyoPerformanceManager.init` (no-op if the user
  setting is off).
- `VMActivity.onResume/onPause` → native pause/resume (affinity restored and
  ADPF closed on pause; identity re-verified on resume).
- `VMActivity.onDestroy` → `nativeShutdown`: affinity restored, ADPF closed,
  control thread joined.
- Process death needs no cleanup: affinity is per-thread and dies with it.

## What XACS deliberately does not do

No JVM flags/GC/RAM changes, no `options.txt` edits, no renderer/resolution/
render-distance/FPS-limit changes, no mod requirements, no root/Shizuku/ADB,
no custom kernel, no hidden APIs, no `SCHED_FIFO`/`SCHED_RR`, no sysfs
writes, no pinning of all threads, no hardcoded CPU IDs, no fake FPS.

## Addendum — affinity policies & lifecycle (2026-12)

- `XacsAffinityPolicy` (Kotlin setting) maps to native `AffinityPolicy`:
  AUTO (default; behavior unchanged), BALANCED (never affinity),
  PERFORMANCE (evidence-gated trials also on the MODERN backend),
  THERMAL_AWARE (trials only at thermal NONE; ADPF session dropped at
  SEVERE). The legacy `affinityExperimental` flag now only feeds AUTO.
- `xoyo_perf_get_lifecycle_state()` exposes UNINITIALIZED / INITIALIZING /
  READY / MONITORING / ADPF_SESSION_ACTIVE / AFFINITY_TRIAL /
  THERMAL_RECOVERY / PAUSED / SHUTTING_DOWN / STOPPED / ERROR
  (TOPOLOGY_DETECTION exists as an ordinal but is transient inside the
  first control tick).
- `xoyo_perf_dump_stats()` emits one `[XNPE-BENCH]` logcat line (tag
  `XoyoPerfStats`) for the benchmark matrix in XACS_BENCHMARK.md.
- Present hooks gained a re-entrancy guard: the SDL `eglSwapBuffers`
  proxy wrapping the same physical present as `pojavSwapBuffers` no
  longer double-counts frames.
- Host tests: 140 checks (scheduler policies + XLPE decisions included),
  built with the g++ line documented in `xacs_host_tests.cpp`. CI does
  not run them; run manually before changing decision logic.
