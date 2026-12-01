#pragma once

// The companion's side of the conversation, as companion-macos's CompanionSession has it: it answers the
// app's control messages, forwards audio, turns flat levels into `silent` and `sound`, and for the setup
// sheet lists the inputs and monitors one microphone as `level` events alone. One capture at a time, a
// recording or a monitor; `stop` ends whichever runs. Every frame goes to `emit`.

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <functional>
#include <map>
#include <mutex>
#include <optional>
#include <stdexcept>
#include <string>
#include <vector>

#include "../protocol/Protocol.h"

namespace pisar {

/// What a `start` asks to capture (`start.source`).
struct CaptureSource {
    enum class Kind { System, App } kind = Kind::System;
    /// For an app: its executable's name, `chrome.exe` — on Windows what a bundle id is on macOS.
    std::string app;

    static std::optional<CaptureSource> fromWire(const std::string& wire) {
        if (wire == "system") return CaptureSource{Kind::System, {}};
        if (wire.rfind("app:", 0) == 0 && wire.size() > 4) return CaptureSource{Kind::App, wire.substr(4)};
        return std::nullopt;
    }
    std::string wire() const { return kind == Kind::System ? "system" : "app:" + app; }
    bool operator==(const CaptureSource&) const = default;
};

/// A refused capture: `capture_failed`, or a permission the system says is missing.
struct CaptureError : std::runtime_error {
    /// "microphone" when the system refused it; the session then also sends `permissionDenied`.
    std::optional<std::string> deniedPermission;
    explicit CaptureError(const std::string& what, std::optional<std::string> denied = std::nullopt)
        : std::runtime_error(what), deniedPermission(std::move(denied)) {}
};

/// What captures for a session: WASAPI in the executable, a fake in tests. `start` and `monitor` deliver
/// frames on their own threads until `stop` returns; `stop` returns after the last frame was delivered.
class CaptureBackend {
public:
    using OnAudio = std::function<void(const AudioFrame&)>;
    /// `which` is "input" or "output": the system's default device changed under a running capture.
    using OnDeviceChanged = std::function<void(const std::string& which)>;
    virtual ~CaptureBackend() = default;
    virtual void start(const CaptureSource& source, const std::string& microphone, OnAudio onAudio, OnDeviceChanged onDevice) = 0;
    virtual void monitor(const std::string& microphone, OnAudio onAudio) = 0;
    virtual void stop() = 0;
};

/// `level`: a channel's peak at most once per interval of host time, the highest since the last one.
class LevelMeter {
public:
    static constexpr std::uint64_t kDefaultIntervalNanos = 100'000'000;
    explicit LevelMeter(std::uint64_t intervalNanos = kDefaultIntervalNanos) : interval_(intervalNanos) {}

    std::optional<float> update(float peak, std::uint64_t hostNanos) {
        highest_ = std::max(highest_, peak);
        std::uint64_t start = since_.value_or(hostNanos);
        since_ = start;
        if (hostNanos < start || hostNanos - start < interval_) return std::nullopt;
        float level = highest_;
        highest_ = 0;
        since_ = hostNanos;
        return level;
    }

private:
    std::uint64_t interval_;
    std::optional<std::uint64_t> since_;
    float highest_ = 0;
};

/// `silent` once a channel's peak stays under the floor for the window, `sound` when it comes back.
class SilenceWatcher {
public:
    struct Event {
        enum class Kind { Silent, Sound } kind;
        std::uint64_t flatSinceNanos = 0;
        bool operator==(const Event&) const = default;
    };
    /// Far above the exact zeros of a capture that delivers nothing, far below speech.
    static constexpr float kFloor = 1e-5f;

    explicit SilenceWatcher(double windowSeconds = 10) : window_(static_cast<std::uint64_t>(windowSeconds * 1e9)) {}

    std::optional<Event> update(float peak, std::uint64_t hostNanos) {
        if (peak < kFloor) {
            std::uint64_t since = flatSince_.value_or(hostNanos);
            flatSince_ = since;
            if (!reported_ && hostNanos >= since && hostNanos - since >= window_) {
                reported_ = true;
                return Event{Event::Kind::Silent, since};
            }
            return std::nullopt;
        }
        flatSince_.reset();
        if (reported_) {
            reported_ = false;
            return Event{Event::Kind::Sound, 0};
        }
        return std::nullopt;
    }

private:
    std::uint64_t window_;
    std::optional<std::uint64_t> flatSince_;
    bool reported_ = false;
};

inline float peakOf(const std::vector<float>& samples) {
    float peak = 0;
    for (float s : samples) peak = std::max(peak, std::fabs(s));
    return peak;
}

class Session {
public:
    using Emit = std::function<void(const WireFrame&)>;

    Session(std::function<std::vector<ControlMessage::Source>()> sources,
            std::function<std::vector<ControlMessage::Input>()> inputs,
            CaptureBackend& backend,
            Emit emit,
            double silenceWindowSeconds = 10);

    /// One frame from the app.
    void handle(const WireFrame& frame);
    /// The app is gone: stdin closed.
    void shutdown();

private:
    void start(const ControlMessage& message);
    void monitor(const ControlMessage& message);
    void deliver(const AudioFrame& frame);
    void measure(const AudioFrame& frame);
    void refuse(std::int64_t id, const CaptureError& e);

    std::function<std::vector<ControlMessage::Source>()> sources_;
    std::function<std::vector<ControlMessage::Input>()> inputs_;
    CaptureBackend& backend_;
    Emit emit_;
    double window_;
    bool recording_ = false;
    bool monitoring_ = false;
    LevelMeter meter_;
    std::mutex meterLock_;
    std::map<AudioFrame::Channel, SilenceWatcher> watchers_;
    std::mutex watcherLock_;
    /// Held while a capture starts and until `started` is out; audio waits on it.
    std::mutex startGate_;
};

}  // namespace pisar
