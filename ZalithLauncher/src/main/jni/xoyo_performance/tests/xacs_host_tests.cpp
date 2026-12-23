// Host-side unit tests for the pure XACS logic (no Android SDK required).
//
// Build & run (from the repository root):
//   g++ -std=c++17 -O1 -I ZalithLauncher/src/main/jni/xoyo_performance \
//       ZalithLauncher/src/main/jni/xoyo_performance/FrameStatistics.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/FrameMonitor.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/ThreadRegistry.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/CpuTopology.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/CpuAffinity.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/ThermalMonitor.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/AdaptiveScheduler.cpp \
//       ZalithLauncher/src/main/jni/xoyo_performance/tests/xacs_host_tests.cpp \
//       -o /tmp/xacs_host_tests && /tmp/xacs_host_tests
//
// The Android-specific files (XoyoPerformance.cpp, PerformanceHint.cpp,
// PerformanceJNI.cpp) are intentionally excluded: they need the NDK.

#include <cmath>
#include <cstdio>
#include <map>
#include <string>
#include <vector>

#include <unistd.h>

#include "AdaptiveScheduler.h"
#include "CpuAffinity.h"
#include "CpuTopology.h"
#include "FrameMonitor.h"
#include "FrameStatistics.h"
#include "ThermalMonitor.h"
#include "ThreadRegistry.h"
#include "../../ctxbridges/xlpe_policy.h"

using namespace xoyo_perf;

static int g_pass = 0;
static int g_fail = 0;

#define CHECK(cond, msg)                                                        \
    do {                                                                        \
        if (cond) {                                                             \
            ++g_pass;                                                           \
        } else {                                                                \
            ++g_fail;                                                           \
            std::printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, msg);           \
        }                                                                       \
    } while (0)

static bool approx(double a, double b, double eps = 1e-6) {
    return std::fabs(a - b) <= eps + 1e-9 * std::fabs(b);
}

