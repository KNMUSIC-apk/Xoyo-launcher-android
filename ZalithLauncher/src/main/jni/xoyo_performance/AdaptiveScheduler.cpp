#include "AdaptiveScheduler.h"

#include <algorithm>

namespace xoyo_perf {
namespace {

bool thermalAtLeast(ThermalLevel lvl, ThermalLevel threshold) {
    return static_cast<int32_t>(lvl) >= static_cast<int32_t>(threshold);
}

bool thermalAllowsAffinity(ThermalLevel lvl) {
    return lvl == ThermalLevel::None || lvl == ThermalLevel::Light;
}

bool thermalAllowsAdpf(ThermalLevel lvl) {
    if (lvl == ThermalLevel::Unknown) return true;  // framework-side handling
    return static_cast<int32_t>(lvl) <= static_cast<int32_t>(ThermalLevel::Severe);
}

bool affinityEligible(const SchedulerInputs& in) {
    bool policyAllows = false;
    bool thermalOk = thermalAllowsAffinity(in.thermal);
    switch (in.affinityPolicy) {
        case AffinityPolicy::Balanced:
            return false;  // never pin threads under BALANCED
        case AffinityPolicy::Performance:
            policyAllows = true;  // any backend; evidence gates below unchanged
            break;
        case AffinityPolicy::ThermalAware:
            policyAllows = true;  // any backend, but only while cool
            thermalOk = in.thermal == ThermalLevel::None;
            break;
        case AffinityPolicy::Auto:
        default:
            policyAllows = in.affinityExperimental || in.legacyBackend;
            break;
    }
    return policyAllows &&
           in.workWindowObserved &&
           in.topologyConfidence == TopologyConfidence::High &&
           !in.homogeneousTopology &&
           thermalOk &&
           in.affinityFailures < kMaxAffinityFailures &&
           in.nowNs >= in.cooldownUntilNs;
}

uint64_t phaseSamples(const SchedulerInputs& in) {
    return in.phaseStats != nullptr ? in.phaseStats->sampleCount : 0;
}

}  // namespace

bool evaluationImproved(const FrameStatistics& baseline, const FrameStatistics& evaluation) {
    if (baseline.sampleCount < kMinBaselineSamples ||
        evaluation.sampleCount < kMinEvaluationSamples) {
        return false;
    }
    if (baseline.avgFps <= 0.0 || baseline.p95IntervalMs <= 0.0) return false;
    const bool notWorse =
        evaluation.p95IntervalMs <= baseline.p95IntervalMs * 1.02 &&
        evaluation.p99IntervalMs <= baseline.p99IntervalMs * 1.05 &&
        evaluation.avgFps >= baseline.avgFps * 0.98 &&
        (baseline.onePercentLowFps <= 0.0 ||
         evaluation.onePercentLowFps >= baseline.onePercentLowFps * 0.97);
    if (!notWorse) return false;
    const bool improved =
        evaluation.p95IntervalMs < baseline.p95IntervalMs * 0.99 ||
        evaluation.p99IntervalMs < baseline.p99IntervalMs * 0.99 ||
        evaluation.avgFps > baseline.avgFps * 1.01 ||
        (baseline.onePercentLowFps > 0.0 &&
         evaluation.onePercentLowFps > baseline.onePercentLowFps * 1.03);
    return improved;
}

SchedulerDecision decideScheduler(const SchedulerInputs& in, SchedulerState current) {
    SchedulerDecision d;
    d.next = current;

    // Facade-managed terminal/suspended states never transition from here.
    if (current == SchedulerState::Disabled || current == SchedulerState::Paused ||
        current == SchedulerState::Shutdown) {
        return d;
    }

    const int64_t phaseElapsedNs = std::max<int64_t>(0, in.nowNs - in.stateEnteredNs);
    const uint64_t samples = phaseSamples(in);
    const bool canAdpf = thermalAllowsAdpf(in.thermal);

    // --- Thermal protection has priority in all active states. -------------
    const bool thermalCritical = thermalAtLeast(in.thermal, ThermalLevel::Critical);
    // THERMAL_AWARE drops ADPF hints one notch earlier (Severe instead of
    // Critical): hinting stops as soon as the device is clearly hot.
    const ThermalLevel adpfCloseLevel = in.affinityPolicy == AffinityPolicy::ThermalAware
        ? ThermalLevel::Severe
        : ThermalLevel::Critical;
    if (thermalAtLeast(in.thermal, adpfCloseLevel) && in.adpfSessionActive) {
        d.closeAdpf = true;
    }
    if (in.affinityApplied && thermalAtLeast(in.thermal, ThermalLevel::Moderate)) {
        d.restoreAffinity = true;
        if (current == SchedulerState::AffinityEvaluation ||
            current == SchedulerState::Optimized) {
            d.next = SchedulerState::ThermalRecovery;
            return d;
        }
    }
    if (thermalAtLeast(in.thermal, ThermalLevel::Severe) &&
        current == SchedulerState::AffinityEvaluation) {
        // Abort the trial; affinity restore (if applied) handled above.
        d.next = SchedulerState::ThermalRecovery;
        return d;
    }
    if (thermalCritical &&
        (current == SchedulerState::AdpfActive || current == SchedulerState::AffinityEvaluation ||
         current == SchedulerState::Optimized)) {
        d.next = SchedulerState::ThermalRecovery;
        return d;
    }

    switch (current) {
        case SchedulerState::Initializing:
            d.next = SchedulerState::WaitingForRenderThread;
            break;

        case SchedulerState::WaitingForRenderThread:
            if (in.renderThreadReady) d.next = SchedulerState::Warmup;
            break;

        case SchedulerState::Warmup:
            if (phaseElapsedNs >= kWarmupNs && samples >= kMinWarmupSamples) {
                d.next = SchedulerState::BaselineMonitoring;
                d.resetBaseline = true;
            }
            break;

        case SchedulerState::BaselineMonitoring:
            if (phaseElapsedNs >= kBaselineNs && samples >= kMinBaselineSamples) {
                if (in.adpfAvailable && canAdpf && in.workWindowObserved) {
                    d.next = SchedulerState::AdpfActive;
                    d.createAdpf = !in.adpfSessionActive;
                } else if (affinityEligible(in)) {
                    d.next = SchedulerState::AffinityEvaluation;
                    d.applyAffinity = true;
                } else {
                    // Monitoring-only steady state (ADPF unavailable/refused and
                    // affinity not eligible): never escalate without evidence.
                    d.next = SchedulerState::Optimized;
                }
            }
            break;

        case SchedulerState::AdpfActive:
            if (phaseElapsedNs >= kAdpfObserveNs && samples >= kMinEvaluationSamples) {
                if (affinityEligible(in)) {
                    d.next = SchedulerState::AffinityEvaluation;
                    d.applyAffinity = true;
                } else if (in.baselineStats != nullptr && in.phaseStats != nullptr &&
                           !evaluationImproved(*in.baselineStats, *in.phaseStats)) {
                    // ADPF did not prove a benefit over the pre-policy baseline
                    // (neutral or regressed, allowing for scene-change noise
                    // only via the sample gates): drop the session and settle
                    // into monitoring-only instead of boosting blindly forever.
                    d.next = SchedulerState::Optimized;
                    d.closeAdpf = true;
                }
            }
            break;

        case SchedulerState::AffinityEvaluation: {
            if (!in.affinityApplied && phaseElapsedNs > 5LL * 1000 * 1000 * 1000) {
                // The apply attempt did not take effect; abandon the trial.
                d.next = SchedulerState::RegressionRecovery;
                break;
            }
            if (phaseElapsedNs >= kEvaluationNs && samples >= kMinEvaluationSamples &&
                in.baselineStats != nullptr) {
                bool keep = in.affinityApplied && in.phaseStats != nullptr &&
                            evaluationImproved(*in.baselineStats, *in.phaseStats);
                if (keep) {
                    d.next = SchedulerState::Optimized;
                } else {
                    d.next = SchedulerState::RegressionRecovery;
                    d.restoreAffinity = in.affinityApplied;
                }
            }
            break;
        }

        case SchedulerState::Optimized:
            // Steady state. Thermal exits are handled above; affinity restore
            // without a thermal cause cannot happen (only facade shutdown does).
            break;

        case SchedulerState::ThermalRecovery:
            if (in.thermal == ThermalLevel::None || in.thermal == ThermalLevel::Light ||
                in.thermal == ThermalLevel::Moderate) {
                if (in.adpfAvailable && canAdpf && in.workWindowObserved) {
                    d.next = SchedulerState::AdpfActive;
                    d.createAdpf = !in.adpfSessionActive;
                } else if (in.adpfSessionActive) {
                    d.next = SchedulerState::AdpfActive;
                } else {
                    d.next = SchedulerState::BaselineMonitoring;
                    d.resetBaseline = true;
                }
            }
            break;

        case SchedulerState::RegressionRecovery:
            if (in.nowNs >= in.cooldownUntilNs) {
                if (in.adpfAvailable && canAdpf && in.workWindowObserved) {
                    d.next = SchedulerState::AdpfActive;
                    d.createAdpf = !in.adpfSessionActive;
                } else if (affinityEligible(in)) {
                    // Legacy backend (no ADPF): retry the affinity trial once
                    // cooldown expired, bounded by the failure budget inside
                    // affinityEligible(). Modern backend with a live ADPF
                    // session never reaches here (handled above).
                    d.next = SchedulerState::AffinityEvaluation;
                    d.applyAffinity = true;
                } else {
                    d.next = SchedulerState::Optimized;
                }
            }
            break;

        default:
            break;
    }
    return d;
}

}  // namespace xoyo_perf
