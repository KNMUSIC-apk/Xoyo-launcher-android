#include "PerformanceHint.h"

#include <algorithm>
#include <dlfcn.h>
#include <thread>

namespace xoyo_perf {
namespace {
constexpr int64_t kMinTargetNs = 1'000'000LL;     // 1 ms
constexpr int64_t kMaxTargetNs = 100'000'000LL;   // 100 ms

int64_t clampTarget(int64_t v) {
    return std::clamp(v, kMinTargetNs, kMaxTargetNs);
}

template <typename Fn>
Fn sym(void* handle, const char* name) {
    return reinterpret_cast<Fn>(dlsym(handle, name));
}
}  // namespace

bool PerformanceHintManager::initialize() {
    std::lock_guard<std::mutex> lock(mutex_);
    if (triedInit_) return isAvailable();
    triedInit_ = true;

    handle_ = dlopen("libandroid.so", RTLD_NOW | RTLD_LOCAL);
    if (handle_ == nullptr) return false;

    getManager_ = sym<GetManagerFn>(handle_, "APerformanceHint_getManager");
    createSession_ = sym<CreateSessionFn>(handle_, "APerformanceHint_createSession");
    updateTarget_ = sym<UpdateTargetFn>(handle_, "APerformanceHint_updateTargetWorkDuration");
    reportWork_ = sym<ReportFn>(handle_, "APerformanceHint_reportActualWorkDuration");
    preferredRate_ = sym<PreferredRateFn>(handle_, "APerformanceHint_getPreferredUpdateRateNanos");
    closeSession_ = sym<CloseSessionFn>(handle_, "APerformanceHint_closeSession");

    if (getManager_ == nullptr || createSession_ == nullptr || reportWork_ == nullptr ||
        closeSession_ == nullptr) {
        return false;
    }
    manager_ = getManager_();
    if (manager_ == nullptr) return false;  // symbols exist but device has no ADPF
    available_.store(true, std::memory_order_release);
    return true;
}

int64_t PerformanceHintManager::preferredUpdateRateNanos() {
    if (!isAvailable() || preferredRate_ == nullptr || manager_ == nullptr) return 0;
    int64_t v = preferredRate_(manager_);
    if (v < kMinTargetNs || v > kMaxTargetNs) return 0;
    return v;
}

void PerformanceHintManager::drainReporters() {
    // Reporters only hold the refcount for the duration of one framework call,
    // so this converges almost immediately; the bound is purely defensive.
    for (int i = 0; i < 100000 && reporters_.load(std::memory_order_acquire) > 0; ++i) {
        std::this_thread::yield();
    }
}

bool PerformanceHintManager::createSession(const int32_t* tids, size_t count,
                                            int64_t targetDurationNs) {
    if (!isAvailable() || tids == nullptr || count == 0) return false;
    std::lock_guard<std::mutex> lock(mutex_);
    void* old = session_.exchange(nullptr, std::memory_order_acq_rel);
    if (old != nullptr) {
        drainReporters();
        closeSession_(old);
    }
    void* created = createSession_(manager_, tids, count, clampTarget(targetDurationNs));
    if (created == nullptr) return false;
    session_.store(created, std::memory_order_release);
    return true;
}

void PerformanceHintManager::closeSession() {
    std::lock_guard<std::mutex> lock(mutex_);
    void* old = session_.exchange(nullptr, std::memory_order_acq_rel);
    if (old != nullptr) {
        drainReporters();
        closeSession_(old);
    }
}

void PerformanceHintManager::updateTarget(int64_t targetDurationNs) {
    if (updateTarget_ == nullptr) return;
    void* s = session_.load(std::memory_order_acquire);
    if (s == nullptr) return;
    reporters_.fetch_add(1, std::memory_order_acq_rel);
    if (session_.load(std::memory_order_acquire) == s) {
        updateTarget_(s, clampTarget(targetDurationNs));
    }
    reporters_.fetch_sub(1, std::memory_order_acq_rel);
}

void PerformanceHintManager::reportWork(int64_t actualDurationNs) {
    // The framework rejects non-positive durations with EINVAL (+ error log),
    // so never forward them.
    if (reportWork_ == nullptr || actualDurationNs <= 0) return;
    void* s = session_.load(std::memory_order_acquire);
    if (s == nullptr) return;
    reporters_.fetch_add(1, std::memory_order_acq_rel);
    if (session_.load(std::memory_order_acquire) == s) {
        reportWork_(s, actualDurationNs);
    }
    reporters_.fetch_sub(1, std::memory_order_acq_rel);
}

}  // namespace xoyo_perf
