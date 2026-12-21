#include "FrameMonitor.h"

#include <algorithm>
#include <vector>

namespace xoyo_perf {
namespace {
constexpr int64_t kUnknown = -1;
}

void FrameMonitor::observeTid(int32_t tid) {
    if (tid <= 0) return;
    int32_t current = renderTid_.load(std::memory_order_relaxed);
    if (current != tid) {
        renderTid_.store(tid, std::memory_order_release);
        // New render thread: previous window anchors belong to another thread,
        // and any work-window evidence was gathered on the old thread.
        hasBefore_ = false;
        hasAfter_ = false;
        prevSwapBlockNs_ = kUnknown;
        workWindowSeen_.store(false, std::memory_order_relaxed);
    }
}

void FrameMonitor::pushSample(const FrameSample& s) {
    // Single producer: write the slot FIRST, then release-publish the new head.
    // (The previous fetch_add-before-write let the consumer observe the new
    // head while the slot was still being written -> torn samples.)
    uint32_t idx = head_.load(std::memory_order_relaxed);
    ring_[idx % kRingSize] = s;
    head_.store(idx + 1, std::memory_order_release);
    totalFrames_.fetch_add(1, std::memory_order_relaxed);
}

int64_t FrameMonitor::onSwapBefore(int64_t nowMonoNs, int64_t nowThreadCpuNs, int32_t tid) {
    if (anchorsResetRequested_.exchange(false, std::memory_order_acq_rel)) {
        hasBefore_ = false;
        hasAfter_ = false;
        prevSwapBlockNs_ = kUnknown;
        workWindowSeen_.store(false, std::memory_order_relaxed);
    }
    observeTid(tid);

    int64_t workCpu = kUnknown;
    if (hasBefore_ && hasAfter_ && nowMonoNs > lastBeforeMono_ && nowMonoNs > lastAfterMono_) {
        FrameSample s;
        s.intervalNs = nowMonoNs - lastBeforeMono_;
        s.workElapsedNs = nowMonoNs - lastAfterMono_;
        int64_t cpuDelta = nowThreadCpuNs - lastAfterCpu_;
        s.workCpuNs = cpuDelta >= 0 ? cpuDelta : kUnknown;
        s.swapBlockNs = prevSwapBlockNs_;
        s.timestampNs = nowMonoNs;
        if (isSampleSane(s)) {
            pushSample(s);
            workWindowSeen_.store(true, std::memory_order_relaxed);
            // ADPF gets CPU-busy time, never wall time: the elapsed window may
            // contain limiter sleeps and GPU stalls that are not CPU work.
            workCpu = s.workCpuNs;
        }
    }

    lastBeforeMono_ = nowMonoNs;
    lastBeforeCpu_ = nowThreadCpuNs;
    hasBefore_ = true;
    return workCpu;
}

void FrameMonitor::onSwapAfter(int64_t nowMonoNs, int64_t nowThreadCpuNs, int32_t tid) {
    if (anchorsResetRequested_.exchange(false, std::memory_order_acq_rel)) {
        hasBefore_ = false;
        hasAfter_ = false;
        prevSwapBlockNs_ = kUnknown;
    }
    observeTid(tid);
    if (hasBefore_ && nowMonoNs >= lastBeforeMono_) {
        prevSwapBlockNs_ = nowMonoNs - lastBeforeMono_;
    }
    lastAfterMono_ = nowMonoNs;
    lastAfterCpu_ = nowThreadCpuNs;
    hasAfter_ = true;
}

void FrameMonitor::onFrameBoundary(int64_t nowMonoNs, int64_t nowThreadCpuNs, int32_t tid) {
    if (anchorsResetRequested_.exchange(false, std::memory_order_acq_rel)) {
        hasBefore_ = false;
        hasAfter_ = false;
        prevSwapBlockNs_ = kUnknown;
    }
    observeTid(tid);
    if (hasBefore_ && nowMonoNs > lastBeforeMono_) {
        FrameSample s;
        s.intervalNs = nowMonoNs - lastBeforeMono_;
        s.workElapsedNs = kUnknown;  // presentation happens inside the Vulkan loader
        s.workCpuNs = kUnknown;
        s.swapBlockNs = kUnknown;
        s.timestampNs = nowMonoNs;
        if (isSampleSane(s)) pushSample(s);
    }
    lastBeforeMono_ = nowMonoNs;
    lastBeforeCpu_ = nowThreadCpuNs;
    hasBefore_ = true;
}

void FrameMonitor::resetAnchors() {
    // Producer may be on another thread; the flag is consumed at its next hook
    // call. When paused, presenting has stopped, so the next frame re-anchors.
    anchorsResetRequested_.store(true, std::memory_order_release);
}

size_t FrameMonitor::copySince(int64_t sinceNs, FrameSample* out, size_t maxCount) const {
    if (out == nullptr || maxCount == 0) return 0;
    const uint32_t head = head_.load(std::memory_order_acquire);
    // totalFrames_ is incremented AFTER the head store, so it can lag head by
    // at most the in-flight sample: visible undercounts by <=1 transiently,
    // never overcounts (which would make begin wrap to a huge index).
    const uint32_t total = totalFrames_.load(std::memory_order_relaxed);
    const uint32_t visible = total < static_cast<uint32_t>(kRingSize)
                                 ? total
                                 : static_cast<uint32_t>(kRingSize);
    const uint32_t begin = head - visible;  // wraps consistently with head
    size_t copied = 0;
    for (uint32_t i = begin; i != head && copied < maxCount; ++i) {
        const FrameSample& s = ring_[i % kRingSize];
        if (s.timestampNs >= sinceNs) out[copied++] = s;
    }
    return copied;
}

FrameStatistics FrameMonitor::snapshotSince(int64_t sinceNs) const {
    // Runs on the control thread only; allocation here is expected and bounded.
    std::vector<FrameSample> buffer(kRingSize);
    size_t n = copySince(sinceNs, buffer.data(), buffer.size());
    return computeFrameStatistics(buffer.data(), n);
}

}  // namespace xoyo_perf
