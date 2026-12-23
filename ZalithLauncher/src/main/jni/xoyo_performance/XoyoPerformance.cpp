#include "XoyoPerformance.h"

#include <algorithm>
#include <atomic>
#include <condition_variable>
#include <mutex>
#include <optional>

#include <pthread.h>

#include <android/log.h>
#include <sys/syscall.h>
#include <time.h>
#include <unistd.h>

#include "AdaptiveScheduler.h"
#include "CpuAffinity.h"
#include "CpuTopology.h"
#include "FrameMonitor.h"
#include "PerformanceHint.h"
#include "ThreadRegistry.h"
#include "ThermalMonitor.h"

#define XACS_TAG "XoyoPerf"
#define XACS_LOGI(...) __android_log_print(ANDROID_LOG_INFO, XACS_TAG, "[XACS] " __VA_ARGS__)
#define XACS_LOGW(...) __android_log_print(ANDROID_LOG_WARN, XACS_TAG, "[XACS] " __VA_ARGS__)
#define XACS_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, XACS_TAG, "[XACS] " __VA_ARGS__)
#define XNPE_LOGI(...) __android_log_print(ANDROID_LOG_INFO, XACS_TAG, "[XNPE] " __VA_ARGS__)

namespace {

using namespace xoyo_perf;

int64_t nowMonoNs() {
    struct timespec ts {};
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return static_cast<int64_t>(ts.tv_sec) * 1'000'000'000LL + ts.tv_nsec;
}

int64_t nowThreadCpuNs() {
    struct timespec ts {};
    clock_gettime(CLOCK_THREAD_CPUTIME_ID, &ts);
    return static_cast<int64_t>(ts.tv_sec) * 1'000'000'000LL + ts.tv_nsec;
}

int32_t currentTid() {
#ifdef SYS_gettid
    // Per-thread cache: pthread_self() is a TLS read in bionic, far cheaper
    // than a gettid syscall on every frame hook. TLS dies with its thread,
    // so a replacement thread (even one reusing the pthread_t value) always
    // re-resolves through the syscall.
    thread_local pthread_t cachedSelf{};
    thread_local int32_t cachedTid = 0;
    const pthread_t self = pthread_self();
    if (cachedTid != 0 && self == cachedSelf) return cachedTid;
    const int32_t tid = static_cast<int32_t>(syscall(SYS_gettid));
    cachedSelf = self;
    cachedTid = tid;
    return tid;
#else
    return static_cast<int32_t>(getpid());
#endif
}

const char* stateName(SchedulerState s) {
    switch (s) {
        case SchedulerState::Disabled: return "DISABLED";
        case SchedulerState::Initializing: return "INITIALIZING";
        case SchedulerState::WaitingForRenderThread: return "WAITING_FOR_RENDER_THREAD";
        case SchedulerState::Warmup: return "WARMUP";
        case SchedulerState::BaselineMonitoring: return "BASELINE_MONITORING";
        case SchedulerState::AdpfActive: return "ADPF_ACTIVE";
        case SchedulerState::AffinityEvaluation: return "AFFINITY_EVALUATION";
        case SchedulerState::Optimized: return "OPTIMIZED";
        case SchedulerState::ThermalRecovery: return "THERMAL_RECOVERY";
        case SchedulerState::RegressionRecovery: return "REGRESSION_RECOVERY";
        case SchedulerState::Paused: return "PAUSED";
        case SchedulerState::Shutdown: return "SHUTDOWN";
    }
    return "UNKNOWN";
}

constexpr int64_t kMaxReportableWorkNs = 250LL * 1000 * 1000;  // skip non-frame chunks
constexpr int64_t kMinTargetNs = 4LL * 1000 * 1000;
constexpr int64_t kMaxTargetNs = 33'400'000LL;

struct Xacs {
    // Lifecycle / hook fast-path flags (render thread reads these).
    std::atomic<bool> initialized{false};
    std::atomic<bool> paused{false};
    std::atomic<bool> shutdownRequested{false};
    // Present-pair re-entrancy guard (render thread only): if a present path is
    // bracketed twice (pojavSwapBuffers + the SDL eglSwapBuffers proxy), the
    // nested pair collapses into the outer one so each physical present
    // produces exactly one sample.
    std::atomic<bool> presentInProgress{false};
    // Lifecycle bookkeeping for xoyo_perf_get_lifecycle_state().
    std::atomic<bool> everInitialized{false};
    std::atomic<bool> initFailed{false};

