// Adaptive CPU affinity for the verified Minecraft render thread.
//
// Safety contract:
//  - The original affinity mask of the target thread is captured BEFORE the
//    first change and is never overwritten by a later (already narrowed) mask.
//  - Applied masks are always a subset of the original mask (never widened
//    beyond what the system originally allowed this thread).
//  - sched_setaffinity is always called with an explicit TID, never pid 0, so
//    the calling (control) thread is never scoped by accident.
//  - Changes happen only on scheduling-policy transitions (control thread),
//    never per frame. Every failure is reported once to the caller via the
//    return value + lastErrno(); there is no retry loop here.
#pragma once

#include <cstdint>
#include <sched.h>

namespace xoyo_perf {

class CpuAffinityManager {
public:
    // Pure helper: desired & original (when original != 0) & onlyMask.
    static uint64_t sanitizeMask(uint64_t desired, uint64_t original, uint64_t onlyMask);
    // Pure helper: converts a <=64-bit mask to cpu_set_t. False when mask is 0
    // or any bit is outside CPU_SETSIZE.
    static bool maskToCpuSet(uint64_t mask, cpu_set_t* out);
    // Pure helper: reads a thread affinity mask (bits 0..63). False on error.
    static bool readMask(int32_t tid, uint64_t& outMask);

    // Captures the original mask of tid. Idempotent: a second call keeps the
    // first captured mask. Returns false when the mask cannot be read.
    bool saveOriginal(int32_t tid);

    // Applies desiredMask (sanitized against the saved original) to tid and
    // verifies with a read-back. Requires saveOriginal() first.
    bool applyMask(int32_t tid, uint64_t desiredMask);

    // Restores the saved original mask on tid. A dead thread (ESRCH) counts as
    // restored. Returns false on other errors (state is kept for a later retry
    // by the caller, never spun on here).
    bool restoreOriginal(int32_t tid);

    // Forgets all saved state (used when the target thread identity changes,
    // so the next saveOriginal() captures the new thread's true original mask).
    void reset() {
        originalMask_ = 0;
        appliedMask_ = 0;
        hasOriginal_ = false;
        applied_ = false;
    }

    uint64_t originalMask() const { return originalMask_; }
    uint64_t appliedMask() const { return appliedMask_; }
    bool hasOriginal() const { return hasOriginal_; }
    bool isApplied() const { return applied_; }
    int32_t lastErrno() const { return lastErrno_; }

private:
    uint64_t originalMask_ = 0;
    uint64_t appliedMask_ = 0;
    bool hasOriginal_ = false;
    bool applied_ = false;
    int32_t lastErrno_ = 0;
};

}  // namespace xoyo_perf
