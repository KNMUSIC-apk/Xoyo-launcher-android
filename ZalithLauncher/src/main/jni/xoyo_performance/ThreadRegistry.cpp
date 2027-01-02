#include "ThreadRegistry.h"

#include <cerrno>
#include <cstdlib>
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
            // C strtoull, not std::stoull: ndk-build uses -fno-exceptions, so
            // exception-based parsing does not compile. Strict: whole token
            // must be consumed.
            errno = 0;
            char* end = nullptr;
            unsigned long long v = std::strtoull(token.c_str(), &end, 10);
            if (end == token.c_str() || *end != '\0' || errno == ERANGE) return 0;
            return static_cast<uint64_t>(v);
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
        // Same TID: re-resolve the start time on every call (observe() runs on
        // the 1 Hz control thread, never on a frame hook) so TID reuse by a
        // NEW thread is detected within one tick. A failed read (thread
        // momentarily gone) keeps the previous identity.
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