    // Config (written by init before the control thread starts).
    bool affinityExperimental = false;
    bool debugLog = false;

    // Core components (static lifetime; monitor/registry are safe to touch from
    // hooks even before init completes).
    FrameMonitor monitor;
    ThreadRegistry registry;
    PerformanceHintManager hint;
    CpuAffinityManager affinity;
    ThermalMonitor thermal;

    // Control-thread owned state (guarded by actionMutex_ for pause/shutdown).
    std::mutex actionMutex_;
    std::condition_variable wakeCv_;
    // pthread_create/pthread_join (not std::thread): ndk-build compiles with
    // -fno-exceptions, and pthread reports creation failure via return code.
    pthread_t controlThread{};
    bool controlThreadJoinable = false;
    std::atomic<bool> controlRunning{false};

    SchedulerState state = SchedulerState::Disabled;
    // Written under actionMutex_ (control thread / init), read lock-free by
    // xoyo_perf_get_frame_stats(): atomic.
    std::atomic<int64_t> stateEnteredNs{0};
    bool topologyReady = false;
    CpuTopology topology;
    bool adpfTried = false;
    bool adpfAvailable = false;
    // Backend selection (once, capability-based - never by Android version):
    // MODERN when ADPF is usable, LEGACY otherwise (the Android 10 path:
    // gated affinity trials are the only active scheduling mechanism there).
    bool legacyBackend = false;
    std::optional<FrameStatistics> baseline;
    int32_t affinityFailures = 0;
    int64_t cooldownUntilNs = 0;
    int64_t currentTargetNs = 0;
    int64_t lastTargetUpdateNs = 0;

