# XACS Compatibility Matrix

Honest availability per platform capability. XACS is designed so that every
missing capability degrades to a smaller, still-safe feature set instead of
failing. `minSdk` remains **26**; nothing in XACS requires new permissions,
root, Shizuku, ADB, a custom kernel, or hidden APIs.

## Android API level

| Capability | API 26–28 | API 29–30 | API 31+ |
|---|---|---|---|
| Frame monitoring & statistics | ✅ | ✅ | ✅ |
| CPU topology detection | ✅ | ✅ | ✅ |
| Thermal status feed (`PowerManager` listener) | ❌ → level stays `UNKNOWN` (conservative: affinity blocked, ADPF n/a) | ✅ | ✅ |
| ADPF (`APerformanceHintManager`) | ❌ → monitoring-only / affinity path only | ❌ → monitoring-only / affinity path only | ✅ (runtime-resolved) |
| Affinity trial | ⚠️ requires High-confidence heterogeneous topology + thermal NONE/LIGHT; thermal feed usually UNKNOWN ⇒ effectively blocked | ✅ LEGACY backend: gated trials active (rollback on regression) | ⚠️ same gates but experimental flag off in shipping config (ADPF primary) |

How ADPF is reached without breaking older devices: `PerformanceHint.cpp`
uses `dlopen("libandroid.so")` + `dlsym` on the `APerformanceHint_*` symbol family
family symbols at runtime. No API-31 symbol is hard-linked, session creation
failure is treated as “ADPF unavailable”, and the scheduler falls back to
baseline monitoring. The app's `APP_PLATFORM` (android-21) and `minSdk` (26)
are unaffected.

Thermal mapping mirrors `PowerManager.THERMAL_STATUS_*`
(−1 unknown, 0 none, 1 light, 2 moderate, 3 severe, 4 critical,
5 emergency, 6 shutdown). Out-of-range values are clamped.

## CPU / ABI

| Aspect | Behaviour |
|---|---|
| ABIs | Built by the existing ndk-build for every ABI the app ships (arm64-v8a primarily); no ABI-specific code paths. |
| Homogeneous CPUs | Detected dynamically → affinity is a no-op by design (nothing to gain); ADPF + monitoring still run. |
| Heterogeneous (any cluster count) | Clusters derived from `cpu_capacity`, else max-freq, else single. No 1+3+4-style shape is hardcoded; non-contiguous CPU IDs and offline CPUs are handled. |
| Missing/malformed sysfs | Confidence drops (High→Medium→Low); at Medium/Low the affinity trial is refused. Fallback chain ends at `sched_getaffinity` masks, then sysconf/online count. |
| Restricted affinity (cgroup/SELinux) | Applied mask is always intersected with the thread's original mask, verified by read-back; failure ⇒ rollback + failure counter. |
| >64 CPUs | Tracked mask is 64-bit; IDs ≥64 are clamped out (no realistic Android device today exceeds this; statistics/topology remain correct for the tracked subset). |

## Graphics backends / present paths

| Backend path | Hook | Frame statistics | ADPF work reporting |
|---|---|---|---|
| Legacy GLFW + GL4ES | `pojavSwapBuffers()` → `br_swap_buffers()` | ✅ | ✅ work window excludes present block |
| Legacy GLFW + VK_ZINK | `pojavSwapBuffers()` → `br_swap_buffers()` | ✅ | ✅ |
| Legacy GLFW + VirGL | `pojavSwapBuffers()` → `virglSwapBuffers()` | ✅ | ✅ |
| SDL (EGL proxy) | `proxyEglSwapBuffers()` in exithook | ✅ | ✅ |
| Pure Vulkan loader present | `VK_updateFps()` boundary | ✅ intervals only | ❌ by design — no CPU work window exists at present; reporting swap intervals would be fabrication |

When XACS is disabled/uninitialized, every hook is an immediate no-op, so a
backend without a hook cannot break because of XACS.

## Minecraft / Java runtime / loaders

XACS operates entirely in native code below the JVM, keyed to the actual
Linux render thread. It does not inspect or modify Minecraft, its version,
Forge/NeoForge/Fabric/Quilt, mods, JVM arguments, GC, or RAM settings.
Compatibility therefore matches whatever the launcher already supports;
thread-identity changes (e.g. renderer restart creating a new render
thread) are handled by re-identification + warmup, not assumed away.

## Lifecycle & failure behaviour

| Situation | XACS behaviour |
|---|---|
| Game backgrounded (`onPause`) | Affinity restored, ADPF closed, state `Paused`. |
| Game foregrounded (`onResume`) | Identity re-verified via `WaitingForRenderThread`, then warmup. |
| Activity destroyed | `nativeShutdown`: restore + close + join control thread. Idempotent. |
| Render thread replaced / TID reused | Generation/start-time mismatch ⇒ session closed, affinity of old thread restored, `reset()` of saved masks, back to `Warmup`. |
| ADPF session creation fails | Downgrade to monitoring-only; no retry storm (single attempt per init, retried on thermal recovery). |
| Affinity apply fails / regresses | Restore original mask, 60 s cooldown, failure counter; after 2 failures the trial is abandoned for the session. |
| Thermal worsens | Immediate effect (no hysteresis on worsening): affinity restored at MODERATE+ decision path, ADPF closed at CRITICAL+. |
| Process killed | Per-thread affinity dies with the thread; nothing persists to restore. |

## Known limitations

- Pure-Vulkan present gives interval statistics only; ADPF work durations
  are **unsupported** on that path (see architecture doc for rationale).
- Below API 29 there is no thermal feed, so the affinity trial is
  effectively unavailable (conservative `UNKNOWN` level). ADPF is
  unavailable below API 31. Monitoring and topology work everywhere.
- Affinity benefit is **NOT TESTED** on hardware (legacy trials are
  gated and self-rolling-back; modern-backend affinity is compiled
  default-off); ADPF benefit is likewise pending on-device A/B data
  (see `XACS_BENCHMARK.md` / `XNPE_BENCHMARK.md`). No specific FPS gain
  is claimed anywhere.
- Frame intervals are present-to-present times, which still include
  compositor/present pacing effects; they are used for relative A/B
  decisions inside one session, not as absolute “render time” claims.