static int64_t msNs(int64_t ms) { return ms * 1'000'000LL; }
static int64_t secNs(int64_t s) { return s * 1'000'000'000LL; }

// ---------------------------------------------------------------- topology --
static void testParseCpuList() {
    CHECK(parseCpuListMask("0-7") == 0xFF, "range 0-7");
    CHECK(parseCpuListMask("0,2,4-5") == (1ULL | 4ULL | 16ULL | 32ULL), "list with range");
    CHECK(parseCpuListMask("0,3,5") == (1ULL | 8ULL | 32ULL), "non-contiguous ids");
    CHECK(parseCpuListMask("") == 0, "empty string");
    CHECK(parseCpuListMask(" 0-3 \n") == 0xF, "whitespace tolerated");
    CHECK(parseCpuListMask("5-2") == 0, "reversed range skipped");
    CHECK(parseCpuListMask("a-b") == 0, "malformed skipped");
    CHECK(parseCpuListMask("3") == 8ULL, "single id");
    CHECK((parseCpuListMask("0-99") & (1ULL << 63)) != 0, "bit63 set for clamped range");
    CHECK(parseCpuListMask("0-99") == ~0ULL, "huge range clamps to all 64 bits");
    CHECK(parseCpuListMask("64") == 0, "id 64 ignored");
    long v = -1;
    CHECK(parseIntValue("1024\n", v) && v == 1024, "parse int with newline");
    CHECK(!parseIntValue("abc", v), "parse int rejects garbage");
    CHECK(!parseIntValue("", v), "parse int rejects empty");
}

static std::map<std::string, std::string> makeFiles(
        const std::string& online, const std::string& possible,
        const std::map<int, int>& caps, const std::map<int, long>& freqs) {
    std::map<std::string, std::string> files;
    files["online"] = online;
    files["possible"] = possible;
    for (auto& kv : caps) files["cpu" + std::to_string(kv.first) + "/capacity"] = std::to_string(kv.second) + "\n";
    for (auto& kv : freqs) files["cpu" + std::to_string(kv.first) + "/cpufreq/cpuinfo_max_freq"] = std::to_string(kv.second) + "\n";
    return files;
}

static void testTopology() {
    {   // Homogeneous 4-core, all capacity known -> HIGH, single cluster.
        auto files = makeFiles("0-3", "0-3", {{0, 1024}, {1, 1024}, {2, 1024}, {3, 1024}}, {});
        auto topo = buildTopology(files, 0xF);
        CHECK(topo.confidence == TopologyConfidence::High, "homogeneous confidence HIGH");
        CHECK(topo.homogeneous, "homogeneous flag");
        CHECK(topo.clusters.size() == 1, "homogeneous single cluster");
        CHECK(topo.perfMask == 0xF, "homogeneous perfMask == allowed");
    }
    {   // 1+3+4 DynamIQ style.
        auto files = makeFiles("0-7", "0-7",
                               {{0, 1024}, {1, 768}, {2, 768}, {3, 768},
                                {4, 448}, {5, 448}, {6, 448}, {7, 448}}, {});
        auto topo = buildTopology(files, 0xFF);
        CHECK(topo.confidence == TopologyConfidence::High, "1+3+4 HIGH");
        CHECK(!topo.homogeneous, "1+3+4 not homogeneous");
        CHECK(topo.clusters.size() == 3, "1+3+4 three clusters");
        CHECK(topo.clusters[0].cpus.size() == 1 && topo.clusters[0].cpus[0] == 0, "prime cluster = cpu0");
        CHECK(topo.perfMask == 0xF, "1+3+4 perfMask = prime+perf (0b1111)");
    }
    {   // Missing capacity, frequency only -> MEDIUM, freq clusters.
        auto files = makeFiles("0-7", "0-7", {},
                               {{0, 2800000}, {1, 2400000}, {2, 2400000}, {3, 2400000},
                                {4, 1600000}, {5, 1600000}, {6, 1600000}, {7, 1600000}});
        auto topo = buildTopology(files, 0xFF);
        CHECK(topo.confidence == TopologyConfidence::Medium, "freq-only MEDIUM");
        CHECK(topo.clusters.size() == 3, "freq-only three clusters");
        CHECK(topo.perfMask == 0xF, "freq-only perfMask excludes little cluster");
    }
    {   // No topology data at all -> LOW single cluster fallback.
        auto files = makeFiles("0-5", "0-5", {}, {});
        auto topo = buildTopology(files, 0x3F);
        CHECK(topo.confidence == TopologyConfidence::Low, "no data LOW");
        CHECK(topo.homogeneous, "no data treated homogeneous (affinity no-op)");
        CHECK(topo.perfMask == 0x3F, "no data perfMask = online&allowed");
    }
    {   // Offline CPU with the highest capacity must not enter perfMask/clusters.
        auto files = makeFiles("0-3,5", "0-7",
                               {{0, 768}, {1, 768}, {2, 768}, {3, 768},
                                {4, 1024}, {5, 448}, {6, 448}, {7, 448}}, {});
        auto topo = buildTopology(files, 0xFF);
        CHECK(topo.clusters.size() == 2, "offline cpu excluded from clusters");
        CHECK(topo.perfMask == 0xF, "offline prime excluded, perf = 0-3");
    }
    {   // Allowed-mask restriction wins over perfMask.
        auto files = makeFiles("0-7", "0-7",
                               {{0, 1024}, {1, 768}, {2, 768}, {3, 768},
                                {4, 448}, {5, 448}, {6, 448}, {7, 448}}, {});
        auto topo = buildTopology(files, 0x7 /* cpus 0-2 allowed */);
        CHECK(topo.perfMask == 0x7, "perfMask restricted by allowed mask");
    }
    {   // Empty sysfs: masks fall back to allowed, LOW confidence.
        auto topo = buildTopology({}, 0xFF);
        CHECK(topo.confidence == TopologyConfidence::Low, "empty sysfs LOW");
        CHECK(topo.perfMask == 0xFF, "empty sysfs perfMask falls back to allowed");
    }
}

static void testAffinityHelpers() {
    CHECK(CpuAffinityManager::sanitizeMask(0xFF, 0x3F, 0xFF) == 0x3F, "sanitize intersects original");
    CHECK(CpuAffinityManager::sanitizeMask(0xFF, 0, 0x0F) == 0x0F, "sanitize without original");
    CHECK(CpuAffinityManager::sanitizeMask(0xF0, 0xFF, 0xFF) == 0xF0, "sanitize keeps desired subset");
    cpu_set_t set;
    CHECK(CpuAffinityManager::maskToCpuSet(0, &set) == false, "zero mask rejected");
    CHECK(CpuAffinityManager::maskToCpuSet(1ULL << 5, &set) && CPU_ISSET(5, &set), "bit 5 set");
    uint64_t mask = 0;
    CHECK(CpuAffinityManager::readMask(static_cast<int32_t>(getpid()), mask) && mask != 0,
          "readMask(self) works on Linux");
}

// ------------------------------------------------------------ thread registry --
static void testThreadRegistry() {
    // Field 3 is "R", starttime is field 22 => the 20th token after ')'.
    std::string stat = "42 (Render Thread) R 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 987654 20 21\n";
    CHECK(parseThreadStatStartTime(stat) == 987654, "parse starttime field 22");
    std::string weird = "7 (pthread) R 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 555 20\n";
    CHECK(parseThreadStatStartTime(weird) == 555, "parse starttime with parens in comm");
    CHECK(parseThreadStatStartTime("garbage") == 0, "malformed stat -> 0");
    CHECK(parseThreadStatStartTime("1 (x) R 1 2") == 0, "short stat -> 0");
    uint64_t selfTicks = readThreadStartTimeTicks(static_cast<int32_t>(getpid()));
    CHECK(selfTicks > 0, "readThreadStartTimeTicks(self) > 0");
    ThreadRegistry reg;
    CHECK(reg.observe(static_cast<int32_t>(getpid())), "first observe registers");
    CHECK(!reg.observe(static_cast<int32_t>(getpid())), "same identity no change");
    CHECK(reg.current().generation == 1, "generation starts at 1");
}

// ------------------------------------------------------------------ thermal --
static void testThermal() {
    ThermalMonitor tm;
    const int64_t t0 = secNs(1000);
    CHECK(tm.effectiveLevel(t0) == ThermalLevel::Unknown, "thermal initially unknown");
    tm.setStatus(0, t0);  // NONE
    CHECK(tm.effectiveLevel(t0) == ThermalLevel::None, "NONE effective");
    tm.setStatus(3, t0 + secNs(1));  // SEVERE: immediate
    CHECK(tm.effectiveLevel(t0 + secNs(1)) == ThermalLevel::Severe, "worsening applies immediately");
    tm.setStatus(0, t0 + secNs(2));  // NONE again: improvement must hold 10 s
    CHECK(tm.effectiveLevel(t0 + secNs(2) + secNs(5)) == ThermalLevel::Severe,
          "improvement held back during hysteresis window");
    CHECK(tm.effectiveLevel(t0 + secNs(2) + secNs(11)) == ThermalLevel::None,
          "improvement effective after 10 s hold");
    tm.setStatus(6, t0 + secNs(20));  // SHUTDOWN
    tm.setStatus(99, t0 + secNs(21));  // clamped to SHUTDOWN
    CHECK(tm.effectiveLevel(t0 + secNs(21)) == ThermalLevel::Shutdown, "status clamped to SHUTDOWN");
}

// --------------------------------------------------------------- statistics --
static FrameSample makeSample(double intervalMs, double workMs) {
    FrameSample s;
    s.intervalNs = static_cast<int64_t>(intervalMs * 1'000'000.0);
    s.workElapsedNs = workMs >= 0 ? static_cast<int64_t>(workMs * 1'000'000.0) : -1;
    s.workCpuNs = workMs >= 0 ? static_cast<int64_t>(workMs * 500'000.0) : -1;
    s.swapBlockNs = msNs(2);
    s.timestampNs = 0;
    return s;
}

static void testStatistics() {
    {   // 600 samples at 16.7 ms -> avg FPS = 600 / 10.02 s ~= 59.88
        std::vector<FrameSample> v;
        for (int i = 0; i < 600; ++i) v.push_back(makeSample(16.7, 10));
        auto st = computeFrameStatistics(v.data(), v.size());
        CHECK(st.sampleCount == 600, "stats sample count");
        CHECK(approx(st.avgFps, 600.0 / 10.02, 0.05), "avgFps from total time");
        CHECK(approx(st.medianIntervalMs, 16.7, 0.001), "median interval");
        CHECK(approx(st.p95IntervalMs, 16.7, 0.001), "p95 interval");
        CHECK(approx(st.avgWorkElapsedMs, 10.0, 0.001), "avg work elapsed");
        CHECK(st.onePercentLowFps > 59.0 && st.onePercentLowFps < 61.0, "1% low near avg for flat series");
    }
    {   // 90x10ms + 10x100ms: worst 1% = 100ms -> 1% low = 10 FPS; avg = 100/1.9s
        std::vector<FrameSample> v;
        for (int i = 0; i < 90; ++i) v.push_back(makeSample(10, 5));
        for (int i = 0; i < 10; ++i) v.push_back(makeSample(100, 5));
        auto st = computeFrameStatistics(v.data(), v.size());
        CHECK(approx(st.onePercentLowFps, 10.0, 0.01), "1% low = 1000/worstMean");
        CHECK(approx(st.avgFps, 100.0 / 1.9, 0.05), "avg fps with spikes");
        CHECK(st.stutterCount == 10, "ten stutters (>50ms)");
        CHECK(st.p99IntervalMs > 90.0, "p99 catches the spike tail");
        CHECK(st.medianIntervalMs < 20.0, "median unaffected by tail");
    }
    {   // Unknown work excluded from work averages but counted for intervals.
        std::vector<FrameSample> v = {makeSample(10, -1), makeSample(10, 4), makeSample(10, -1)};
        auto st = computeFrameStatistics(v.data(), v.size());
        CHECK(st.sampleCount == 3, "unknown-work samples still counted");
        CHECK(st.workSampleCount == 1, "work sample count excludes unknown");
        CHECK(approx(st.avgWorkElapsedMs, 4.0, 0.001), "avg work excludes unknown");
    }
    {
        auto st = computeFrameStatistics(nullptr, 0);
        CHECK(st.sampleCount == 0 && st.avgFps == 0.0, "empty input -> zeros");
    }
}

// -------------------------------------------------------------- frame monitor --
static void testFrameMonitor() {
    FrameMonitor mon;
    // Frame 1: before@0, after@5 (swap block 5ms). Frame 2: before@21.7.
    CHECK(mon.onSwapBefore(0, 0, 4242) == -1, "first before: no work yet");
    mon.onSwapAfter(msNs(5), msNs(3), 4242);
    int64_t work = mon.onSwapBefore(21700000LL, 16000000LL, 4242);
    CHECK(work == 13000000LL, "onSwapBefore returns thread-CPU work (16-3ms) for ADPF");
    CHECK(mon.workWindowObserved(), "work window observed after swap-path sample");
    mon.onSwapAfter(msNs(25), msNs(20), 4242);
    work = mon.onSwapBefore(msNs(40), msNs(33), 4242);
    CHECK(work == 13000000LL, "second frame CPU work (33-20ms)");
    CHECK(mon.renderTid() == 4242, "render tid observed");

    FrameSample buf[8];
    size_t n = mon.copySince(0, buf, 8);
    CHECK(n == 2, "two samples recorded");
    if (n == 2) {
        CHECK(buf[0].intervalNs == 21700000LL, "sample0 interval");
        CHECK(buf[0].workElapsedNs == 16700000LL, "sample0 work elapsed");
        CHECK(buf[0].workCpuNs == 13000000LL, "sample0 work cpu (16-3ms)");
        CHECK(buf[0].swapBlockNs == 5000000LL, "sample0 swap block");
        CHECK(buf[1].intervalNs == 18300000LL, "sample1 interval (40-21.7)");
    }
    // Reset anchors: next before must not produce a sample spanning the pause.
    mon.resetAnchors();
    mon.onSwapBefore(msNs(5000), msNs(4000), 4242);
    CHECK(!mon.workWindowObserved(), "reset clears work-window evidence until next sample");
    n = mon.copySince(0, buf, 8);
    CHECK(n == 2, "no sample spanning reset");
    // copySince filter by timestamp.
    n = mon.copySince(msNs(30), buf, 8);
    CHECK(n == 1, "copySince filters old samples");
    // Frame boundary (Vulkan-style): interval only.
    FrameMonitor mon2;
    mon2.onFrameBoundary(0, 0, 777);
    mon2.onFrameBoundary(msNs(17), msNs(10), 777);
    CHECK(!mon2.workWindowObserved(), "boundary-only path never observes a work window");
    n = mon2.copySince(0, buf, 8);
    CHECK(n == 1 && buf[0].workElapsedNs == -1 && buf[0].intervalNs == msNs(17),
          "boundary sample has interval only");
    // Ring wrap: more frames than capacity -> consumer sees exactly newest window.
    {
        FrameMonitor mon3;
        mon3.onSwapBefore(0, 0, 999);
        mon3.onSwapAfter(msNs(1), 0, 999);
        for (int64_t k = 1; k <= 9000; ++k) {
            mon3.onSwapBefore(msNs(k * 17), msNs(k * 8), 999);
            mon3.onSwapAfter(msNs(k * 17 + 2), msNs(k * 8 + 1), 999);
        }
        CHECK(mon3.totalFrames() == 9000, "totalFrames counts all pushes");
        std::vector<FrameSample> big(FrameMonitor::kRingSize);
        size_t nw = mon3.copySince(0, big.data(), big.size());
        CHECK(nw == FrameMonitor::kRingSize, "window capped at ring capacity after wrap");
        if (nw == FrameMonitor::kRingSize) {
            CHECK(big.front().timestampNs == msNs(809LL * 17), "oldest retained sample after wrap");
            CHECK(big.back().timestampNs == msNs(9000LL * 17), "newest sample after wrap");
        }
    }
}

// ------------------------------------------------------------------ scheduler --
static SchedulerInputs baseInputs() {
    SchedulerInputs in;
    in.nowNs = secNs(10000);
    in.stateEnteredNs = secNs(10000) - secNs(60);
    in.renderThreadReady = true;
    in.workWindowObserved = true;
    in.adpfAvailable = true;
    in.adpfSessionActive = false;
    in.thermal = ThermalLevel::None;
    in.topologyConfidence = TopologyConfidence::High;
    in.homogeneousTopology = false;
    in.affinityExperimental = true;
    in.affinityApplied = false;
    in.affinityFailures = 0;
    in.cooldownUntilNs = 0;
    return in;
}

static FrameStatistics statsWith(uint64_t samples, double avgFps, double p95, double p99, double low1) {
    FrameStatistics st;
    st.sampleCount = samples;
    st.avgFps = avgFps;
    st.p95IntervalMs = p95;
    st.p99IntervalMs = p99;
    st.onePercentLowFps = low1;
    st.medianIntervalMs = p95 * 0.8;
    return st;
}

static void testScheduler() {
    {   // Waiting -> Warmup when render thread ready.
        auto in = baseInputs();
        auto d = decideScheduler(in, SchedulerState::WaitingForRenderThread);
        CHECK(d.next == SchedulerState::Warmup, "waiting -> warmup");
        in.renderThreadReady = false;
        d = decideScheduler(in, SchedulerState::WaitingForRenderThread);
        CHECK(d.next == SchedulerState::WaitingForRenderThread, "waiting stays without render thread");
    }
    {   // Warmup completes after 20 s and >=200 samples.
        auto in = baseInputs();
        auto st = statsWith(300, 60, 17, 20, 55);
        in.phaseStats = &st;
        in.stateEnteredNs = in.nowNs - secNs(19);
        auto d = decideScheduler(in, SchedulerState::Warmup);
        CHECK(d.next == SchedulerState::Warmup, "warmup not finished at 19s");
        in.stateEnteredNs = in.nowNs - secNs(21);
        d = decideScheduler(in, SchedulerState::Warmup);
        CHECK(d.next == SchedulerState::BaselineMonitoring && d.resetBaseline, "warmup -> baseline + reset");
    }
    {   // Baseline with ADPF available -> AdpfActive + create session.
        auto in = baseInputs();
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::AdpfActive && d.createAdpf, "baseline -> adpf + create");
    }
    {   // Baseline without ADPF and affinity disabled -> Optimized (monitoring only).
        auto in = baseInputs();
        in.adpfAvailable = false;
        in.affinityExperimental = false;
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.createAdpf && !d.applyAffinity,
              "baseline -> optimized monitoring-only");
    }
    {   // Boundary-only (pure Vulkan) path: no work window -> never ADPF/affinity.
        auto in = baseInputs();
        in.workWindowObserved = false;
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.createAdpf && !d.applyAffinity,
              "boundary-only baseline settles monitoring-only");
    }
    {   // ADPF showed no proven benefit vs baseline -> session dropped (rollback).
        auto in = baseInputs();
        in.affinityExperimental = false;
        in.adpfSessionActive = true;
        auto base = statsWith(2000, 60, 17.0, 20.0, 55.0);
        auto same = statsWith(2000, 60, 17.0, 20.0, 55.0);
        in.baselineStats = &base;
        in.phaseStats = &same;
        auto d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::Optimized && d.closeAdpf,
              "neutral ADPF window closes session (no blind boosting)");
        auto better = statsWith(2000, 63, 15.5, 18.0, 58.0);
        in.phaseStats = &better;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::AdpfActive && !d.closeAdpf,
              "improved ADPF window keeps session");
        auto worse = statsWith(2000, 58, 19.0, 24.0, 48.0);
        in.phaseStats = &worse;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::Optimized && d.closeAdpf,
              "regressed ADPF window closes session (rollback)");
    }
    {   // ADPF observe window done + eligible -> affinity evaluation.
        auto in = baseInputs();
        in.adpfSessionActive = true;
        in.thermal = ThermalLevel::Light;
        auto st = statsWith(2000, 62, 16, 19, 57);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::AffinityEvaluation && d.applyAffinity, "adpf -> affinity eval");
        in.topologyConfidence = TopologyConfidence::Medium;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::AdpfActive && !d.applyAffinity, "medium confidence blocks affinity");
        in.topologyConfidence = TopologyConfidence::High;
        in.affinityFailures = 2;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::AdpfActive, "failure budget blocks affinity retry");
    }
    {   // Evaluation: improved -> Optimized keep; regressed -> rollback.
        auto in = baseInputs();
        in.affinityApplied = true;
        auto base = statsWith(2000, 60, 17.0, 20.0, 55.0);
        auto better = statsWith(2000, 63, 15.5, 18.0, 58.0);
        auto worse = statsWith(2000, 59, 19.0, 24.0, 48.0);
        in.baselineStats = &base;
        in.phaseStats = &better;
        auto d = decideScheduler(in, SchedulerState::AffinityEvaluation);
        CHECK(d.next == SchedulerState::Optimized && !d.restoreAffinity, "improved eval keeps policy");
        in.phaseStats = &worse;
        d = decideScheduler(in, SchedulerState::AffinityEvaluation);
        CHECK(d.next == SchedulerState::RegressionRecovery && d.restoreAffinity, "regressed eval rolls back");
        // Apply never took effect -> abort quickly.
        in.affinityApplied = false;
        in.stateEnteredNs = in.nowNs - secNs(6);
        d = decideScheduler(in, SchedulerState::AffinityEvaluation);
        CHECK(d.next == SchedulerState::RegressionRecovery, "failed apply aborts trial");
    }
    {   // Thermal: Optimized+affinity at SEVERE -> restore + ThermalRecovery.
        auto in = baseInputs();
        in.affinityApplied = true;
        in.adpfSessionActive = true;
        in.thermal = ThermalLevel::Severe;
        auto d = decideScheduler(in, SchedulerState::Optimized);
        CHECK(d.next == SchedulerState::ThermalRecovery && d.restoreAffinity, "severe thermal restores affinity");
        in.thermal = ThermalLevel::Critical;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.next == SchedulerState::ThermalRecovery && d.closeAdpf, "critical thermal closes ADPF");
        // Recovery: cool again, session missing -> recreate ADPF.
        in.thermal = ThermalLevel::None;
        in.adpfSessionActive = false;
        in.affinityApplied = false;
        d = decideScheduler(in, SchedulerState::ThermalRecovery);
        CHECK(d.next == SchedulerState::AdpfActive && d.createAdpf, "thermal recovery recreates ADPF");
    }
    {   // Regression recovery respects cooldown.
        auto in = baseInputs();
        in.adpfSessionActive = true;
        in.cooldownUntilNs = in.nowNs + secNs(30);
        auto d = decideScheduler(in, SchedulerState::RegressionRecovery);
        CHECK(d.next == SchedulerState::RegressionRecovery, "cooldown not expired -> stay");
        in.cooldownUntilNs = in.nowNs - 1;
        d = decideScheduler(in, SchedulerState::RegressionRecovery);
        CHECK(d.next == SchedulerState::AdpfActive, "cooldown expired -> adpf active");
    }
    {   // evaluationImproved unit checks.
        auto base = statsWith(2000, 60, 17, 20, 55);
        auto same = statsWith(2000, 60, 17, 20, 55);
        CHECK(!evaluationImproved(base, same), "identical stats not an improvement");
        auto p99Blowup = statsWith(2000, 65, 16, 30, 58);
        CHECK(!evaluationImproved(base, p99Blowup), "p99 blowup rejected despite avg gain");
        auto few = statsWith(100, 90, 10, 12, 80);
        CHECK(!evaluationImproved(base, few), "insufficient samples rejected");
    }
    {   // Legacy backend (no ADPF, e.g. Android 10): gated affinity trials are
        // the active scheduling mechanism, without the modern experimental flag.
        auto in = baseInputs();
        in.legacyBackend = true;
        in.affinityExperimental = false;
        in.adpfAvailable = false;
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::AffinityEvaluation && d.applyAffinity,
              "legacy baseline -> affinity trial (no ADPF, no experimental flag)");
        in.homogeneousTopology = true;
        d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "legacy homogeneous stays monitoring-only");
        in.homogeneousTopology = false;
        in.legacyBackend = false;
        d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "modern backend still requires experimental flag for affinity");
        // Legacy retry after one failed trial, once cooldown has expired.
        in.legacyBackend = true;
        in.affinityFailures = 1;
        in.affinityApplied = false;
        in.cooldownUntilNs = in.nowNs - 1;
        d = decideScheduler(in, SchedulerState::RegressionRecovery);
        CHECK(d.next == SchedulerState::AffinityEvaluation && d.applyAffinity,
              "legacy regression recovery retries trial after cooldown");
        in.affinityFailures = 2;
        d = decideScheduler(in, SchedulerState::RegressionRecovery);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "legacy trial abandoned after failure budget exhausted");
        // Legacy still requires a trustworthy work window (boundary-only path).
        in.affinityFailures = 0;
        in.workWindowObserved = false;
        in.cooldownUntilNs = 0;
        d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "legacy boundary-only path never applies affinity");
    }
    {   // Paused/disabled are facade-managed pass-throughs.
        auto in = baseInputs();
        auto d = decideScheduler(in, SchedulerState::Paused);
        CHECK(d.next == SchedulerState::Paused, "paused pass-through");
        d = decideScheduler(in, SchedulerState::Disabled);
        CHECK(d.next == SchedulerState::Disabled, "disabled pass-through");
    }
    {   // BALANCED never applies affinity, even on the legacy backend.
        auto in = baseInputs();
        in.affinityPolicy = AffinityPolicy::Balanced;
        in.adpfAvailable = false;
        in.legacyBackend = true;
        in.affinityExperimental = false;
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "BALANCED blocks affinity on legacy backend");
    }
    {   // PERFORMANCE allows gated trials on the modern backend (no flag),
        // but the thermal gate still applies.
        auto in = baseInputs();
        in.affinityPolicy = AffinityPolicy::Performance;
        in.affinityExperimental = false;
        in.adpfAvailable = false;  // legacyBackend stays false: modern path
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::AffinityEvaluation && d.applyAffinity,
              "PERFORMANCE allows affinity trial on modern backend");
        in.thermal = ThermalLevel::Moderate;
        d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "PERFORMANCE still blocked by Moderate thermal");
    }
    {   // THERMAL_AWARE: trials only at thermal None; ADPF dropped at Severe
        // (AUTO keeps it until Critical).
        auto in = baseInputs();
        in.affinityPolicy = AffinityPolicy::ThermalAware;
        in.affinityExperimental = false;
        in.adpfAvailable = false;
        auto st = statsWith(2000, 60, 17, 20, 55);
        in.phaseStats = &st;
        in.thermal = ThermalLevel::None;
        auto d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::AffinityEvaluation && d.applyAffinity,
              "THERMAL_AWARE allows trial when cool (None)");
        in.thermal = ThermalLevel::Light;
        d = decideScheduler(in, SchedulerState::BaselineMonitoring);
        CHECK(d.next == SchedulerState::Optimized && !d.applyAffinity,
              "THERMAL_AWARE blocks trial at Light");
        in.adpfAvailable = true;
        in.adpfSessionActive = true;
        in.thermal = ThermalLevel::Severe;
        in.phaseStats = &st;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(d.closeAdpf, "THERMAL_AWARE closes ADPF at Severe");
        in.affinityPolicy = AffinityPolicy::Auto;
        d = decideScheduler(in, SchedulerState::AdpfActive);
        CHECK(!d.closeAdpf, "AUTO keeps ADPF at Severe");
    }
}

