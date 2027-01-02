#include "CpuTopology.h"

#include <algorithm>
#include <fstream>
#include <sstream>

#include <sched.h>
#include <unistd.h>

namespace xoyo_perf {
namespace {

std::string trim(const std::string& s) {
    size_t b = s.find_first_not_of(" \t\r\n");
    if (b == std::string::npos) return "";
    size_t e = s.find_last_not_of(" \t\r\n");
    return s.substr(b, e - b + 1);
}

bool parseCpuId(const std::string& token, int& out) {
    if (token.empty()) return false;
    long v = 0;
    for (char c : token) {
        if (c < '0' || c > '9') return false;
        v = v * 10 + (c - '0');
        if (v > 1000000L) return false;  // absurd id; callers clamp to tracked range
    }
    out = static_cast<int>(v);
    return true;
}

std::string readFileBestEffort(const std::string& path) {
    std::ifstream in(path);
    if (!in) return "";
    std::ostringstream ss;
    ss << in.rdbuf();
    return ss.str();
}

uint64_t currentAllowedMask() {
    cpu_set_t set;
    CPU_ZERO(&set);
    if (sched_getaffinity(0, sizeof(set), &set) != 0) {
        long online = sysconf(_SC_NPROCESSORS_ONLN);
        if (online <= 0) online = sysconf(_SC_NPROCESSORS_CONF);
        if (online <= 0) return 0;
        if (online > kMaxTrackedCpu) online = kMaxTrackedCpu;
        return online >= 64 ? ~0ULL : ((1ULL << online) - 1ULL);
    }
    uint64_t mask = 0;
    for (int i = 0; i < kMaxTrackedCpu; ++i) {
        if (CPU_ISSET(i, &set)) mask |= (1ULL << i);
    }
    return mask;
}

}  // namespace

uint64_t parseCpuListMask(const std::string& text) {
    uint64_t mask = 0;
    std::string t = trim(text);
    if (t.empty()) return 0;
    std::stringstream ss(t);
    std::string token;
    while (std::getline(ss, token, ',')) {
        token = trim(token);
        if (token.empty()) continue;
        size_t dash = token.find('-');
        if (dash == std::string::npos) {
            int id = -1;
            if (parseCpuId(token, id) && id < 64) mask |= (1ULL << id);
        } else {
            int lo = -1, hi = -1;
            if (!parseCpuId(trim(token.substr(0, dash)), lo)) continue;
            if (!parseCpuId(trim(token.substr(dash + 1)), hi)) continue;
            if (hi < lo || lo >= 64) continue;
            if (hi > 63) hi = 63;  // clamp: never shift by >= 64
            for (int i = lo; i <= hi; ++i) mask |= (1ULL << i);
        }
    }
    return mask;
}

bool parseIntValue(const std::string& text, long& out) {
    std::string t = trim(text);
    if (t.empty()) return false;
    size_t i = 0;
    bool negative = false;
    if (t[0] == '-') {
        negative = true;
        i = 1;
    }
    if (i >= t.size()) return false;
    long v = 0;
    for (; i < t.size(); ++i) {
        char c = t[i];
        if (c < '0' || c > '9') return false;
        v = v * 10 + (c - '0');
    }
    out = negative ? -v : v;
    return true;
}

CpuTopology buildTopology(const std::map<std::string, std::string>& files, uint64_t allowedMask) {
    CpuTopology topo;
    topo.allowedMask = allowedMask;

    auto get = [&](const std::string& key) -> std::string {
        auto it = files.find(key);
        return it == files.end() ? std::string() : it->second;
    };

    topo.onlineMask = parseCpuListMask(get("online"));
    topo.possibleMask = parseCpuListMask(get("possible"));
    topo.presentMask = parseCpuListMask(get("present"));
    if (topo.onlineMask == 0) topo.onlineMask = allowedMask;
    if (topo.possibleMask == 0) topo.possibleMask = topo.onlineMask;
    if (topo.presentMask == 0) topo.presentMask = topo.onlineMask;

    const uint64_t candidateMask = topo.possibleMask ? topo.possibleMask : topo.onlineMask;
    int onlineCount = 0;
    int capacityKnown = 0;
    int freqKnown = 0;
    for (int id = 0; id < kMaxTrackedCpu; ++id) {
        if (!(candidateMask & (1ULL << id))) continue;
        CpuInfo info;
        info.id = id;
        info.online = (topo.onlineMask & (1ULL << id)) != 0;
        std::ostringstream capKey, freqKey;
        capKey << "cpu" << id << "/capacity";
        freqKey << "cpu" << id << "/cpufreq/cpuinfo_max_freq";
        long v = -1;
        if (parseIntValue(get(capKey.str()), v) && v > 0) info.capacity = static_cast<int>(v);
        if (parseIntValue(get(freqKey.str()), v) && v > 0) info.maxFreqKhz = v;
        topo.cpus.push_back(info);
        if (info.online) {
            ++onlineCount;
            if (info.capacity > 0) ++capacityKnown;
            if (info.maxFreqKhz > 0) ++freqKnown;
        }
    }

    // Confidence.
    if (onlineCount > 0 && capacityKnown == onlineCount) {
        topo.confidence = TopologyConfidence::High;
    } else if (capacityKnown > 0 || (onlineCount > 0 && freqKnown == onlineCount)) {
        topo.confidence = TopologyConfidence::Medium;
    } else {
        topo.confidence = TopologyConfidence::Low;
    }

    // Grouping key: capacity when at least half of online CPUs report it,
    // otherwise frequency, otherwise a single group.
    const bool useCapacity = onlineCount > 0 && capacityKnown * 2 >= onlineCount;
    const bool useFreq = !useCapacity && onlineCount > 0 && freqKnown * 2 >= onlineCount;

    std::map<long, CpuCluster> groups;  // key -> cluster (online CPUs only)
    for (const CpuInfo& info : topo.cpus) {
        if (!info.online) continue;
        long key = 0;
        if (useCapacity) key = info.capacity > 0 ? info.capacity : -1;
        else if (useFreq) key = info.maxFreqKhz > 0 ? info.maxFreqKhz : -1;
        auto it = groups.find(key);
        if (it == groups.end()) {
            CpuCluster cluster;
            cluster.capacity = useCapacity ? static_cast<int>(key) : -1;
            cluster.maxFreqKhz = useFreq ? key : -1;
            it = groups.emplace(key, cluster).first;
        }
        it->second.cpus.push_back(info.id);
    }
    for (auto& kv : groups) topo.clusters.push_back(kv.second);
    std::sort(topo.clusters.begin(), topo.clusters.end(),
              [](const CpuCluster& a, const CpuCluster& b) {
                  long ka = a.capacity > 0 ? a.capacity : a.maxFreqKhz;
                  long kb = b.capacity > 0 ? b.capacity : b.maxFreqKhz;
                  return ka > kb;
              });

    topo.homogeneous = topo.clusters.size() <= 1;

    uint64_t perf = 0;
    if (!topo.clusters.empty()) {
        auto keyOf = [&](const CpuCluster& c) -> long {
            return c.capacity > 0 ? c.capacity : c.maxFreqKhz;
        };
        long topKey = keyOf(topo.clusters.front());
        // Unknown-key group (-1) sorts last and never qualifies when a real top exists.
        for (const CpuCluster& c : topo.clusters) {
            long k = keyOf(c);
            bool qualifies = topo.homogeneous ||
                             (topKey > 0 && k > 0 && static_cast<double>(k) >= 0.72 * static_cast<double>(topKey));
            if (!qualifies) continue;
            for (int id : c.cpus) perf |= (1ULL << id);
        }
    }
    topo.perfMask = perf & topo.onlineMask & (allowedMask ? allowedMask : topo.onlineMask);
    return topo;
}

CpuTopology detectCpuTopology() {
    std::map<std::string, std::string> files;
    const char* kTopFiles[] = {"online", "possible", "present"};
    const std::string base = "/sys/devices/system/cpu/";
    for (const char* name : kTopFiles) {
        std::string content = readFileBestEffort(base + name);
        if (!content.empty()) files[name] = content;
    }
    uint64_t allowed = currentAllowedMask();
    uint64_t scanMask = 0;
    auto it = files.find("possible");
    if (it != files.end()) scanMask = parseCpuListMask(it->second);
    if (scanMask == 0) scanMask = parseCpuListMask(files.count("online") ? files["online"] : "");
    if (scanMask == 0) scanMask = allowed;
    // Existence of a per-cpu directory is the ground truth for enumeration when
    // the top-level lists are unreadable; scan a bounded ID range in that case.
    if (scanMask == 0) {
        long conf = sysconf(_SC_NPROCESSORS_CONF);
        long n = conf > 0 ? conf : 8;
        if (n > kMaxTrackedCpu) n = kMaxTrackedCpu;
        for (long i = 0; i < n; ++i) scanMask |= (1ULL << i);
    }
    for (int id = 0; id < kMaxTrackedCpu; ++id) {
        if (!(scanMask & (1ULL << id))) continue;
        std::ostringstream capPath, freqPath, capKey, freqKey;
        capPath << base << "cpu" << id << "/capacity";
        freqPath << base << "cpu" << id << "/cpufreq/cpuinfo_max_freq";
        capKey << "cpu" << id << "/capacity";
        freqKey << "cpu" << id << "/cpufreq/cpuinfo_max_freq";
        std::string cap = readFileBestEffort(capPath.str());
        if (!cap.empty()) files[capKey.str()] = cap;
        std::string freq = readFileBestEffort(freqPath.str());
        if (!freq.empty()) files[freqKey.str()] = freq;
    }
    return buildTopology(files, allowed);
}

}  // namespace xoyo_perf
