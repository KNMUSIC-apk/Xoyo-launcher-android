#include "ThreadRegistry.h"

#include <fstream>
#include <sstream>

namespace xoyo_perf {

uint64_t parseThreadStatStartTime(const std::string& statContent) {
    // Format: pid (comm) state ppid ... starttime ...  (fields are 1-based;
    // comm is field 2 and may contain spaces/parentheses).
    size_t closeParen = statContent.rfind(')');
    if (closeParen == std::string::npos) return 0;
    std::string rest = statContent.substr(closeParen + 1);
    std::istringstream iss(rest);
    std::string token;
    // After ")": token[0] is field 3 (state). Field 22 (starttime) is token[19].
    int idx = 0;
    while (iss >> token) {
        if (idx == 19) {
            try {
                return std::stoull(token);
            } catch (...) {
                return 0;
            }
        }
        ++idx;
    }
    return 0;
}

uint64_t readThreadStartTimeTicks(int32_t tid) {
    if (tid <= 0) return 0;
    std::ostringstream path;
    path << "/proc/self/task/" << tid << "/stat";
    std::ifstream in(path.str());
    if (!in) return 0;
    std::string content((std::istreambuf_iterator<char>(in)), std::istreambuf_iterator<char>());
    return parseThreadStatStartTime(content);
}

bool ThreadRegistry::observe(int32_t tid) {
    if (tid <= 0) return false;
    const ThreadIdentity& cur = current_;
    if (cur.tid == tid) {
        // Same TID: only re-resolve the start time when it was unavailable, to
        // detect the (rare) case of TID reuse while we held no start time.
        if (cur.startTimeTicks != 0) return false;
        uint64_t ticks = readThreadStartTimeTicks(tid);
        if (ticks == 0 || ticks == cur.startTimeTicks) return false;
        current_.startTimeTicks = ticks;
        current_.generation++;
        return true;
    }
    ThreadIdentity next;
    next.tid = tid;
    next.startTimeTicks = readThreadStartTimeTicks(tid);
    next.generation = cur.generation + 1;
    current_ = next;
    return true;
}

}  // namespace xoyo_perf
