# XACS Benchmark & Verification Guide

Status convention: results are only claimed after being measured. Items not
yet measured on a physical device are marked **NOT TESTED**.

## 1. Host unit tests (pure logic)

The platform-independent logic (topology parsing/building, frame statistics,
frame monitor ring buffer, thermal hysteresis, scheduler state machine,
improvement gate, affinity mask helpers, thread-registry parsing) is covered
by `ZalithLauncher/src/main/jni/xoyo_performance/tests/xacs_host_tests.cpp`.

Build and run from the repository root (needs only a C++17 compiler):

```bash
g++ -std=c++17 -O1 -I ZalithLauncher/src/main/jni/xoyo_performance \
    ZalithLauncher/src/main/jni/xoyo_performance/FrameStatistics.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/FrameMonitor.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/ThreadRegistry.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/CpuTopology.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/CpuAffinity.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/ThermalMonitor.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/AdaptiveScheduler.cpp \
    ZalithLauncher/src/main/jni/xoyo_performance/tests/xacs_host_tests.cpp \
    -pthread -o /tmp/xacs_host_tests && /tmp/xacs_host_tests
```

Recorded result (sandbox, g++ 12): **121 passed, 0 failed** — covering CPU-list
parsing (ranges, non-contiguous IDs, clamping), homogeneous/1+3+4/frequency-only/
offline-CPU topology builds, `/proc` start-time parsing, thermal hysteresis,
statistics (avg FPS, percentiles, 1% low, stutters), monitor work-window
accounting, and every scheduler transition including rollback paths.

The three Android-only translation units (`XoyoPerformance.cpp`,
`PerformanceHint.cpp`, `PerformanceJNI.cpp`) additionally pass
`g++ -fsyntax-only -Wall -Wextra` against minimal JNI/android-log stubs.
Full NDK compilation happens in CI (ndk-build); see §4.

## 2. On-device verification procedure (NOT TESTED yet)

Use one fixed world/save, one graphics configuration, one device, plugged in
or at a fixed battery level, screen brightness fixed, background apps closed.

### A/B protocol

1. **Baseline run (XNPE off):** Settings → Xoyo Native Performance Engine **off**.
   Launch the world, use the heaviest stable viewpoint/scene for ≥2 minutes
   (include chunk loading/terrain generation and entity-heavy areas).
2. **XNPE run:** Toggle **on**. On API 31+ this exercises monitoring +
   ADPF (affinity experimental-off); on API 29-30 (Android 10, LEGACY
   backend) it exercises monitoring + gated affinity trials. Repeat the
   identical scene/route twice;
   discard the first 30 s of each run (warmup + baseline windows).
3. **Affinity trial (only if enabled in a test build):** repeat with
   `affinityExperimental = true`. XACS itself decides whether the trial is
   kept (`evaluationImproved` gate) — record what it decided from logcat.

### Metrics to record

From the in-game FPS overlay history and/or logcat tag `XACS` (state
transitions are logged at INFO; enable the debug flag for per-tick detail),
plus the native stats array (`nativeGetFrameStats`):

- avg FPS, median / p95 / p99 frame ms, 1% low FPS, stutter count (>50 ms),
- average work-elapsed ms (ADPF-reported duration signal),
- scheduler state reached (`Optimized` vs `RegressionRecovery` rollbacks),
- device thermal status during the run (logcat / `dumpsys thermalservice`),
- battery temperature before/after (sustained-load sanity).

### Acceptance thresholds (same gates XACS uses internally)

A configuration is only kept if, versus baseline: p95 not worse than +2%,
p99 not worse than +5%, avg FPS not below −2%, 1% low not below −3%, **and**
at least one metric clearly improves. Anything else ⇒ XACS rolls back by
design; report it as “no benefit proven”, not as a gain.

### Devices/backends to cover

- One heterogeneous device (e.g. 1+3+4) and one homogeneous device.
- Each present path: legacy GLFW + GL4ES, legacy GLFW + VK_ZINK, SDL+EGL,
  pure Vulkan (statistics-only expectations), VirGL if available.
- One API 26–28 device (ADPF unavailable ⇒ monitoring-only expected),
  one API 29–30 (thermal listener, no ADPF), one API 31+ (full ADPF).

## 3. Regression checks

- Launch/exit the game 5× consecutively: no hang, no leftover CPU pinning
  (next launch must start from `WaitingForRenderThread`).
- Pause/resume (Home button) mid-game and after >1 min: state returns via
  `Paused → WaitingForRenderThread → Warmup`, no stale affinity.
- Force thermal stress (long session): affinity (if trial-enabled) must be
  restored at SEVERE; ADPF session closed at CRITICAL+.
- Rotate/recreate `VMActivity`: init/shutdown are idempotent; no duplicate
  control threads (log check).

## 4. Build verification

- CI ndk-build of `libpojavexec.so` including all `xoyo_performance/*.cpp`
  sources (Android.mk) — **required before any performance claim**.
- Debug APK install + `adb shell pidof` / logcat smoke test per §2–3.
- `strings.xml` resource compilation (EN + VI) via the normal Gradle build.

## 5. Honest status

| Item | Status |
|---|---|
| Pure-logic host tests | PASS (109/109, sandbox g++) |
| Android-only TUs syntax check | PASS (host stubs) |
| NDK build via CI | NOT TESTED in sandbox (no NDK); pending CI run |
| On-device ADPF benefit | NOT TESTED — no FPS gain is claimed |
| On-device affinity benefit | NOT TESTED — legacy trials gated; modern experimental-off |
| Pure-Vulkan work reporting | UNSUPPORTED by design (no work window at present) |

## Addendum — combined XACS/XLPE benchmark matrix (2026-12)

Acceptance protocol for the affinity/swap policies. **Not run on a real
device yet — no numbers are claimed anywhere.** Fill in from device runs
only; do not copy values between devices.

| Case | XACS CPU policy | XLPE swap policy | Notes |
|---|---|---|---|
| A | OFF (Xoyo Native Performance Engine off) | DEFAULT | baseline |
| B | AUTO | DEFAULT | current default behavior |
| C | PERFORMANCE | DEFAULT | affinity trials on modern backend |
| D | OFF | LOW_LATENCY | swap policy alone |
| E | AUTO | LOW_LATENCY | combined |
| F | AUTO | ADAPTIVE | thermal-adaptive cap |

Per case (identical MC version, renderer, resolution, render distance,
mods, JVM args, scene, route and duration; >= 3 min after warmup; run per
renderer where available: GL4ES / VK_ZINK / VirGL / Vulkan):

- avg FPS, 1% low FPS, avg frame time, frame-time variance, stutter count
  from the `[XNPE-BENCH]` logcat line (tag `XoyoPerfStats`; dumped
  automatically on game shutdown, live via
  `XoyoPerformanceManager.dumpStats()`);
- thermal status and battery drain only where the device reports them
  reliably.

Prioritize frame-time stability and 1% low over peak FPS. A policy only
"wins" under the scheduler's own evidence rule (no material p95/p99
regression plus a clear improvement in at least one metric); otherwise
keep DEFAULT/AUTO. Rollback behavior (affinity restore, ADPF close) is
the expected outcome for losing configurations, not a failure.
