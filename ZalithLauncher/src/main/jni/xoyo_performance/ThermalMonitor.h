// Thermal-aware policy gating with hysteresis.
//
// Statuses mirror android.os.PowerManager THERMAL_STATUS_* values:
//   -1 unknown (API unavailable), 0 NONE, 1 LIGHT, 2 MODERATE, 3 SEVERE,
//   4 CRITICAL, 5 EMERGENCY, 6 SHUTDOWN.
//
// Rules:
//  - Worsening applies immediately.
//  - Improvement applies only after the better status has held continuously
//    for kRecoveryHoldNs (10 s), preventing oscillation near a threshold.
//  - Unknown means "not known to be cool": affinity is never allowed, ADPF
//    (which is itself thermal-aware inside the framework) still is.
#pragma once

#include <atomic>
#include <cstdint>

namespace xoyo_perf {

enum class ThermalLevel : int32_t {
    Unknown = -1,
    None = 0,
    Light = 1,
    Moderate = 2,
    Severe = 3,
    Critical = 4,
    Emergency = 5,
    Shutdown = 6,
};

class ThermalMonitor {
public:
    static constexpr int64_t kRecoveryHoldNs = 10LL * 1000 * 1000 * 1000;

    // nowMonoNs is a CLOCK_MONOTONIC reading supplied by the caller (host tests
    // inject synthetic time).
    void setStatus(int32_t androidStatus, int64_t nowMonoNs);

    ThermalLevel effectiveLevel(int64_t nowMonoNs) const;
    bool isKnown() const {
        return effective_.load(std::memory_order_acquire) !=
               static_cast<int32_t>(ThermalLevel::Unknown);
    }
    int32_t rawStatus() const { return raw_.load(std::memory_order_acquire); }

    bool allowsAffinity(int64_t nowMonoNs) const;
    bool allowsAdpf(int64_t nowMonoNs) const;

private:
    // Written by setStatus() on the lifecycle/main thread, read by
    // effectiveLevel() on the control thread: atomics only, never plain fields.
    std::atomic<int32_t> raw_{-1};
    std::atomic<int32_t> effective_{-1};
    std::atomic<int64_t> betterSinceNs_{-1};  // first time a better-than-effective status was seen
};

}  // namespace xoyo_perf
