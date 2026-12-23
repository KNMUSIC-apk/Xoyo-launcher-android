# XNPE Architecture — Xoyo Native Performance Engine

XNPE is the unified native performance system of Xoyo Launcher. It never
changes JVM arguments, RAM, renderer/graphics settings, or Minecraft files;
it (a) removes verifiable launcher overhead (XLPE) and (b) optimizes how
Android schedules the remaining work (XACS), with automatic rollback
whenever a runtime policy cannot prove a benefit.

## Existing launcher architecture (audit baseline)

- **Processes**: `VMActivity` (game host) and the Minecraft JVM run
  in-process in the `:game` process. Launcher UI (home/settings) lives in
  the main process; the JVM is created in-process via the Pojav-style
  native launcher inside `libpojavexec.so`.
- **Native libraries**: `libpojavexec.so` (JNI_OnLoad caches JavaVMs,
  global class refs and static method IDs for the bridge), `libexithook.so`
  (SDL hooks, links `pojavexec`), `libpojavexec_awt.so`. LWJGL's native
  GLFW port is a **prebuilt binary** (its `pojavStartPumping/PumpEvents/
  StopPumping` callbacks target launcher-exported symbols in
  `libpojavexec`); it cannot be modified, so XLPE optimizes the
  launcher-owned side of the queue only.
- **Input pipeline**: Android UI thread → `CallbackBridge` CriticalNative
  sends (no `JNIEnv` in the hot path) → `sendData()` fixed 8000-entry
  preallocated ring in `environ` → render thread pumps via
  `pojavStartPumping/PumpEvents/StopPumping`. Cursor position is a
  last-value state coalesced to one callback per frame.
- **Present paths**: legacy GLFW (`pojavSwapBuffers` around
  `br_swap_buffers()`/`virglSwapBuffers()`), SDL EGL proxy
  (`proxyEglSwapBuffers`), pure Vulkan (`VK_updateFps` boundary only).

## Layers

### Layer A — XLPE (passive/structural, see XLPE_OPTIMIZATIONS.md)
JNI lookup caching (already in `JNI_OnLoad` /
`ensureGlfwNativeBridgeInitialized`), CriticalNative input sends,
preallocated lock-free queues, zero-allocation frame hooks, release-only
linker section GC for `pojavexec`. Structural items are not toggled per
FPS; they are benchmarked against a baseline APK built before the change.

### Layer B — XACS (active/adaptive, see XACS_ARCHITECTURE.md)
One control thread (1 Hz), one ADPF session at most, one thermal listener,
shared `FrameMonitor` ring (8192 samples). State machine:
`Waiting → Warmup → Baseline → {AdpfActive | AffinityEvaluation |
Optimized}` with thermal/regression recovery and full rollback.

## Capability-based backend selection (never by Android version alone)

Selection is by detected capability (`PerformanceHintManager::initialize()`
result), evaluated once:

- **MODERN backend** — ADPF usable (typically API 31+): baseline →
  ADPF session with honest CPU-time reports; affinity trial only with the
  experimental flag (currently off at the Kotlin layer). ADPF session is
  dropped if its observe window shows no proven benefit over baseline.
- **LEGACY backend** — ADPF unavailable (typically Android 10 / API 29–30):
  gated affinity trials are the only active scheduling mechanism. Entry
  requires: real swap-path work windows observed for the current render
  TID, High-confidence heterogeneous topology, thermal NONE/LIGHT,
  cooldown expired, failure budget remaining. Regression → restore
  original mask, 60 s cooldown, max 2 trials per session.

Failures are per-feature: missing ADPF disables ADPF only; missing
thermal feed (API <29) keeps affinity blocked (conservative `UNKNOWN`)
while monitoring continues. No feature retries in a loop and nothing
spams logs (one line per transition).

## Android 10 (API 29) behaviour — the priority legacy target

| Capability | Android 10 behaviour |
|---|---|
| XLPE structural optimizations | Active (same binary, all API levels) |
| Frame monitoring/statistics | Active |
| Thermal status (`PowerManager` listener, API 29+) | Active — gates affinity |
| ADPF | Unavailable → **LEGACY backend** (no fake reporting) |
| CPU affinity | **Active under evidence gates** (see above); perfMask from dynamic topology, original mask preserved, auto-restore on regression/thermal/pause/exit |
| Homogeneous or Low/Medium-confidence topology | Monitoring-only (affinity refused) |

An Android 10 device with a homogeneous SoC therefore stays
monitoring-only; a heterogeneous one (most Snapdragon 6xx/7xx/8xx,
Helio G-series, Exynos 9611…) gets conditional affinity trials.

## Android compatibility matrix

| API | XLPE | Thermal | ADPF | Affinity |
|---|---|---|---|---|
| 26–28 | ✅ | ❌ UNKNOWN (conservative) | ❌ → LEGACY | ⚠️ gates usually block (no thermal feed ⇒ UNKNOWN blocks) |
| 29–30 (Android 10/11) | ✅ | ✅ listener | ❌ → LEGACY | ✅ gated trials |
| 31+ | ✅ | ✅ | ✅ MODERN | ⚠️ experimental flag (off) |

`minSdk` remains 26; no hard-linked newer symbols (`libandroid.so` is
`dlopen`ed, ADPF resolved by `dlsym`, and the whole module links against
the API-21 sysroot via `APP_PLATFORM`); ABIs unchanged (ndk-build,
`c++_shared`).

## Lifecycle (single owner)

`XoyoPerformanceManager` (Kotlin, `:game` process) ↔ native singleton in
`XoyoPerformance.cpp`. Init in `VMActivity.onCreate`, pause/resume mapped
to `onPause/onResume` (affinity restored + ADPF closed on pause), shutdown
in `onDestroy` (join control thread, restore affinity, close session,
unregister thermal listener). All four operations are idempotent.

## Feature flags

- Runtime: user setting `xoyoAdaptivePerformance` (UI: "Xoyo Native
  Performance Engine", on = Automatic) gates the whole engine; the native
  `affinityExperimental` flag gates modern-backend affinity only.
- Build-time: release-only `-ffunction-sections/-fdata-sections/
  -Wl,--gc-sections` for `pojavexec` (debug untouched); ThinLTO evaluated
  and **not** applied pending CI/device verification.

## Known limitations

- Pure-Vulkan present gives intervals only (no work window): that path
  never creates ADPF sessions or affinity (`workWindowObserved` gate).
- Baseline-vs-evaluation windows can span different game scenes; the
  evidence gates bias toward the safe (monitoring-only) outcome.
- Render-thread affinity can be inherited by threads the render thread
  itself spawns afterwards (rare); trials measure net effect and roll back.
- On-device benefit is **NOT TESTED**; see XNPE_BENCHMARK.md.
