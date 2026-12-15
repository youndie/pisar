#include "Sources.h"

#include <algorithm>
#include <cctype>
#include <map>

namespace pisar {

namespace {

std::string lower(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(), [](unsigned char c) { return static_cast<char>(std::tolower(c)); });
    return s;
}

const ProcessInfo* find(const std::vector<ProcessInfo>& processes, std::uint32_t pid) {
    for (const auto& p : processes)
        if (p.pid == pid) return &p;
    return nullptr;
}

/// The topmost ancestor of `p` with the same executable; a cycle of pids (a reused pid) stops the walk.
const ProcessInfo& topOf(const std::vector<ProcessInfo>& processes, const ProcessInfo& p) {
    const ProcessInfo* at = &p;
    std::set<std::uint32_t> seen{p.pid};
    while (const ProcessInfo* parent = find(processes, at->parentPid)) {
        if (!sameExe(parent->exe, at->exe) || !seen.insert(parent->pid).second) break;
        at = parent;
    }
    return *at;
}

}  // namespace

bool sameExe(const std::string& a, const std::string& b) { return lower(a) == lower(b); }

std::optional<std::uint32_t> rootOf(const std::vector<ProcessInfo>& processes, const std::string& exe) {
    // Roots that are playing now (themselves or a process of theirs with the same executable) come first:
    // a second, silent instance (another PowerShell window) is not the one the owner picked from the list.
    std::set<std::uint32_t> playingRoots;
    for (const auto& p : processes)
        if (p.playing && sameExe(p.exe, exe)) playingRoots.insert(topOf(processes, p).pid);
    if (!playingRoots.empty()) return *playingRoots.begin();
    std::optional<std::uint32_t> best;
    for (const auto& p : processes) {
        if (!sameExe(p.exe, exe)) continue;
        const ProcessInfo* parent = find(processes, p.parentPid);
        if (parent && sameExe(parent->exe, exe)) continue;
        if (!best || p.pid < *best) best = p.pid;
    }
    return best;
}

std::vector<ControlMessage::Source> groupSources(const std::vector<ProcessInfo>& processes,
                                                 const std::set<std::uint32_t>& excluding,
                                                 const std::function<std::optional<std::string>(const std::string& exe)>& name) {
    std::map<std::string, std::string> apps;  // lowercased exe -> exe as the system spells it
    for (const auto& p : processes) {
        if (!p.playing || p.exe.empty() || excluding.count(p.pid)) continue;
        const ProcessInfo& top = topOf(processes, p);
        if (excluding.count(top.pid)) continue;
        apps.emplace(lower(top.exe), top.exe);
    }
    std::vector<ControlMessage::Source> out{{"system", "All system sound", std::nullopt}};
    for (const auto& [key, exe] : apps) out.push_back({"app:" + exe, name(exe).value_or(exe), exe});
    return out;
}

std::set<std::uint32_t> micHolders(const std::vector<ProcessInfo>& processes, const std::set<std::uint32_t>& excluding,
                                   std::uint32_t ourParent) {
    std::set<std::uint32_t> out;
    for (const auto& p : processes) {
        if (!p.capturing || p.pid == 0 || excluding.count(p.pid)) continue;
        if (ourParent != 0 && p.parentPid == ourParent) continue;
        out.insert(p.pid);
    }
    return out;
}

}  // namespace pisar
