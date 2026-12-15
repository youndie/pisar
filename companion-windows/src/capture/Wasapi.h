#pragma once

// Capture on Windows through WASAPI (research D7, B-66).
//
// The call: process loopback (`ActivateAudioInterfaceAsync` on VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK,
// Windows 10 build 20348 and Windows 11). `app:<exe>` includes that application's process tree; `system`
// excludes the app's own tree — the companion's parent — so pisar's playback is never recorded, which is
// what the macOS tap's exclusion list does. The microphone: shared-mode capture on the chosen endpoint or
// the default one. Both are asked for 32-bit float at 48 kHz and converted by the engine.

#include <atomic>
#include <memory>
#include <mutex>
#include <set>
#include <string>
#include <thread>
#include <vector>

#include "../session/Session.h"
#include "Sources.h"

namespace pisar {

/// Every active capture endpoint: its endpoint id, its friendly name, whether it is the default now.
std::vector<ControlMessage::Input> liveInputs();

/// The processes and whether each owns an active render or capture session now; reading them asks for nothing.
std::vector<ProcessInfo> liveProcesses();

/// The processes holding a microphone now, pisar's own excluded (`micHolders`, B-76).
std::set<std::uint32_t> liveMicHolders();

/// `groupSources` over `liveProcesses`, this process and its parent excluded.
std::vector<ControlMessage::Source> liveSources();

/// The executable's display name (its FileDescription), if it has one.
std::optional<std::string> displayName(const std::string& exe, const std::vector<ProcessInfo>& processes);

std::uint32_t parentPid();

class WasapiCapture final : public CaptureBackend {
public:
    WasapiCapture();
    ~WasapiCapture() override;

    void start(const CaptureSource& source, const std::string& microphone, OnAudio onAudio, OnDeviceChanged onDevice) override;
    void monitor(const std::string& microphone, OnAudio onAudio) override;
    void stop() override;

    struct Stream;
    struct Notifications;

private:
    std::vector<std::unique_ptr<Stream>> streams_;
    void* notifications_ = nullptr;  // Notifications*, registered while a recording runs
};

}  // namespace pisar
