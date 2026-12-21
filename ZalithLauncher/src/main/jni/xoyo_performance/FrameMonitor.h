// Lock-free (single-producer) frame-time monitor.
//
// The render thread calls onSwapBefore/onSwapAfter (or onFrameBoundary on the
// pure-Vulkan path) with monotonic + thread-CPU timestamps. Samples go into a
// preallocated SPSC ring buffer: the producer only does integer math and one
// atomic increment; the control thread copies and analyzes snapshots. No heap
// allocation, file I/O, logging or locking happens on the producer side.
//
// Work-window definition (honest ADPF semantics): the work of frame N is the
// elapsed time between afterSwap(N-1) and beforeSwap(N). The blocking time
// inside the previous present call (GPU wait / vsync / eglSwapBuffers blocking)
// is therefore excluded from the work duration and reported separately as
// swapBlockNs. The window may still contain intentional pacing sleeps of a
// capped game loop; workCpuNs (thread CPU time over the same window) is kept
// as an independent signal for the scheduler's own evaluation.
#pragma once

#include <array>
#include <atomic>
#include <cstdint>

#include "FrameStatistics.h"

namespace xoyo_perf {

class FrameMonitor {
public:
    static constexpr size_t kRingSize = 8192;

    FrameMonitor() = default;
    FrameMonitor(const FrameMonitor&) = delete;
    FrameMonitor& operator=(const FrameMonitor&) = delete;

    // Producer (render thread). Returns the completed work-elapsed duration of
    // the previous frame in nanoseconds, or -1 when not measurable yet. The
    // facade uses the returned value for ADPF reporting.
    int64_t onSwapBefore(int64_t nowMonoNs, int64_t nowThreadCpuNs, int32_t tid);
    void onSwapAfter(int64_t nowMonoNs, int64_t nowThreadCpuNs, int32_t tid);
    // Vulkan present path: frame boundary only (interval recorded, work unknown).
    void onFrameBoundary(int64_t nowMonoNs, int64_t nowThreadCpuNs, int32_t tid);

    // Drops window anchors (pause/resume, thread replacement). Safe to call from
    // the control thread while the producer is idle; the producer re-anchors on
    // its next calls. Ring contents are kept; consumers filter by timestamp.
    void resetAnchors();

    int32_t renderTid() const { return renderTid_.load(std::memory_order_acquire); }
    uint64_t totalFrames() const { return totalFrames_.load(std::memory_order_relaxed); }

    // Consumer (control thread): copies samples with timestampNs >= sinceNs and
    // computes statistics off the render thread. The returned sample count can
    // be smaller than the ring window if the producer lapped the consumer; torn
    // samples are rejected by isSampleSane().
    FrameStatistics snapshotSince(int64_t sinceNs) const;

    // Copies the raw window into out (capacity maxCount) and returns the count.
    // Used by snapshotSince; also handy for tests.
    size_t copySince(int64_t sinceNs, FrameSample* out, size_t maxCount) const;

private:
    void observeTid(int32_t tid);
    void pushSample(const FrameSample& s);

    std::array<FrameSample, kRingSize> ring_{};
    std::atomic<uint64_t> head_{0};  // monotonic write index (producer-owned)

    // Producer-thread-only window anchors (render thread calls are serialized by
    // the game loop itself). resetAnchors() from another thread is only invoked
    // while paused/shutdown when the producer is not presenting.
    bool hasBefore_ = false;
    bool hasAfter_ = false;
    int64_t lastBeforeMono_ = 0;
    int64_t lastBeforeCpu_ = 0;
    int64_t lastAfterMono_ = 0;
    int64_t lastAfterCpu_ = 0;
    int64_t prevSwapBlockNs_ = -1;

    std::atomic<int32_t> renderTid_{0};
    std::atomic<uint64_t> totalFrames_{0};
    std::atomic<bool> anchorsResetRequested_{false};
};

}  // namespace xoyo_perf