    std::atomic<int32_t> stateAtomic{static_cast<int32_t>(SchedulerState::Disabled)};
    // User-selected affinity policy (0..3, see AffinityPolicy). Written from
    // JNI/settings threads, read by the control thread each tick.
    std::atomic<int32_t> affinityPolicy{0};
};

Xacs& g() {
    static Xacs instance;
    return instance;
}

int64_t computeTargetNs(const FrameStatistics* preferredSource) {
    int64_t preferred = g().hint.preferredUpdateRateNanos();
    if (preferred > 0) {
        return std::clamp(preferred, kMinTargetNs, kMaxTargetNs);
    }
    if (preferredSource != nullptr && preferredSource->medianIntervalMs > 0.0) {
        int64_t v = static_cast<int64_t>(preferredSource->medianIntervalMs * 1e6);
        return std::clamp(v, kMinTargetNs, kMaxTargetNs);
    }
    return 16'666'667LL;  // 60 Hz fallback budget
}

// Must be called with actionMutex_ held.
bool createAdpfSessionLocked(const FrameStatistics* targetSource) {
    Xacs& x = g();
    int32_t tid = x.registry.current().tid;
    if (tid <= 0) return false;
    int64_t target = computeTargetNs(targetSource);
    bool ok = x.hint.createSession(&tid, 1, target);
    if (ok) {
        x.currentTargetNs = target;
        x.lastTargetUpdateNs = nowMonoNs();
        XACS_LOGI("ADPF session created: tid=%d targetNs=%lld", tid,
                  static_cast<long long>(target));
    } else {
        XACS_LOGE("ADPF session creation failed (framework refused session)");
    }
    return ok;
}

void setStateLocked(SchedulerState next, int64_t nowNs) {
    Xacs& x = g();
    if (x.state == next) return;
    XACS_LOGI("state %s -> %s", stateName(x.state), stateName(next));
    x.state = next;
    x.stateEnteredNs.store(nowNs, std::memory_order_release);
    x.stateAtomic.store(static_cast<int32_t>(next), std::memory_order_release);
}

void controlLoop() {
    Xacs& x = g();
    while (!x.shutdownRequested.load(std::memory_order_acquire)) {
        // The whole tick runs under actionMutex_ so pause/shutdown paths that
        // also take it can never interleave with a half-applied decision. The
        // condition-variable wait releases the mutex while sleeping.
        std::unique_lock<std::mutex> lk(x.actionMutex_);
        x.wakeCv_.wait_for(lk, std::chrono::seconds(1), [&] {
            return x.shutdownRequested.load(std::memory_order_acquire);
        });
        if (x.shutdownRequested.load(std::memory_order_acquire)) break;
        if (x.paused.load(std::memory_order_relaxed)) continue;

        const int64_t now = nowMonoNs();

        // One-time subsystem detection (never on the render thread).
        if (!x.topologyReady) {
            x.topology = detectCpuTopology();
            x.topologyReady = true;
            XACS_LOGI("CPU topology detected: online=0x%llx confidence=%d clusters=%zu homogeneous=%d perfMask=0x%llx",
                      static_cast<unsigned long long>(x.topology.onlineMask),
                      static_cast<int>(x.topology.confidence), x.topology.clusters.size(),
                      x.topology.homogeneous ? 1 : 0,
                      static_cast<unsigned long long>(x.topology.perfMask));
        }
        if (!x.adpfTried) {
            x.adpfAvailable = x.hint.initialize();
            x.adpfTried = true;
            x.legacyBackend = !x.adpfAvailable;
            XACS_LOGI("ADPF %s", x.adpfAvailable ? "supported" : "unavailable on this device/Android version");
            XNPE_LOGI("Backend: %s (%s)", x.legacyBackend ? "LEGACY" : "MODERN",
                      x.legacyBackend
                          ? "ADPF unavailable; gated affinity trials are the active backend"
                          : "ADPF available; affinity stays experimental-off");
        }

        // Render-thread identity tracking.
        int32_t tid = x.monitor.renderTid();
        const ThreadIdentity previousId = x.registry.current();
        if (tid > 0 && x.registry.observe(tid)) {
            const ThreadIdentity& id = x.registry.current();
            XACS_LOGI("render thread registered: tid=%d startTicks=%llu generation=%llu",
                      id.tid, static_cast<unsigned long long>(id.startTimeTicks),
                      static_cast<unsigned long long>(id.generation));
            // Restore the OLD thread's mask first. When the TID number changed,
            // the old thread may still exist and must not keep our restriction.
            // When the number is the SAME, the change is TID reuse: the old
            // thread is gone and sched_setaffinity(that number) would hit the
            // NEW thread, so skip the restore and re-capture below.
            if (previousId.tid > 0 && previousId.tid != id.tid && x.affinity.isApplied()) {
                bool ok = x.affinity.restoreOriginal(previousId.tid);
                XACS_LOGI("affinity restore on replaced thread tid=%d: %s (errno=%d)",
                          previousId.tid, ok ? "ok" : "failed", x.affinity.lastErrno());
            }
            x.affinity.reset();
            x.affinity.saveOriginal(id.tid);
            x.hint.closeSession();
            x.baseline.reset();
            if (x.state != SchedulerState::WaitingForRenderThread &&
                x.state != SchedulerState::Initializing) {
                setStateLocked(SchedulerState::Warmup, now);
            }
        }
        const bool renderReady = x.registry.current().tid != 0;

        FrameStatistics phaseStats =
            x.monitor.snapshotSince(x.stateEnteredNs.load(std::memory_order_acquire));

        SchedulerInputs in;
        in.nowNs = now;
        in.stateEnteredNs = x.stateEnteredNs.load(std::memory_order_acquire);
        in.renderThreadReady = renderReady;
        in.workWindowObserved = x.monitor.workWindowObserved();
        in.legacyBackend = x.legacyBackend;
        in.adpfAvailable = x.adpfAvailable;
        in.adpfSessionActive = x.hint.hasSession();
        in.thermal = x.thermal.effectiveLevel(now);
        in.topologyConfidence = x.topology.confidence;
        in.homogeneousTopology = x.topology.homogeneous;
        in.affinityExperimental = x.affinityExperimental;
        in.affinityPolicy = static_cast<AffinityPolicy>(
            std::clamp(x.affinityPolicy.load(std::memory_order_relaxed), 0, 3));
        in.affinityApplied = x.affinity.isApplied();
        in.affinityFailures = x.affinityFailures;
        in.cooldownUntilNs = x.cooldownUntilNs;
        in.phaseStats = &phaseStats;
        in.baselineStats = x.baseline.has_value() ? &x.baseline.value() : nullptr;

        // Keep the ADPF target in sync with the display preferred rate
        // (rotation/foldables can change it). Checked at most once per 30 s
        // and only applied on a material (>10%) change, so a session is never
        // churned by scene-dependent median drift alone... the preferred rate
        // dominates computeTargetNs(); the median is only its fallback.
        if (x.hint.hasSession() && x.currentTargetNs > 0 &&
            now - x.lastTargetUpdateNs >= 30LL * 1000 * 1000 * 1000) {
            x.lastTargetUpdateNs = now;
            int64_t desired = computeTargetNs(&phaseStats);
            int64_t delta = desired > x.currentTargetNs ? desired - x.currentTargetNs
                                                        : x.currentTargetNs - desired;
            if (delta * 10 > x.currentTargetNs) {
                x.hint.updateTarget(desired);
                x.currentTargetNs = desired;
                XACS_LOGI("ADPF target updated: targetNs=%lld",
                          static_cast<long long>(desired));
            }
        }

        SchedulerDecision decision = decideScheduler(in, x.state);
        if (decision.next == x.state && !decision.restoreAffinity && !decision.closeAdpf &&
            !decision.createAdpf && !decision.applyAffinity && !decision.resetBaseline) {
            continue;  // lk released at iteration end
        }

        const SchedulerState previous = x.state;

        // Capture the baseline when leaving baseline monitoring for any policy.
        if (previous == SchedulerState::BaselineMonitoring &&
            decision.next != SchedulerState::BaselineMonitoring) {
            x.baseline = phaseStats;
            XACS_LOGI("baseline captured: samples=%llu avgFps=%.2f p95=%.3fms p99=%.3fms low1=%.2f",
                      static_cast<unsigned long long>(phaseStats.sampleCount), phaseStats.avgFps,
                      phaseStats.p95IntervalMs, phaseStats.p99IntervalMs,
                      phaseStats.onePercentLowFps);
        }
        if (decision.resetBaseline) x.baseline.reset();

        if (decision.restoreAffinity) {
            int32_t targetTid = x.registry.current().tid;
            bool ok = targetTid > 0 && x.affinity.restoreOriginal(targetTid);
            XACS_LOGI("affinity restore %s (errno=%d)", ok ? "ok" : "failed",
                      x.affinity.lastErrno());
        }
        if (decision.closeAdpf) {
            x.hint.closeSession();
            x.currentTargetNs = 0;
            XACS_LOGI("ADPF session closed by policy");
        }
        if (decision.createAdpf) {
            const FrameStatistics* targetSource =
                x.baseline.has_value() ? &x.baseline.value() : &phaseStats;
            if (!createAdpfSessionLocked(targetSource)) {
                // Framework refused the session: ADPF is unavailable in
                // practice. Fall back to monitoring instead of pretending
                // ADPF_ACTIVE is in effect.
                x.adpfAvailable = false;
                if (decision.next == SchedulerState::AdpfActive) {
                    decision.next = SchedulerState::BaselineMonitoring;
                    decision.resetBaseline = false;
                }
            }
        }
        if (decision.applyAffinity) {
            int32_t targetTid = x.registry.current().tid;
            bool canApply = targetTid > 0 && x.affinity.saveOriginal(targetTid);
            bool ok = canApply && x.affinity.applyMask(targetTid, x.topology.perfMask);
            if (ok) {
                XACS_LOGI("affinity applied to render thread tid=%d mask=0x%llx (original=0x%llx)",
                          targetTid, static_cast<unsigned long long>(x.affinity.appliedMask()),
                          static_cast<unsigned long long>(x.affinity.originalMask()));
            } else {
                XACS_LOGW("affinity apply failed tid=%d errno=%d", targetTid,
                          x.affinity.lastErrno());
            }
        }

        // Bookkeeping for failed trials: cooldown + failure budget.
        if (decision.next == SchedulerState::RegressionRecovery &&
            previous == SchedulerState::AffinityEvaluation) {
            x.affinityFailures++;
            x.cooldownUntilNs = now + kCooldownNs;
            XACS_LOGW("affinity trial failed/regressed (failures=%d, cooldown 60s)",
                      x.affinityFailures);
        }

        if (previous == SchedulerState::BaselineMonitoring &&
            decision.next == SchedulerState::Optimized &&
            x.baseline.has_value()) {
            XACS_LOGI("scheduling policy: MONITORING_ONLY (no safe escalation evidence)");
        }
        if (decision.next == SchedulerState::Optimized &&
            previous != SchedulerState::BaselineMonitoring) {
            XACS_LOGI("scheduling policy kept: %s",
                      x.affinity.isApplied() ? "ADPF_PLUS_PERFORMANCE_CLUSTER" : "ADPF_ONLY");
        }
        if (previous == SchedulerState::AdpfActive &&
            decision.next == SchedulerState::Optimized && decision.closeAdpf) {
            XACS_LOGI("scheduling policy: MONITORING_ONLY (ADPF showed no proven benefit over baseline)");
        }

        setStateLocked(decision.next, now);
    }
}

void* controlLoopEntry(void* /*arg*/) {
    controlLoop();
    return nullptr;
}

}  // namespace

