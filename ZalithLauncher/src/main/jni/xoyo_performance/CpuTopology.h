// CPU topology detection (big.LITTLE / DynamIQ / homogeneous).
//
// Data sources, in trust order:
//   1. /sys/devices/system/cpu/cpuN/cpu_capacity   (firmware capacity hint)
//   2. /sys/devices/system/cpu/cpuN/cpufreq/cpuinfo_max_freq (static max freq)
//   3. /sys/devices/system/cpu/{online,possible,present}    (CPU list masks)
//   4. sched_getaffinity() current mask + sysconf() counts  (runtime fallback)
//
// cpuinfo_max_freq is NEVER used as the sole proof that one CPU is faster than
// another when capacity data exists, and scaling_cur_freq is never used at all
// (it varies with load). CPU IDs are not assumed contiguous or enumerable by
// "largest id == fastest core"; grouping is by measured capacity/frequency.
#pragma once

#include <cstdint>
#include <map>
#include <string>
#include <vector>

namespace xoyo_perf {

// Masks cover CPUs 0..63. Android devices ship far fewer cores; IDs >= 64 are
// ignored defensively instead of overflowing the mask.
constexpr int kMaxTrackedCpu = 64;

// Parses a sysfs CPU list such as "0-3,5,7-8" into a bitmask. Malformed tokens
// are skipped; reversed ranges are skipped; whitespace/newlines are tolerated.
uint64_t parseCpuListMask(const std::string& text);

// Parses a plain integer file content (trimmed). Returns false on failure.
bool parseIntValue(const std::string& text, long& out);

struct CpuInfo {
    int id = -1;
    int capacity = -1;        // cpu_capacity, -1 when unknown
    long maxFreqKhz = -1;     // cpuinfo_max_freq, -1 when unknown
    bool online = false;
};

struct CpuCluster {
    std::vector<int> cpus;
    int capacity = -1;        // grouping key when capacity-based, -1 otherwise
    long maxFreqKhz = -1;     // grouping key when frequency-based, -1 otherwise
};

enum class TopologyConfidence { Low, Medium, High };

struct CpuTopology {
    uint64_t onlineMask = 0;
    uint64_t possibleMask = 0;
    uint64_t presentMask = 0;
    uint64_t allowedMask = 0;  // sched_getaffinity mask at detection time
    std::vector<CpuInfo> cpus;
    std::vector<CpuCluster> clusters;  // sorted by grouping key, descending
    TopologyConfidence confidence = TopologyConfidence::Low;
    bool homogeneous = false;
    // Union of clusters whose capacity/frequency is at least 72% of the fastest
    // cluster, intersected with online+allowed. Equals allowedMask on
    // homogeneous parts, meaning "affinity would be a no-op".
    uint64_t perfMask = 0;
};

// Pure builder: inputs are sysfs file contents keyed by relative path
// ("online", "possible", "present", "cpu3/capacity",
// "cpu3/cpufreq/cpuinfo_max_freq") plus the current allowed mask. Missing keys
// mean unreadable files. This function is host-unit-testable.
CpuTopology buildTopology(const std::map<std::string, std::string>& files, uint64_t allowedMask);

// Platform reader: reads sysfs (best effort), sched_getaffinity and sysconf,
// then calls buildTopology(). Never throws; degrades to Low confidence.
CpuTopology detectCpuTopology();

}  // namespace xoyo_perf
