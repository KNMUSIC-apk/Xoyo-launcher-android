// Pure frame-time statistics. No platform (Android / POSIX) dependencies so the
// math can be unit tested on the host. All durations are nanoseconds; statistics
// are reported in milliseconds / FPS as double.
#pragma once

#include <cstddef>
#include <cstdint>

namespace xoyo_perf {

struct FrameSample {
    int64_t intervalNs = -1;     // beforeSwap(n) - beforeSwap(n-1); -1 unknown
    int64_t workElapsedNs = -1;  // afterSwap(n-1) -> beforeSwap(n); -1 unknown
    int64_t workCpuNs = -1;      // CLOCK_THREAD_CPUTIME_ID delta over the work window; -1 unknown
    int64_t swapBlockNs = -1;    // beforeSwap(n-1) -> afterSwap(n-1); -1 unknown
    int64_t timestampNs = -1;    // monotonic timestamp of the sample (beforeSwap time)
};

// Validity ranges used to reject torn/invalid samples read from the lock-free ring.
bool isSampleSane(const FrameSample& s);

struct FrameStatistics {
    uint64_t sampleCount = 0;
    uint64_t workSampleCount = 0;
    double avgFps = 0.0;             // samples / total observed interval time
    double avgIntervalMs = 0.0;
    double medianIntervalMs = 0.0;
    double p90IntervalMs = 0.0;
    double p95IntervalMs = 0.0;
    double p99IntervalMs = 0.0;
    double onePercentLowFps = 0.0;   // 1000 / mean(slowest 1% frame times in ms)
    double avgWorkElapsedMs = 0.0;
    double avgWorkCpuMs = 0.0;
    double intervalVarianceMs2 = 0.0;
    uint64_t stutterCount = 0;       // intervals strictly greater than 50 ms
};

// Computes statistics over samples (in any order). Invalid samples are skipped.
// Sorting happens on a scratch copy; callers must not invoke this on the render thread.
FrameStatistics computeFrameStatistics(const FrameSample* samples, size_t count);

}  // namespace xoyo_perf