extern "C" {

void xoyo_perf_on_swap_before() {
    Xacs& x = g();
    if (!x.initialized.load(std::memory_order_relaxed) ||
        x.paused.load(std::memory_order_relaxed)) {
        return;
    }
    // Report thread-CPU busy time over the work window, NOT wall elapsed:
    // the window can contain FPS-limiter sleeps and GPU stalls, which are not
    // CPU work (the framework itself rejects non-positive durations).
    // Collapse nested present brackets (see presentInProgress): a nested call
    // means an outer hook on this thread is already measuring this present.
    if (x.presentInProgress.exchange(true, std::memory_order_acq_rel)) return;
    int64_t workCpu = x.monitor.onSwapBefore(nowMonoNs(), nowThreadCpuNs(), currentTid());
    if (workCpu > 0 && workCpu <= kMaxReportableWorkNs) {
        x.hint.reportWork(workCpu);
    }
}

void xoyo_perf_on_swap_after() {
    Xacs& x = g();
    if (!x.initialized.load(std::memory_order_relaxed) ||
        x.paused.load(std::memory_order_relaxed)) {
        return;
    }
    if (!x.presentInProgress.exchange(false, std::memory_order_acq_rel)) return;
    x.monitor.onSwapAfter(nowMonoNs(), nowThreadCpuNs(), currentTid());
}

void xoyo_perf_on_frame_boundary() {
    Xacs& x = g();
    if (!x.initialized.load(std::memory_order_relaxed) ||
        x.paused.load(std::memory_order_relaxed)) {
        return;
    }
    x.monitor.onFrameBoundary(nowMonoNs(), nowThreadCpuNs(), currentTid());
}

int xoyo_perf_init(int enabled, int affinityExperimental, int debugLog) {
    Xacs& x = g();
    if (!enabled) {
        // Re-init with XACS off while a previous session is running: stop it
        // properly (join control thread, restore affinity, close ADPF session)
        // instead of leaving the thread running over a Disabled state.
        if (x.controlRunning.load(std::memory_order_acquire)) {
            xoyo_perf_shutdown();
        }
        x.state = SchedulerState::Disabled;
        x.stateAtomic.store(static_cast<int32_t>(SchedulerState::Disabled),
                            std::memory_order_release);
        return 0;
    }
    {
        std::lock_guard<std::mutex> lk(x.actionMutex_);
        if (x.controlRunning.load(std::memory_order_acquire)) return 0;  // idempotent
        x.affinityExperimental = affinityExperimental != 0;
        x.debugLog = debugLog != 0;
        x.shutdownRequested.store(false, std::memory_order_release);
        x.paused.store(false, std::memory_order_release);
        x.state = SchedulerState::Initializing;
        x.stateEnteredNs.store(nowMonoNs(), std::memory_order_release);
        x.stateAtomic.store(static_cast<int32_t>(SchedulerState::Initializing),
                            std::memory_order_release);
        x.topologyReady = false;
        x.baseline.reset();
        x.affinityFailures = 0;
        x.cooldownUntilNs = 0;
        x.currentTargetNs = 0;
        x.lastTargetUpdateNs = 0;
        x.monitor.resetAnchors();
        x.presentInProgress.store(false, std::memory_order_release);
        x.everInitialized.store(true, std::memory_order_release);
        x.initFailed.store(false, std::memory_order_release);
        x.controlRunning.store(true, std::memory_order_release);
    }
    XACS_LOGI("initializing (affinityExperimental=%d)", affinityExperimental != 0 ? 1 : 0);
    int pthreadRc = pthread_create(&x.controlThread, nullptr, controlLoopEntry, nullptr);
    if (pthreadRc != 0) {
        // Fail safe to "XACS unavailable" instead of crashing the game process.
        XACS_LOGE("failed to start XACS control thread (rc=%d); XACS disabled", pthreadRc);
        x.controlRunning.store(false, std::memory_order_release);
        x.initFailed.store(true, std::memory_order_release);
        x.state = SchedulerState::Disabled;
        x.stateAtomic.store(static_cast<int32_t>(SchedulerState::Disabled),
                            std::memory_order_release);
        return -1;
    }
    x.controlThreadJoinable = true;
    x.initialized.store(true, std::memory_order_release);
    XNPE_LOGI("Engine initialized in Minecraft process (affinityExperimental=%d)",
              affinityExperimental != 0 ? 1 : 0);
    return 0;
}

void xoyo_perf_shutdown() {
    Xacs& x = g();
    if (!x.initialized.load(std::memory_order_relaxed) &&
        !x.controlRunning.load(std::memory_order_relaxed)) {
        return;  // idempotent
    }
    x.initialized.store(false, std::memory_order_release);
    x.shutdownRequested.store(true, std::memory_order_release);
    x.wakeCv_.notify_all();
    if (x.controlThreadJoinable) {
        pthread_join(x.controlThread, nullptr);
        x.controlThreadJoinable = false;
    }
    {
        std::lock_guard<std::mutex> lk(x.actionMutex_);
        x.controlRunning.store(false, std::memory_order_release);
        x.presentInProgress.store(false, std::memory_order_release);
        int32_t tid = x.registry.current().tid;
        if (x.affinity.isApplied() && tid > 0) {
            bool ok = x.affinity.restoreOriginal(tid);
            XACS_LOGI("original affinity restored on shutdown: %s (errno=%d)",
                      ok ? "ok" : "failed", x.affinity.lastErrno());
        }
        x.affinity.reset();
        x.hint.closeSession();
        x.state = SchedulerState::Shutdown;
        x.stateAtomic.store(static_cast<int32_t>(SchedulerState::Shutdown),
                            std::memory_order_release);
    }
    XNPE_LOGI("Engine shutdown completed");
}

void xoyo_perf_set_paused(int paused) {
    Xacs& x = g();
    if (paused) {
        if (x.paused.exchange(true, std::memory_order_acq_rel)) return;
        std::lock_guard<std::mutex> lk(x.actionMutex_);
        x.monitor.resetAnchors();
        x.presentInProgress.store(false, std::memory_order_release);
        int32_t tid = x.registry.current().tid;
        if (x.affinity.isApplied() && tid > 0) {
            x.affinity.restoreOriginal(tid);
            XACS_LOGI("affinity restored on pause");
        }
        x.affinity.reset();
        x.hint.closeSession();
        if (x.controlRunning.load(std::memory_order_acquire)) {
            x.state = SchedulerState::Paused;
            x.stateAtomic.store(static_cast<int32_t>(SchedulerState::Paused),
                                std::memory_order_release);
        }
        XACS_LOGI("paused (game background)");
    } else {
        if (!x.paused.exchange(false, std::memory_order_acq_rel)) return;
        std::lock_guard<std::mutex> lk(x.actionMutex_);
        x.monitor.resetAnchors();
        x.presentInProgress.store(false, std::memory_order_release);
        x.baseline.reset();
        if (x.controlRunning.load(std::memory_order_acquire)) {
            // Re-verify render-thread identity and re-warm before any policy.
            setStateLocked(SchedulerState::WaitingForRenderThread, nowMonoNs());
        }
        XACS_LOGI("resumed (game foreground)");
        x.wakeCv_.notify_all();
    }
}

void xoyo_perf_set_thermal_status(int32_t status) {
    Xacs& x = g();
    x.thermal.setStatus(status, nowMonoNs());
    if (x.debugLog) {
        XACS_LOGI("thermal status raw=%d", status);
    }
    x.wakeCv_.notify_all();
}

int32_t xoyo_perf_get_state() {
    return g().stateAtomic.load(std::memory_order_acquire);
}

int xoyo_perf_get_frame_stats(float* out, int maxOut) {
    Xacs& x = g();
    if (out == nullptr || maxOut <= 0) return 0;
    int64_t now = nowMonoNs();
    int64_t since = x.stateEnteredNs.load(std::memory_order_acquire);
    if (x.stateAtomic.load(std::memory_order_acquire) ==
        static_cast<int32_t>(SchedulerState::Optimized)) {
        since = std::max<int64_t>(since, now - int64_t(30) * 1000000000LL);
    }
    if (since <= 0) since = now - 30LL * 1000 * 1000 * 1000;
    FrameStatistics st = x.monitor.snapshotSince(since);
    const float values[10] = {
        static_cast<float>(st.avgFps),
        static_cast<float>(st.medianIntervalMs),
        static_cast<float>(st.p95IntervalMs),
        static_cast<float>(st.p99IntervalMs),
        static_cast<float>(st.onePercentLowFps),
        static_cast<float>(st.avgWorkElapsedMs),
        static_cast<float>(st.avgWorkCpuMs),
        static_cast<float>(st.sampleCount),
        static_cast<float>(st.stutterCount),
        static_cast<float>(x.stateAtomic.load(std::memory_order_acquire)),
    };
    int n = std::min(maxOut, 10);
    for (int i = 0; i < n; ++i) out[i] = values[i];
    return n;
}

void xoyo_perf_set_affinity_policy(int32_t policy) {
    Xacs& x = g();
    const int32_t clamped = std::clamp(policy, 0, 3);
    const int32_t prev = x.affinityPolicy.exchange(clamped, std::memory_order_acq_rel);
    if (prev != clamped) {
        static const char* kNames[] = {"AUTO", "BALANCED", "PERFORMANCE", "THERMAL_AWARE"};
        XACS_LOGI("affinity policy -> %s", kNames[clamped]);
    }
}

int32_t xoyo_perf_get_affinity_policy() {
    return g().affinityPolicy.load(std::memory_order_acquire);
}

int32_t xoyo_perf_get_lifecycle_state() {
    Xacs& x = g();
    if (x.initFailed.load(std::memory_order_acquire)) return 11;  // ERROR
    const SchedulerState s =
        static_cast<SchedulerState>(x.stateAtomic.load(std::memory_order_acquire));
    if (s == SchedulerState::Disabled) {
        // Never started -> UNINITIALIZED; started then stopped -> STOPPED.
        return x.everInitialized.load(std::memory_order_acquire) ? 10 : 0;
    }
    if (s == SchedulerState::Shutdown) return 10;  // STOPPED
    if (x.shutdownRequested.load(std::memory_order_acquire)) return 9;  // SHUTTING_DOWN
    switch (s) {
        case SchedulerState::Initializing: return 1;             // INITIALIZING
        case SchedulerState::WaitingForRenderThread: return 3;   // READY
        case SchedulerState::Warmup:
        case SchedulerState::BaselineMonitoring:
        case SchedulerState::Optimized: return 4;                // MONITORING
        case SchedulerState::AdpfActive: return 5;               // ADPF_SESSION_ACTIVE
        case SchedulerState::AffinityEvaluation: return 6;       // AFFINITY_TRIAL
        case SchedulerState::ThermalRecovery: return 7;          // THERMAL_RECOVERY
        case SchedulerState::RegressionRecovery: return 4;       // MONITORING
        case SchedulerState::Paused: return 8;                   // PAUSED
        default: return 4;                                       // MONITORING
    }
}

int32_t xoyo_perf_get_thermal_status() {
    Xacs& x = g();
    return static_cast<int32_t>(x.thermal.effectiveLevel(nowMonoNs()));
}

void xoyo_perf_dump_stats() {
    Xacs& x = g();
    float buf[10] = {};
    const int n = xoyo_perf_get_frame_stats(buf, 10);
    if (n < 10 || buf[7] <= 0.0f) {
        __android_log_print(ANDROID_LOG_INFO, "XoyoPerfStats",
                            "[XNPE-BENCH] no frame data yet (written=%d samples=%.0f)",
                            n, buf[7]);
        return;
    }
    __android_log_print(ANDROID_LOG_INFO, "XoyoPerfStats",
        "[XNPE-BENCH] avgFps=%.2f medianMs=%.3f p95Ms=%.3f p99Ms=%.3f low1Fps=%.2f "
        "avgWorkMs=%.3f avgWorkCpuMs=%.3f samples=%.0f stutter=%.0f state=%d "
        "lifecycle=%d policy=%d",
        buf[0], buf[1], buf[2], buf[3], buf[4], buf[5], buf[6], buf[7], buf[8],
        static_cast<int>(buf[9]), xoyo_perf_get_lifecycle_state(),
        x.affinityPolicy.load(std::memory_order_relaxed));
}

}  // extern "C"
