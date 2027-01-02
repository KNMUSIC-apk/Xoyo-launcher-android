// Render-thread identity management.
//
// The Linux TID alone is not a stable identity: the kernel may reuse a TID
// after the original thread exits. Identity therefore pairs the TID with the
// thread start time (field 22 of /proc/self/task/<tid>/stat) plus a generation
// counter incremented whenever the resolved identity changes.
// Java Thread.getId() and pthread_t are deliberately never used as TIDs.
#pragma once

#include <cstdint>
#include <string>

namespace xoyo_perf {

struct ThreadIdentity {
    int32_t tid = 0;
    uint64_t startTimeTicks = 0;  // 0 when unavailable
    uint64_t generation = 0;      // incremented on every identity change
};

// Parses field 22 (starttime) from /proc/<pid>/stat content. The comm field in
// parentheses may contain spaces and parentheses, so parsing resumes after the
// LAST ')'. Returns 0 when the content is malformed.
uint64_t parseThreadStatStartTime(const std::string& statContent);

// Reads /proc/self/task/<tid>/stat. Returns 0 when unavailable (thread exited,
// permission, malformed content).
uint64_t readThreadStartTimeTicks(int32_t tid);

class ThreadRegistry {
public:
    // Called (from the control thread) whenever the monitor reports a TID.
    // Resolves and stores the identity; returns true if the identity changed.
    // The facade polls the monitor TID each control tick and calls this.
    bool observe(int32_t tid);

    ThreadIdentity current() const { return current_; }

private:
    ThreadIdentity current_{};
};

}  // namespace xoyo_perf
