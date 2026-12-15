#pragma once

// The sources `listSources` answers with: `system` first, then one entry per application playing sound
// now. On Windows an application is its executable: a process that owns an active audio session counts as
// the topmost ancestor with the same executable name (a browser's audio service counts as the browser),
// and that ancestor is what process loopback captures with its tree.

#include <cstdint>
#include <functional>
#include <optional>
#include <set>
#include <string>
#include <vector>

#include "../protocol/Protocol.h"

namespace pisar {

struct ProcessInfo {
    std::uint32_t pid = 0;
    std::uint32_t parentPid = 0;
    /// The executable's file name, `chrome.exe`.
    std::string exe;
    /// Whether the process owns an audio session that is playing now.
    bool playing = false;
    /// Whether the process owns an active session on a capture endpoint: it holds a microphone now.
    bool capturing = false;
};

/// The process whose tree an `app:<exe>` source names: the topmost process of that executable whose
/// parent is of another one. Of several such roots (two instances), the one playing now, else the lowest pid.
std::optional<std::uint32_t> rootOf(const std::vector<ProcessInfo>& processes, const std::string& exe);

/// `system`, then the applications playing now, by executable name, sorted; `excluding` (the companion
/// and the app) never offered. `name` gives an executable's display name, if it has one.
std::vector<ControlMessage::Source> groupSources(const std::vector<ProcessInfo>& processes,
                                                 const std::set<std::uint32_t>& excluding,
                                                 const std::function<std::optional<std::string>(const std::string& exe)>& name);

/// The processes holding a microphone now that are not pisar's: `excluding` (the companion and the app)
/// and the app's other children (the sheet's monitor is another companion) never count.
std::set<std::uint32_t> micHolders(const std::vector<ProcessInfo>& processes, const std::set<std::uint32_t>& excluding,
                                   std::uint32_t ourParent);

bool sameExe(const std::string& a, const std::string& b);

}  // namespace pisar
