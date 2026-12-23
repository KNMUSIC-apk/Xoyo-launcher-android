#include "CpuAffinity.h"

#include <cerrno>

namespace xoyo_perf {
namespace {
// Masks track CPUs 0..63 (see CpuTopology.h); cpu_set_t itself can hold more,
// but 64 is the widest mask this scheduler ever constructs.
constexpr int kTrackedBits = 64;
}  // namespace

uint64_t CpuAffinityManager::sanitizeMask(uint64_t desired, uint64_t original, uint64_t onlyMask) {
    uint64_t mask = desired;
    if (original != 0) mask &= original;
    mask &= onlyMask;
    return mask;
}

bool CpuAffinityManager::maskToCpuSet(uint64_t mask, cpu_set_t* out) {
    if (out == nullptr || mask == 0) return false;
    CPU_ZERO(out);
    for (int i = 0; i < kTrackedBits; ++i) {
        if (mask & (1ULL << i)) {
            if (i >= CPU_SETSIZE) return false;
            CPU_SET(i, out);
        }
    }
    return true;
}

bool CpuAffinityManager::readMask(int32_t tid, uint64_t& outMask) {
    if (tid <= 0) return false;
    cpu_set_t set;
    CPU_ZERO(&set);
    if (sched_getaffinity(tid, sizeof(set), &set) != 0) return false;
    uint64_t mask = 0;
    for (int i = 0; i < kTrackedBits; ++i) {
        if (CPU_ISSET(i, &set)) mask |= (1ULL << i);
    }
    outMask = mask;
    return true;
}

bool CpuAffinityManager::saveOriginal(int32_t tid) {
    if (hasOriginal_) return true;  // never overwrite the true original mask
    uint64_t mask = 0;
    if (!readMask(tid, mask)) {
        lastErrno_ = errno;
        return false;
    }
    originalMask_ = mask;
    hasOriginal_ = true;
    return true;
}

bool CpuAffinityManager::applyMask(int32_t tid, uint64_t desiredMask) {
    if (!hasOriginal_ || tid <= 0) {
        lastErrno_ = EINVAL;
        return false;
    }
    uint64_t target = sanitizeMask(desiredMask, originalMask_, ~0ULL);
    if (target == 0) {
        lastErrno_ = EINVAL;
        return false;
    }
    cpu_set_t set;
    if (!maskToCpuSet(target, &set)) {
        lastErrno_ = EINVAL;
        return false;
    }
    if (sched_setaffinity(tid, sizeof(set), &set) != 0) {
        lastErrno_ = errno;
        return false;
    }
    // The mask HAS changed now. Record that before verification: if the
    // read-back fails we must still be able to restore (all restore paths gate
    // on isApplied()); returning false with applied_==false here previously
    // left the thread restricted with no path back to its original mask.
    applied_ = true;
    appliedMask_ = target;
    uint64_t actual = 0;
    if (!readMask(tid, actual)) {
        lastErrno_ = errno;
        restoreOriginal(tid);  // best effort; applied_ stays true if this fails
        return false;
    }
    appliedMask_ = actual;
    return true;
}

bool CpuAffinityManager::restoreOriginal(int32_t tid) {
    if (!applied_) return true;
    if (!hasOriginal_ || tid <= 0) {
        applied_ = false;
        appliedMask_ = 0;
        return true;
    }
    cpu_set_t set;
    if (!maskToCpuSet(originalMask_, &set)) {
        lastErrno_ = EINVAL;
        return false;
    }
    if (sched_setaffinity(tid, sizeof(set), &set) != 0) {
        lastErrno_ = errno;
        if (errno == ESRCH) {
            // Thread is gone; nothing left to restore.
            applied_ = false;
            appliedMask_ = 0;
            return true;
        }
        return false;
    }
    applied_ = false;
    appliedMask_ = 0;
    return true;
}

}  // namespace xoyo_perf
