#include "ThermalMonitor.h"

#include <algorithm>

namespace xoyo_perf {
namespace {
int32_t clampStatus(int32_t s) {
    if (s < -1) return -1;
    if (s > static_cast<int32_t>(ThermalLevel::Shutdown)) {
        return static_cast<int32_t>(ThermalLevel::Shutdown);
    }
    return s;
}
}  // namespace

void ThermalMonitor::setStatus(int32_t androidStatus, int64_t nowMonoNs) {
    int32_t effective = effective_.load(std::memory_order_acquire);
    int32_t raw = raw_.load(std::memory_order_acquire);
    int64_t betterSince = betterSinceNs_.load(std::memory_order_acquire);
    // Finalize a completed improvement hold before processing the new status so
    // comparisons always run against the currently effective level.
    if (effective >= 0 && betterSince >= 0 && raw >= 0 && raw < effective &&
        nowMonoNs - betterSince >= kRecoveryHoldNs) {
        effective = raw;
        betterSince = -1;
        effective_.store(effective, std::memory_order_release);
        betterSinceNs_.store(betterSince, std::memory_order_release);
    }
    int32_t status = clampStatus(androidStatus);
    raw_.store(status, std::memory_order_release);
    if (status < 0) {
        // Unknown reports never erase the last known effective level; they only
        // matter before the first real report (effective stays Unknown).
        return;
    }
    if (effective < 0 || status >= effective) {
        // First report, or worsening/equal: apply immediately, cancel recovery.
        effective_.store(status, std::memory_order_release);
        betterSinceNs_.store(-1, std::memory_order_release);
        return;
    }
    // Improvement: start/continue the stability hold.
    if (betterSince < 0) betterSinceNs_.store(nowMonoNs, std::memory_order_release);
}

ThermalLevel ThermalMonitor::effectiveLevel(int64_t nowMonoNs) const {
    const int32_t effective = effective_.load(std::memory_order_acquire);
    if (effective < 0) return ThermalLevel::Unknown;
    const int32_t raw = raw_.load(std::memory_order_acquire);
    const int64_t betterSince = betterSinceNs_.load(std::memory_order_acquire);
    if (betterSince >= 0 && raw >= 0 && raw < effective &&
        nowMonoNs - betterSince >= kRecoveryHoldNs) {
        return static_cast<ThermalLevel>(raw);
    }
    return static_cast<ThermalLevel>(effective);
}

bool ThermalMonitor::allowsAffinity(int64_t nowMonoNs) const {
    ThermalLevel lvl = effectiveLevel(nowMonoNs);
    return lvl == ThermalLevel::None || lvl == ThermalLevel::Light;
}

bool ThermalMonitor::allowsAdpf(int64_t nowMonoNs) const {
    ThermalLevel lvl = effectiveLevel(nowMonoNs);
    if (lvl == ThermalLevel::Unknown) return true;  // ADPF is framework-managed
    return lvl <= ThermalLevel::Severe;
}

}  // namespace xoyo_perf
