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
    // Finalize a completed improvement hold before processing the new status so
    // comparisons always run against the currently effective level.
    if (effective_ >= 0 && betterSinceNs_ >= 0 && raw_ >= 0 && raw_ < effective_ &&
        nowMonoNs - betterSinceNs_ >= kRecoveryHoldNs) {
        effective_ = raw_;
        betterSinceNs_ = -1;
    }
    int32_t status = clampStatus(androidStatus);
    raw_ = status;
    if (status < 0) {
        // Unknown reports never erase the last known effective level; they only
        // matter before the first real report (effective stays Unknown).
        return;
    }
    if (effective_ < 0 || status >= effective_) {
        // First report, or worsening/equal: apply immediately, cancel recovery.
        effective_ = status;
        betterSinceNs_ = -1;
        return;
    }
    // Improvement: start/continue the stability hold.
    if (betterSinceNs_ < 0) betterSinceNs_ = nowMonoNs;
}

ThermalLevel ThermalMonitor::effectiveLevel(int64_t nowMonoNs) const {
    if (effective_ < 0) return ThermalLevel::Unknown;
    if (betterSinceNs_ >= 0 && raw_ >= 0 && raw_ < effective_ &&
        nowMonoNs - betterSinceNs_ >= kRecoveryHoldNs) {
        return static_cast<ThermalLevel>(raw_);
    }
    return static_cast<ThermalLevel>(effective_);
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
