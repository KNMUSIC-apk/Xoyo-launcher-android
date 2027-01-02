# XNPE Benchmark & Verification Plan

Status: **NOT BENCHMARKED ON PHYSICAL HARDWARE.** No FPS improvement is
claimed anywhere until measured with this protocol. Host logic tests
(121 checks, `xoyo_performance/tests/xacs_host_tests.cpp`) verify policy
correctness only, not performance.

## Modes to compare (same device/world/settings throughout)

| Mode | Configuration |
|---|---|
| A | Baseline APK built **before** XNPE (structural changes cannot be toggled off at runtime, so Disabled is not a valid baseline for XLPE) |
| B | XNPE monitoring-only (setting on, legacy/modern affinity unreachable e.g. homogeneous device) |
| C | XLPE only (XACS engine disabled via setting off — note this also stops monitoring; compare B vs A for monitoring cost) |
| D | XACS only (baseline APK + XACS commit, pre-XLPE) — historical |
| E | XLPE + XACS (current) |
| F | E + experimental affinity on modern backend (test build only) |
| G | E on API 31+ with ADPF session active (log must show `Backend: MODERN` + session created) |

On Android 10 the meaningful comparison is A vs E (legacy backend):
E must show the affinity trial engaging (`AffinityEvaluation` in logcat)
and either keeping the policy (`Optimized`, mask logged) or rolling back
with `failures=` counter — both are correct outcomes; a silent no-op
trial that never engages is a bug to report.

## Fixed conditions

Same device, Android version, Minecraft version/runtime, JVM args, RAM,
renderer, graphics settings, render/simulation distance, FPS limit,
VSync; same world, teleport to identical coordinates, same camera path;
comparable battery level/charging and starting thermal state; ≥2 runs
per mode in alternating order to cancel thermal drift.

## Scenarios

1. Main menu (idle 2 min) — launcher overhead floor.
2. Singleplayer, standing in loaded terrain.
3. Walking/flying through loaded chunks.
4. Chunk-generation sprint (new terrain).
5. Entity-heavy area (village/farm).
6. Multiplayer server (if available).
7. PvP-style fast touch camera swings + multi-touch.
8. Exterior mouse/keyboard session (if available).
9. 15–30 min continuous play (sustained/thermal).
10. Launch → exit → launch ×3; background/foreground ×5 mid-session.

Discard the first 30 s of each run (warmup/baseline windows).

## Metrics

From logcat (`adb logcat -s XoyoPerf` — developer benchmarking only;
end users never need ADB) and the in-game FPS overlay history:

- Average FPS, median/p95/p99 frame ms, 1% low FPS, stutter count
  (native stats array via `nativeGetFrameStats` / `[XACS] baseline
  captured` and policy logs give the same numbers).
- Scheduler state reached and trials kept/rolled back; affinity mask
  applied (`affinity applied to render thread tid=… mask=…`).
- Thermal status during run (`dumpsys thermalservice`).
- Input sanity: no stuck keys after backgrounding, no lost releases,
  camera feel unchanged (manual checklist per scenario 7–8).

## Tools (developer only)

- **Perfetto** (API 29+ capability varies by device):
  `adb shell perfetto -c - --txt -o /data/misc/perfetto-traces/trace.pb`
  with a config enabling `sched`, `freq`, `thermal` data sources where
  available; verify counters per device instead of assuming support.
- **simpleperf**: `simpleperf record -e cpu-cycles -f 4000 -g --app
  <pkg>` for hot-spot confirmation (e.g., that bridge/input paths are
  not dominating), not for cross-mode FPS claims.
- Segment markers: XNPE currently logs state transitions at INFO; ATrace
  sections are a possible debug-build follow-up, not required here.

## Acceptance thresholds (identical to the in-engine gates)

Keep a runtime policy only if vs baseline: p95 ≤ +2%, p99 ≤ +5%,
avg FPS ≥ −2%, 1% low ≥ −3%, **and** ≥1 metric clearly improves.
Otherwise the engine rolls back by design — record that as
"no benefit proven", never as a gain. Structural XLPE changes are
judged by scenarios 1–3 overhead (menu/idle CPU) plus absence of input
regressions; expected effect size is small by construction.

## Reporting template per device

Device / SoC / Android API / ABI / renderer / MC version+loader /
XNPE backend (LEGACY|MODERN) / topology log line / mode table
(avg FPS, p95, p99, 1%low, stutters, thermal range) / trial outcome /
input checklist result. Attach raw `XoyoPerf` logcat excerpts.
