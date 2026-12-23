#include "FrameStatistics.h"

#include <algorithm>
#include <cmath>
#include <vector>

namespace xoyo_perf {
namespace {

constexpr int64_t kMaxSaneNs = 10'000'000'000LL;  // 10 s
constexpr int64_t kStutterThresholdNs = 50'000'000LL;  // 50 ms

bool inSaneRange(int64_t v) { return v >= 0 && v <= kMaxSaneNs; }

// Nearest-rank percentile on an ascending-sorted copy, already in ms.
double percentileMs(const std::vector<double>& sortedMs, double p) {
    if (sortedMs.empty()) return 0.0;
    double rank = p * static_cast<double>(sortedMs.size() - 1);
    size_t lo = static_cast<size_t>(std::floor(rank));
    size_t hi = static_cast<size_t>(std::ceil(rank));
    if (lo == hi) return sortedMs[lo];
    double frac = rank - static_cast<double>(lo);
    return sortedMs[lo] * (1.0 - frac) + sortedMs[hi] * frac;
}

}  // namespace

bool isSampleSane(const FrameSample& s) {
    if (s.intervalNs <= 0 || !inSaneRange(s.intervalNs)) return false;
    if (s.workElapsedNs != -1 && !inSaneRange(s.workElapsedNs)) return false;
    if (s.workCpuNs != -1 && !inSaneRange(s.workCpuNs)) return false;
    if (s.swapBlockNs != -1 && !inSaneRange(s.swapBlockNs)) return false;
    // Work CPU time can never exceed the elapsed work window by much; allow slack
    // for clock granularity but reject clearly torn samples.
    if (s.workElapsedNs >= 0 && s.workCpuNs >= 0 &&
        s.workCpuNs > s.workElapsedNs + 2'000'000LL) {
        return false;
    }
    return true;
}

FrameStatistics computeFrameStatistics(const FrameSample* samples, size_t count) {
    FrameStatistics st;
    if (samples == nullptr || count == 0) return st;

    std::vector<double> intervalsMs;
    intervalsMs.reserve(count);
    double totalIntervalSec = 0.0;
    double workElapsedSum = 0.0;
    double workCpuSum = 0.0;

    for (size_t i = 0; i < count; ++i) {
        const FrameSample& s = samples[i];
        if (!isSampleSane(s)) continue;
        double intervalMs = static_cast<double>(s.intervalNs) / 1e6;
        intervalsMs.push_back(intervalMs);
        totalIntervalSec += static_cast<double>(s.intervalNs) / 1e9;
        if (s.intervalNs > kStutterThresholdNs) ++st.stutterCount;
        if (s.workElapsedNs >= 0 && s.workCpuNs >= 0) {
            workElapsedSum += static_cast<double>(s.workElapsedNs) / 1e6;
            workCpuSum += static_cast<double>(s.workCpuNs) / 1e6;
            ++st.workSampleCount;
        }
    }

    st.sampleCount = intervalsMs.size();
    if (st.sampleCount == 0) return st;

    double sumMs = 0.0;
    for (double v : intervalsMs) sumMs += v;
    st.avgIntervalMs = sumMs / static_cast<double>(st.sampleCount);
    if (totalIntervalSec > 0.0) {
        // Average FPS from total time, NOT the mean of instantaneous FPS values.
        st.avgFps = static_cast<double>(st.sampleCount) / totalIntervalSec;
    }

    std::sort(intervalsMs.begin(), intervalsMs.end());
    st.medianIntervalMs = percentileMs(intervalsMs, 0.50);
    st.p90IntervalMs = percentileMs(intervalsMs, 0.90);
    st.p95IntervalMs = percentileMs(intervalsMs, 0.95);
    st.p99IntervalMs = percentileMs(intervalsMs, 0.99);

    double varSum = 0.0;
    for (double v : intervalsMs) {
        double d = v - st.avgIntervalMs;
        varSum += d * d;
    }
    st.intervalVarianceMs2 = varSum / static_cast<double>(st.sampleCount);

    // 1% low: mean of the slowest 1% frame times (at least 1 frame), then 1000/meanMs.
    size_t worstCount = static_cast<size_t>((st.sampleCount + 99) / 100);
    if (worstCount == 0) worstCount = 1;
    if (worstCount > intervalsMs.size()) worstCount = intervalsMs.size();
    double worstSum = 0.0;
    for (size_t i = 0; i < worstCount; ++i) {
        worstSum += intervalsMs[intervalsMs.size() - 1 - i];
    }
    double worstMeanMs = worstSum / static_cast<double>(worstCount);
    if (worstMeanMs > 0.0) st.onePercentLowFps = 1000.0 / worstMeanMs;

    if (st.workSampleCount > 0) {
        st.avgWorkElapsedMs = workElapsedSum / static_cast<double>(st.workSampleCount);
        st.avgWorkCpuMs = workCpuSum / static_cast<double>(st.workSampleCount);
    }
    return st;
}

}  // namespace xoyo_perf