// ---------------------------------------------------------------- XLPE policy --
static void testXlpePolicy() {
    // DEFAULT: EGL-direct paths (GL4ES/VirGL) always respect the game; the
    // legacy async-force applies only on the OSMesa-bridge Zink path while
    // POJAV_VSYNC_IN_ZINK is unset, and only before any game request the
    // initial value follows the same legacy rule.
    CHECK(xlpe_compute_desired(XLPE_POLICY_DEFAULT, 0, 0, 1, 0) == 1,
          "XLPE DEFAULT EGL path respects game vsync");
    CHECK(xlpe_compute_desired(XLPE_POLICY_DEFAULT, 0, 1, 1, 0) == 0,
          "XLPE DEFAULT legacy Zink path forces async without env");
    CHECK(xlpe_compute_desired(XLPE_POLICY_DEFAULT, 1, 1, 1, 0) == 1,
          "XLPE DEFAULT Zink path respects game with env");
    CHECK(xlpe_compute_initial(XLPE_POLICY_DEFAULT, 0, 0) == 0,
          "XLPE DEFAULT initial async start without env");
    CHECK(xlpe_compute_initial(XLPE_POLICY_DEFAULT, 1, 0) == -1,
          "XLPE DEFAULT initial applies nothing with env");
    // LOW_LATENCY: always 0 except the SEVERE-thermal safety clamp.
    CHECK(xlpe_compute_desired(XLPE_POLICY_LOW_LATENCY, 1, 1, 1, 0) == 0,
          "XLPE LOW_LATENCY forces 0");
    CHECK(xlpe_compute_desired(XLPE_POLICY_LOW_LATENCY, 1, 1, 1, XLPE_THERMAL_SEVERE) == 1,
          "XLPE LOW_LATENCY clamps to 1 at Severe");
    CHECK(xlpe_compute_desired(XLPE_POLICY_LOW_LATENCY, 1, 1, 1, -1) == 0,
          "XLPE LOW_LATENCY with unknown thermal forces 0");
    // POWER_SAVING: always 1.
    CHECK(xlpe_compute_desired(XLPE_POLICY_POWER_SAVING, 0, 0, 0, 0) == 1,
          "XLPE POWER_SAVING forces 1");
    // ADAPTIVE: game interval while cool (explicit policy overrides the
    // legacy Zink force), capped at 1 from MODERATE thermal up.
    CHECK(xlpe_compute_desired(XLPE_POLICY_ADAPTIVE, 0, 1, 1, 0) == 1,
          "XLPE ADAPTIVE respects game when cool");
    CHECK(xlpe_compute_desired(XLPE_POLICY_ADAPTIVE, 0, 1, 0, XLPE_THERMAL_MODERATE) == 1,
          "XLPE ADAPTIVE caps at Moderate");
    CHECK(xlpe_compute_desired(XLPE_POLICY_ADAPTIVE, 0, 1, 0, XLPE_THERMAL_LIGHT) == 0,
          "XLPE ADAPTIVE respects game at Light");
}

int main() {
    testParseCpuList();
    testTopology();
    testAffinityHelpers();
    testThreadRegistry();
    testThermal();
    testStatistics();
    testFrameMonitor();
    testScheduler();
    testXlpePolicy();
    std::printf("XACS host tests: %d passed, %d failed\n", g_pass, g_fail);
    return g_fail == 0 ? 0 : 1;
}
