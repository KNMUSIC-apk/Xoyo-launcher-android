# XLPE Optimizations — Xoyo Legacy Performance Engine

Layer A of XNPE: remove verifiable launcher overhead. Every item below was
audited in the actual source; items already optimal in the codebase are
listed as NOT APPLICABLE instead of being "optimized" blindly.

## Audit findings (hot paths)

| Area | Finding | Verdict |
|---|---|---|
| JNI class/method lookup | `JNI_OnLoad` caches global `bridgeClazz` + static method IDs; `ensureGlfwNativeBridgeInitialized()` caches GLFW class/methods/buffers once, with partial-failure rollback. No `FindClass`/`GetMethodID` in per-frame paths. | NOT APPLICABLE (already cached) |
| Input sends | Java→native sends are `@CriticalNative` (`nativeSendKey`, `nativeSendCursorPos`, …): no `JNIEnv`, no transition overhead beyond the call itself. | NOT APPLICABLE (already optimal) |
| Input queue | Fixed 8000-entry preallocated ring in `environ`, SPSC (UI producer / render consumer), zero malloc, zero mutex. Cursor pos is last-value state pumped ≤1×/frame. | Implemented fix below (ordering) |
| Frame callback | `calculateFPS()`: one `time(NULL)` + counter increment per present; JNI attach/call only once (first graphic output). `printf` sites are init/error only. | NOT APPLICABLE (negligible, semantics-sensitive) |
| GL bridge | `gl_swap_buffers()` uses a thread-local bundle + function pointers; the only `malloc` is at context creation. `pojavSwapBuffers` adds only the XACS hooks (2 vdso clock reads + ring store) when enabled. | NOT APPLICABLE |
| Gameplay background work | FPS capture loop (`GameScreen`) runs at 1 Hz on `Dispatchers.Default` and samples device metrics **only** when the corresponding overlay widget is enabled; window-size refresh is debounced/event-driven. Download loops run only during downloads. | NOT APPLICABLE (already gated + lifecycle-bound) |
| libglfw pump calls | `pojavStartPumping/PumpEvents/StopPumping` are invoked by the **prebuilt** LWJGL GLFW native binary. Launcher cannot optimize inside it; the launcher-owned queue halves are optimized. | BLOCKED (prebuilt, documented) |

## Implemented

### XLPE-1 — Input queue publish ordering (`input_bridge_v3.c`)
`sendData()` published events with `atomic_fetch_add(explicit, acquire)`.
Acquire RMW does **not** order the producer's prior plain writes (event
fields) before the counter increment on ARM — the consumer could in
theory observe the count before the event payload. Changed producer and
consumer RMWs to `memory_order_acq_rel`, pairing with the consumer's
acquire load in `pojavStartPumping()`. Cost: identical instruction class
(publish was already an RMW per event); correctness now matches the
intended SPSC hand-off. Event ordering, coalescing and latency unchanged:
same ring, same pump points, no added delay. Producer count verified:
all `sendData` callers are the `critical_send_*` natives dispatched from
the Android UI thread (`VMActivity.dispatchKeyEvent`/touch →
`CallbackBridge`), i.e. a single producer; the consumer is the render
thread inside the prebuilt libglfw pump.

### XLPE-2 — Release linker hygiene for `pojavexec` (`Android.mk`)
Release builds (`NDK_DEBUG != 1`) now compile the launcher-owned
`pojavexec` module with `-ffunction-sections -fdata-sections` and link
with `-Wl,--gc-sections`. Debug builds are untouched (still `-O0 -g` for
debuggability; ndk-build release already defaults to `-O2`). Exported
JNI/dynamic symbols are retained (module already links `-rdynamic`).
ThinLTO was evaluated and deliberately **not** applied: it needs CI +
device smoke verification before it can be trusted not to strip
runtime-looked-up symbols; tracked as follow-up.

### XLPE-3 — Frame-hook syscall/atomic hygiene (independent audit)
- `currentTid()` in the XACS hooks now caches per-thread
  (`thread_local` keyed by `pthread_self()`, a TLS read in bionic)
  instead of issuing a `gettid` syscall on every hook call (2×/frame).
  TLS dies with its thread, so a replacement thread always re-resolves.
