// Adaptive scheduling policy state machine (pure decision logic).
//
// The facade (XoyoPerformance.cpp) owns the mutable side effects (ADPF sessions,
// sched_setaffinity calls, baseline storage). This module only maps a snapshot
// of inputs to the next state + action flags, which makes every transition
// host-unit-testable without touching real CPU affinity or ADPF.
//
// Phase timings (centralized here, never hardcode elsewhere):
//   warmup 20 s -> baseline >=30 s -> ADPF observe >=30 s -> affinity eval >=30 s
//   policy cooldown 60 s. A policy is kept only with consistent evidence:
//   p95/p99 not materially worse AND (avg FPS / p95 / 1% low) clearly better.
#pragma once

#include <cstdint>

#include "CpuTopology.h"
#include "FrameStatistics.h"
#include "ThermalMonitor.h"

namespace xoyo_perf {

enum class SchedulerState : int32_t {
    Disabled = 0,
    Initializing = 1,
    WaitingForRenderThread = 2,
    Warmup = 3,
    BaselineMonitoring = 4,
    AdpfActive = 5,
    AffinityEvaluation = 6,
    Optimized = 7,
    ThermalRecovery = 8,
    RegressionRecovery = 9,
    Paused = 10,
    Shutdown = 11,
};

// User-selected XACS affinity policy. Ordinals are the wire values passed
// through JNI (mirrors XacsAffinityPolicy.nativeId in Kotlin).
enum class AffinityPolicy : int32_t {
    Auto = 0,         // ADPF preferred; gated affinity trials only on the legacy
                      // backend (or with the explicit experimental flag). Default.
    Balanced = 1,     // ADPF/monitoring only: affinity is never applied.
    Performance = 2,  // affinity trials also allowed on the modern (ADPF)
                      // backend. All evidence gates still apply.
    ThermalAware = 3, // affinity trials only while thermal == None, and the
                      // ADPF session is dropped earlier (Severe) under heat.
};

struct SchedulerInputs {
    int64_t nowNs = 0;
    int64_t stateEnteredNs = 0;
    bool renderThreadReady = false;
    // True only when real swap-path work windows were observed for the current
    // render TID. False on the pure-Vulkan boundary path, where neither ADPF
    // work reporting nor affinity may be based on the observed TID.
    bool workWindowObserved = false;
    bool adpfAvailable = false;
    bool adpfSessionActive = false;
    ThermalLevel thermal = ThermalLevel::Unknown;
    TopologyConfidence topologyConfidence = TopologyConfidence::Low;
    bool homogeneousTopology = true;
    // Modern-backend affinity experiment (API 31+ with ADPF): trials require
    // this explicit flag. The legacy backend (ADPF unavailable, typically
    // Android 10/API 29-30) enables gated trials categorically instead - it
    // is the only active scheduling mechanism there. All other evidence
    // gates (work window, High-confidence heterogeneous topology, thermal,
    // cooldown, failure budget) apply identically to both backends.
    bool affinityExperimental = false;
    bool legacyBackend = false;
    // User-selected affinity policy (see AffinityPolicy). Defaults to Auto,
    // which preserves the pre-policy behavior exactly.
    AffinityPolicy affinityPolicy = AffinityPolicy::Auto;
    bool affinityApplied = false;
    int32_t affinityFailures = 0;     // consecutive failed affinity trials
    int64_t cooldownUntilNs = 0;      // affinity may be retried at/after this time
    const FrameStatistics* phaseStats = nullptr;    // statistics since stateEnteredNs
    const FrameStatistics* baselineStats = nullptr; // stored pre-policy baseline
};

struct SchedulerDecision {
    SchedulerState next;
    bool restoreAffinity = false;
    bool closeAdpf = false;
    bool createAdpf = false;
    bool applyAffinity = false;
    bool resetBaseline = false;  // facade must drop the stored baseline snapshot
};

// Central timing/sample constants.
constexpr int64_t kWarmupNs = 20LL * 1000 * 1000 * 1000;
constexpr int64_t kBaselineNs = 30LL * 1000 * 1000 * 1000;
constexpr int64_t kAdpfObserveNs = 30LL * 1000 * 1000 * 1000;
constexpr int64_t kEvaluationNs = 30LL * 1000 * 1000 * 1000;
constexpr int64_t kCooldownNs = 60LL * 1000 * 1000 * 1000;
constexpr uint64_t kMinBaselineSamples = 600;
constexpr uint64_t kMinEvaluationSamples = 600;
constexpr uint64_t kMinWarmupSamples = 200;
constexpr int32_t kMaxAffinityFailures = 2;

// True when the evaluation window proves the affinity trial was beneficial:
// no material regression in p95/p99/avg FPS/1% low, plus a clear improvement
// in at least one metric. Insufficient samples never count as improvement.
bool evaluationImproved(const FrameStatistics& baseline, const FrameStatistics& evaluation);

// Pure transition function. Paused/Disabled/Shutdown are facade-managed and
// returned unchanged.
SchedulerDecision decideScheduler(const SchedulerInputs& in, SchedulerState current);

}  // namespace xoyo_perf
