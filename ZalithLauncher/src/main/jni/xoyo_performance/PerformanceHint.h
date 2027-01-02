// Android Performance Hint (ADPF) wrapper via dlopen/dlsym.
//
// The NDK performance hint symbols (API 31+) are resolved from libandroid.so at
// runtime, so this library keeps working on older Android versions without a
// hard dependency: initialize() simply reports unavailable there. No symbol is
// linked directly and no reflection/hidden API is involved.
//
// Thread safety: create/close/update run on the control thread; reportWork()
// runs on the render thread and is guarded by an atomic refcount so a session
// is never used after it was closed.
#pragma once

#include <atomic>
#include <cstddef>
#include <cstdint>
#include <mutex>

namespace xoyo_perf {

class PerformanceHintManager {
public:
    PerformanceHintManager() = default;
    PerformanceHintManager(const PerformanceHintManager&) = delete;
    PerformanceHintManager& operator=(const PerformanceHintManager&) = delete;

    // One-time dlopen + symbol resolution. Returns false when ADPF is
    // unavailable on this device/Android version. Never retries.
    bool initialize();

    bool isAvailable() const { return available_.load(std::memory_order_acquire); }
    bool hasSession() const { return session_.load(std::memory_order_acquire) != nullptr; }

    // Preferred sustained frame interval in ns (display refresh based), or 0
    // when unknown.
    int64_t preferredUpdateRateNanos();

    // Creates a session for the given verified thread IDs. Any existing session
    // is closed first. Target is clamped to a sane range.
    bool createSession(const int32_t* tids, size_t count, int64_t targetDurationNs);

    // Closes the current session (waiting for in-flight reports to finish).
    void closeSession();

    void updateTarget(int64_t targetDurationNs);

    // Reports one work chunk duration. Callable from the render thread; a
    // cheap no-op when there is no session.
    void reportWork(int64_t actualDurationNs);

private:
    void drainReporters();

    void* handle_ = nullptr;   // dlopen handle (intentionally never dlclose'd)
    void* manager_ = nullptr;  // APerformanceHintManager*

    using GetManagerFn = void* (*)();
    using CreateSessionFn = void* (*)(const void*, const int32_t*, size_t, int64_t);
    using UpdateTargetFn = void (*)(void*, int64_t);
    using ReportFn = void (*)(void*, int64_t);
    using PreferredRateFn = int64_t (*)(const void*);
    using CloseSessionFn = void (*)(void*);

    GetManagerFn getManager_ = nullptr;
    CreateSessionFn createSession_ = nullptr;
    UpdateTargetFn updateTarget_ = nullptr;
    ReportFn reportWork_ = nullptr;
    PreferredRateFn preferredRate_ = nullptr;
    CloseSessionFn closeSession_ = nullptr;

    std::atomic<void*> session_{nullptr};
    std::atomic<int> reporters_{0};
    std::atomic<bool> available_{false};
    bool triedInit_ = false;  // control-thread only (guarded by mutex_)
    std::mutex mutex_;        // serializes create/close/init
};

}  // namespace xoyo_perf