- `FrameMonitor` ring counters (`head_`, `totalFrames_`) are
  `atomic<uint32_t>` instead of `uint64_t`: on ARM32, 64-bit atomics are
  lock-emulated and would have put a mutex in the per-frame path on
  armeabi-v7a; uint32_t is lock-free on ARM32+ARM64 and wraps seamlessly
  (2^32 % 8192 == 0; ~2.2 years at 60 fps to wrap).
- `calculateFPS()` first-output JNI callback now checks and clears a
  pending Java exception before detaching (previously a Java exception
  could propagate into the native render thread).

## Deliberately not done

- No input coalescing beyond the existing cursor last-value state:
  key/button/scroll/char events are never merged, reordered or delayed.
- No lock-free rewrite of already lock-free queues; no busy-wait removal
  needed (no polling threads exist in the launcher-owned input path;
  the XACS control thread sleeps on a condition variable).
- No allocator hooking, no global `malloc` interposition, no per-frame
  `DirectByteBuffer` creation (input state arrives via CriticalNative
  scalars and preallocated direct buffers resolved once at bridge init).
- No background-task suppression framework: the only perpetual in-game
  loop (1 Hz FPS/metrics sampler) is already opt-in per widget and
  lifecycle-scoped; suspending it further would save <0.1% of one core
  while risking overlay behaviour changes.

## Verification

- Host tests: `xacs_host_tests.cpp` (121 checks incl. scheduler, ring
  wrap at capacity); input ordering change is a memory-order-only diff,
  verified by code inspection against the C11 SPSC pattern (no host
  harness for the Android-only TU exists).
- Android TUs syntax-checked with `-fno-exceptions -fno-rtti` (NDK flags).
- Full APK build must run in CI (this change was not pushed); on-device
  input regression checklist is in XNPE_BENCHMARK.md. ELF undefined-symbol
  inspection of the built `.so` is likewise pending CI artifacts.

## Addendum — XLPE swap-interval policies (2026-12)

`ctxbridges/xlpe_policy.{h,c}` now centralizes every swap-interval decision
that used to be scattered across `pojavInit`, `setupBridgeWindow`,
`pojavSwapInterval`, and the OSMesa setter:

| Policy | GL4ES / VirGL (EGL) | VK_ZINK (OSMesa bridge, ANativeWindow) | Pure Vulkan |
|---|---|---|---|
| DEFAULT | game's interval as requested | game's interval; forced 0 while `POJAV_VSYNC_IN_ZINK` unset (legacy) | never forced (recorded only) |
| LOW_LATENCY | 0 (opt-in; 1 at SEVERE thermal) | 0 (opt-in; 1 at SEVERE thermal) | never forced |
| POWER_SAVING | 1 | 1 | never forced |
| ADAPTIVE | game's interval; 1 from MODERATE thermal | game's interval (policy overrides legacy force); 1 from MODERATE | never forced |

Before the game's first request, DEFAULT/ADAPTIVE keep the legacy init
behavior (apply 0 unless `POJAV_VSYNC_IN_ZINK` is set, then apply nothing).

Bugs fixed while centralizing:

- `lastSwapInterval` was a plain `int` written on the game thread, read on
  the window thread (data race), and never cleared — replaced by atomics in
  `xlpe_policy.c`, cleared on `pojavTerminate` (no stale cross-session state).
- `gl_swap_interval` / `virglSwapInterval` invoked `eglSwapInterval_p`
  without NULL-function / dead-display guards — now guarded.
- Window recreation restored only via `ANativeWindow` and (through the
  legacy setter) silently forced 0 when the env was unset — XLPE restores
  the policy decision via the renderer's own mechanism plus the raw setter.
- Dead `bigcoreaffinity.c` (pinned the calling thread to one big core, no
  capture/restore, `strerror(-1)` bug, zero callers) removed from the build.

Interval 0 puts the surface in async producer mode; it does **not**
guarantee higher FPS and may tear. DEFAULT changes no observable behavior:
it reproduces the previous per-path semantics including `vsyncInZink`.
On-device results: **not measured yet** (see XACS_BENCHMARK.md matrix).
