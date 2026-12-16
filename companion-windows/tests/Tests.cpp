// companion-windows' tests: the protocol against the recorded fixtures both ends are held to, the session
// with a fake capture (companion-macos' CompanionSessionTests, case for case), the meters, the sources,
// the executable over real pipes, and — with PISAR_LIVE_CAPTURE=<seconds> — a real capture on this machine.

#include <windows.h>

#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <functional>
#include <iostream>
#include <iterator>
#include <map>
#include <sstream>
#include <string>
#include <thread>
#include <vector>

#include "capture/Sources.h"
#include "capture/Wasapi.h"
#include "protocol/Protocol.h"
#include "session/Session.h"

using namespace pisar;

namespace {

struct Failure {
    std::string what;
};

int failures = 0;
std::vector<std::pair<const char*, std::function<void()>>>& registry() {
    static std::vector<std::pair<const char*, std::function<void()>>> tests;
    return tests;
}
struct Register {
    Register(const char* name, std::function<void()> f) { registry().emplace_back(name, std::move(f)); }
};

#define TEST(name)                                       \
    static void name();                                  \
    static Register register_##name(#name, name);        \
    static void name()

#define EXPECT(cond)                                                                                   \
    do {                                                                                               \
        if (!(cond)) throw Failure{std::string(__FILE__) + ":" + std::to_string(__LINE__) + ": " #cond}; \
    } while (0)

template <typename F>
bool throws(F f) {
    try {
        f();
    } catch (...) {
        return true;
    }
    return false;
}

std::vector<std::uint8_t> readFile(const std::string& path) {
    std::ifstream in(path, std::ios::binary);
    return {std::istreambuf_iterator<char>(in), std::istreambuf_iterator<char>()};
}

std::vector<std::uint8_t> encodeAll(const std::vector<WireFrame>& frames) {
    std::vector<std::uint8_t> out;
    for (const auto& f : frames) {
        auto b = encode(f);
        out.insert(out.end(), b.begin(), b.end());
    }
    return out;
}

AudioFrame audioFrame(AudioFrame::Channel channel, std::uint16_t channels, std::vector<float> samples) {
    AudioFrame f;
    f.channel = channel;
    f.sampleRate = 48000;
    f.channels = channels;
    f.firstSample = 0;
    f.hostTimeNanos = 1'000'000'000;
    f.samples = std::move(samples);
    return f;
}

/// What the companion sends in the recorded stream; the app's tests expect exactly these bytes.
std::vector<WireFrame> companionStream() {
    return {
        ControlMessage::hello(),
        ControlMessage::sourcesList(1, {{"system", "All system sound", std::nullopt}, {"app:us.zoom.xos", "zoom.us", "us.zoom.xos"}}),
        ControlMessage::started(2),
        audioFrame(AudioFrame::Channel::Call, 2, {0, 0.25f, -0.25f, 0.5f, -0.5f, 1, -1, 0.125f}),
        audioFrame(AudioFrame::Channel::Microphone, 1, {0.1f, 0.2f, 0.3f, 0.4f}),
        ControlMessage::silent("call", 2'000'000'000),
        ControlMessage::error(std::nullopt, "capture_failed", "the tap delivered nothing"),
        ControlMessage::stopped(3),
        ControlMessage::inputsList(4, {{"BuiltInMicrophoneDevice", "MacBook Pro Microphone", true}, {"AppleUSBAudioEngine:Jabra", "Jabra Evolve2", false}}),
        ControlMessage::monitoring(5),
        ControlMessage::level("microphone", 0.5f),
        ControlMessage::micReleased(),
        ControlMessage::micTaken(),
        ControlMessage::permissions(6, {"granted", "undetermined"}),
    };
}

std::vector<WireFrame> appStream() {
    return {
        ControlMessage::appHello(),
        ControlMessage::listSources(1),
        ControlMessage::start(2, "app:us.zoom.xos"),
        ControlMessage::stop(3),
        ControlMessage::listInputs(4),
        ControlMessage::monitor(5, "AppleUSBAudioEngine:Jabra"),
        ControlMessage::checkPermissions(6),
        ControlMessage::requestPermission(7, "systemAudio"),
    };
}

const std::string fixtures = PISAR_FIXTURES;

}  // namespace

// --- The wire, against the fixtures ---------------------------------------------------------------

TEST(theCompanionWritesTheRecordedStreamByteForByte) {
    auto bytes = encodeAll(companionStream());
    EXPECT(bytes == readFile(fixtures + "/companion-to-app.bin"));
}

TEST(theCompanionReadsWhatTheAppWrote) {
    auto bytes = readFile(fixtures + "/app-to-companion.bin");
    EXPECT(!bytes.empty());
    WireReader reader;
    EXPECT(reader.feed(bytes.data(), bytes.size()) == appStream());
}

TEST(framesSplitAtEveryByteStillArriveWhole) {
    auto bytes = encodeAll(companionStream());
    WireReader reader;
    std::vector<WireFrame> frames;
    for (auto b : bytes)
        for (auto& f : reader.feed(&b, 1)) frames.push_back(f);
    EXPECT(frames == companionStream());
}

TEST(aFrameOfLengthZeroStopsTheReader) {
    WireReader reader;
    std::uint8_t bytes[] = {0, 0, 0, 0, 1};
    EXPECT(throws([&] { reader.feed(bytes, sizeof bytes); }));
}

TEST(aFrameAbove16MiBStopsTheReader) {
    WireReader reader;
    std::uint32_t n = static_cast<std::uint32_t>(kMaxFrameLength + 1);
    std::uint8_t bytes[] = {static_cast<std::uint8_t>(n), static_cast<std::uint8_t>(n >> 8), static_cast<std::uint8_t>(n >> 16),
                            static_cast<std::uint8_t>(n >> 24)};
    EXPECT(throws([&] { reader.feed(bytes, sizeof bytes); }));
}

TEST(anUnknownKindStopsTheReader) {
    WireReader reader;
    std::uint8_t bytes[] = {2, 0, 0, 0, 9, 0};
    EXPECT(throws([&] { reader.feed(bytes, sizeof bytes); }));
}

TEST(samplesThatDoNotMakeWholeFramesAreRefused) {
    auto payload = audioFrame(AudioFrame::Channel::Call, 2, {0, 0, 0}).payload();
    std::vector<std::uint8_t> bytes;
    std::uint32_t n = static_cast<std::uint32_t>(payload.size() + 1);
    for (int i = 0; i < 4; ++i) bytes.push_back(static_cast<std::uint8_t>(n >> (8 * i)));
    bytes.push_back(2);
    bytes.insert(bytes.end(), payload.begin(), payload.end());
    WireReader reader;
    EXPECT(throws([&] { reader.feed(bytes.data(), bytes.size()); }));
}

TEST(aFieldALaterMinorVersionAddsIsIgnored) {
    auto m = ControlMessage::fromJson(R"({"type":"start","id":2,"source":"system","microphone":"default","future":[1,{"x":null}]})");
    EXPECT(m == ControlMessage::start(2, "system"));
}

TEST(textIsEscapedAsSwiftEscapesIt) {
    auto m = ControlMessage::error(7, "capture_failed", "a \"quoted\" path C:\\x/y\nüber");
    EXPECT(m.json() == R"({"code":"capture_failed","id":7,"message":"a \"quoted\" path C:\\x/y\nüber","type":"error"})");
    EXPECT(ControlMessage::fromJson(m.json()) == m);
}

// --- The session, with a fake capture ---------------------------------------------------------------

namespace {

struct Boom : std::runtime_error {
    Boom() : std::runtime_error("boom") {}
};

class FakeCapture : public CaptureBackend {
public:
    OnAudio deliver;
    bool fail = false;
    std::optional<std::string> denied;
    std::vector<std::pair<CaptureSource, std::string>> started;
    std::vector<std::string> monitored;
    int stops = 0;

    void start(const CaptureSource& source, const std::string& microphone, OnAudio onAudio, OnDeviceChanged) override {
        if (denied) throw CaptureError("denied", denied);
        if (fail) throw Boom();
        started.emplace_back(source, microphone);
        deliver = std::move(onAudio);
    }
    void monitor(const std::string& microphone, OnAudio onAudio) override {
        if (fail) throw Boom();
        monitored.push_back(microphone);
        deliver = std::move(onAudio);
    }
    void stop() override {
        ++stops;
        deliver = nullptr;
    }
};

struct Recorder {
    std::vector<WireFrame> frames;
    std::vector<ControlMessage> controls() const {
        std::vector<ControlMessage> out;
        for (const auto& f : frames)
            if (auto m = std::get_if<ControlMessage>(&f)) out.push_back(*m);
        return out;
    }
};

const std::vector<ControlMessage::Input> kInputs{{"BuiltInMicrophoneDevice", "MacBook Pro Microphone", true},
                                                 {"AppleUSBAudioEngine:Jabra", "Jabra Evolve2", false}};

Session session(FakeCapture& capture, Recorder& out, double window = 10, std::function<std::set<std::uint32_t>()> holders = {}) {
    return Session([] { return std::vector<ControlMessage::Source>{{"system", "All system sound", std::nullopt}}; }, [] { return kInputs; },
                   capture, [&out](const WireFrame& f) { out.frames.push_back(f); }, window, std::move(holders));
}

AudioFrame audio(AudioFrame::Channel channel, double seconds, float level) {
    AudioFrame f;
    f.channel = channel;
    f.sampleRate = 48000;
    f.channels = 1;
    f.firstSample = static_cast<std::uint64_t>(seconds * 48000);
    f.hostTimeNanos = static_cast<std::uint64_t>(seconds * 1e9);
    f.samples = {level, -level};
    return f;
}

}  // namespace

TEST(helloIsAnsweredWithTheCompanionsVersion) {
    FakeCapture c;
    Recorder out;
    session(c, out).handle(ControlMessage::appHello());
    EXPECT(out.controls() == std::vector{ControlMessage::hello()});
}

TEST(permissionsAreTheStatusAtOnceAndAnUnknownOneIsRefused) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::checkPermissions(3));
    s.handle(ControlMessage::requestPermission(4, "microphone"));
    s.handle(ControlMessage::requestPermission(5, "camera"));
    auto got = out.controls();
    EXPECT(got.size() == 3);
    EXPECT(got[0] == ControlMessage::permissions(3, {"undetermined", "granted"}));
    EXPECT(got[1] == ControlMessage::permissions(4, {"undetermined", "granted"}));
    EXPECT(got[2].type == "error" && got[2].id == 5 && got[2].code == "bad_permission");
}

TEST(listSourcesAnswersWithTheRequestsId) {
    FakeCapture c;
    Recorder out;
    session(c, out).handle(ControlMessage::listSources(4));
    EXPECT(out.controls() == std::vector{ControlMessage::sourcesList(4, {{"system", "All system sound", std::nullopt}})});
}

TEST(startCapturesStreamsAndStopEndsTheStream) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::start(2, "app:chrome.exe"));
    EXPECT(c.started.size() == 1 && c.started[0].first == (CaptureSource{CaptureSource::Kind::App, "chrome.exe"}));
    c.deliver(audio(AudioFrame::Channel::Call, 0, 0.5f));
    s.handle(ControlMessage::stop(3));
    EXPECT(c.stops == 1);
    EXPECT(out.frames == (std::vector<WireFrame>{ControlMessage::started(2), audio(AudioFrame::Channel::Call, 0, 0.5f), ControlMessage::stopped(3)}));
}

TEST(aFailedStartIsAnErrorWithTheRequestsId) {
    FakeCapture c;
    c.fail = true;
    Recorder out;
    session(c, out).handle(ControlMessage::start(2, "system"));
    auto m = out.controls();
    EXPECT(m.size() == 1 && m[0].type == "error" && m[0].id == 2 && m[0].code == "capture_failed");
}

TEST(aRefusedMicrophoneIsAnErrorAndAPermissionDenied) {
    FakeCapture c;
    c.denied = "Microphone";
    Recorder out;
    session(c, out).handle(ControlMessage::start(2, "system"));
    auto m = out.controls();
    EXPECT(m.size() == 2 && m[0].code == "capture_failed" && m[0].id == 2);
    EXPECT(m[1] == ControlMessage::permissionDenied("Microphone"));
}

TEST(aSecondStartIsRefusedWhileRecording) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::start(2, "system"));
    s.handle(ControlMessage::start(5, "system"));
    EXPECT(out.controls().back().code == "busy");
    EXPECT(c.started.size() == 1);
}

TEST(anUnknownSourceIsRefused) {
    FakeCapture c;
    Recorder out;
    session(c, out).handle(ControlMessage::start(2, "zoom"));
    EXPECT(out.controls().front().code == "bad_source");
}

TEST(aCallThatStaysFlatIsReportedSilentThenSound) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out, 10);
    s.handle(ControlMessage::start(2, "system"));
    for (int tenth = 0; tenth <= 105; ++tenth) c.deliver(audio(AudioFrame::Channel::Call, tenth / 10.0, 0));
    c.deliver(audio(AudioFrame::Channel::Call, 11, 0.4f));
    std::vector<ControlMessage> events;
    for (auto& m : out.controls())
        if (m.type == "silent" || m.type == "sound") events.push_back(m);
    EXPECT(events == (std::vector{ControlMessage::silent("call", 0), ControlMessage::sound("call")}));
}

TEST(stdinClosingStopsTheCapture) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::start(2, "system"));
    s.shutdown();
    EXPECT(c.stops == 1);
}

TEST(listInputsAnswersWithTheRequestsIdAndTheDefaultMarked) {
    FakeCapture c;
    Recorder out;
    session(c, out).handle(ControlMessage::listInputs(6));
    EXPECT(out.controls() == std::vector{ControlMessage::inputsList(6, kInputs)});
}

TEST(aMonitorSendsTheMicrophonesLevelAFewTimesASecondAndNoAudio) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::monitor(7, "AppleUSBAudioEngine:Jabra"));
    EXPECT(c.monitored == std::vector<std::string>{"AppleUSBAudioEngine:Jabra"});
    for (int step = 0; step < 25; ++step) c.deliver(audio(AudioFrame::Channel::Microphone, step * 0.02, step == 13 ? 0.75f : 0.125f));
    s.handle(ControlMessage::stop(8));
    EXPECT(c.stops == 1);
    for (auto& f : out.frames) EXPECT(std::holds_alternative<ControlMessage>(f));
    std::vector<float> peaks;
    for (auto& m : out.controls())
        if (m.type == "level") {
            EXPECT(m.channel == "microphone");
            peaks.push_back(*m.peak);
        }
    EXPECT(peaks == (std::vector<float>{0.125f, 0.125f, 0.75f, 0.125f}));
    EXPECT(out.controls().front() == ControlMessage::monitoring(7));
    EXPECT(out.controls().back() == ControlMessage::stopped(8));
}

TEST(aMonitorAndARecordingDoNotRunTogether) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::monitor(2));
    s.handle(ControlMessage::start(3, "system"));
    EXPECT(out.controls().back().code == "busy");
    EXPECT(c.started.empty());
    s.handle(ControlMessage::stop(4));
    s.handle(ControlMessage::start(5, "system"));
    s.handle(ControlMessage::monitor(6));
    EXPECT(out.controls().back().code == "busy");
    EXPECT(c.monitored == std::vector<std::string>{"default"});
}

TEST(aMonitorThatCannotOpenTheMicrophoneIsAnError) {
    FakeCapture c;
    c.fail = true;
    Recorder out;
    session(c, out).handle(ControlMessage::monitor(2));
    auto m = out.controls();
    EXPECT(m.size() == 1 && m[0].type == "error" && m[0].code == "capture_failed");
}

TEST(stdinClosingStopsTheMonitor) {
    FakeCapture c;
    Recorder out;
    auto s = session(c, out);
    s.handle(ControlMessage::monitor(2));
    s.shutdown();
    EXPECT(c.stops == 1);
}

TEST(anUnknownTypeIsAnErrorWithItsId) {
    FakeCapture c;
    Recorder out;
    ControlMessage m{"dance"};
    m.id = 9;
    session(c, out).handle(m);
    EXPECT(out.controls().front().code == "unknown_type" && out.controls().front().id == 9);
}

TEST(aCallApplicationLettingGoOfTheMicrophoneIsReportedWhileRecording) {
    FakeCapture c;
    Recorder out;
    std::set<std::uint32_t> holders{501};
    auto s = session(c, out, 10, [&] { return holders; });
    s.handle(ControlMessage::start(2, "system"));
    for (std::uint64_t t = 0; t <= 12; ++t) s.watchMicrophones(t * 1'000'000'000);
    holders.clear();
    for (std::uint64_t t = 13; t <= 20; ++t) s.watchMicrophones(t * 1'000'000'000);
    holders = {501};
    s.watchMicrophones(21'000'000'000);
    std::vector<std::string> types;
    for (const auto& m : out.controls())
        if (m.type.rfind("mic", 0) == 0) types.push_back(m.type);
    EXPECT(types == (std::vector<std::string>{"micReleased", "micTaken"}));
}

TEST(theMicrophoneIsNotWatchedOutsideARecording) {
    FakeCapture c;
    Recorder out;
    int asked = 0;
    auto s = session(c, out, 10, [&] {
        ++asked;
        return std::set<std::uint32_t>{};
    });
    s.watchMicrophones(0);
    s.handle(ControlMessage::start(2, "system"));
    s.watchMicrophones(1'000'000'000);
    s.handle(ControlMessage::stop(3));
    s.watchMicrophones(2'000'000'000);
    EXPECT(asked == 1);
}

// --- The meters ----------------------------------------------------------------------------------

constexpr std::uint64_t kSecond = 1'000'000'000;

TEST(tenSecondsOfZerosAreReportedOnceAtTenSeconds) {
    SilenceWatcher w(10);
    std::vector<SilenceWatcher::Event> events;
    for (int tick = 0; tick <= 120; ++tick)
        if (auto e = w.update(0, 5 * kSecond + tick * kSecond / 10)) events.push_back(*e);
    EXPECT(events == (std::vector{SilenceWatcher::Event{SilenceWatcher::Event::Kind::Silent, 5 * kSecond}}));
}

TEST(nineSecondsOfZerosAreNotSilence) {
    SilenceWatcher w(10);
    for (int tick = 0; tick <= 90; ++tick) EXPECT(!w.update(0, tick * kSecond / 10));
}

TEST(soundAfterSilenceIsReportedAndRearms) {
    SilenceWatcher w(10);
    w.update(0, 0);
    EXPECT(w.update(0, 10 * kSecond) == (SilenceWatcher::Event{SilenceWatcher::Event::Kind::Silent, 0}));
    EXPECT(w.update(0.3f, 11 * kSecond) == (SilenceWatcher::Event{SilenceWatcher::Event::Kind::Sound, 0}));
    EXPECT(!w.update(0, 12 * kSecond));
    EXPECT(w.update(0, 22 * kSecond) == (SilenceWatcher::Event{SilenceWatcher::Event::Kind::Silent, 12 * kSecond}));
}

TEST(speechInterruptsTheCountdown) {
    SilenceWatcher w(10);
    w.update(0, 0);
    w.update(0.2f, 6 * kSecond);
    EXPECT(!w.update(0, 12 * kSecond));
    EXPECT(!w.update(0, 21 * kSecond));
}

TEST(aQuietRoomIsNotSilenceButZerosAre) {
    SilenceWatcher w(1);
    w.update(0.0004f, 0);
    EXPECT(!w.update(0.0004f, 2 * kSecond));
}

TEST(aLevelIsTheHighestPeakOfItsIntervalAndComesOncePerInterval) {
    LevelMeter m(100);
    EXPECT(!m.update(0.25f, 0));
    EXPECT(!m.update(0.5f, 50));
    EXPECT(m.update(0.125f, 100) == 0.5f);
    EXPECT(!m.update(0.25f, 150));
    EXPECT(m.update(0, 200) == 0.25f);
}

TEST(aQuietIntervalAfterALoudOneReadsQuiet) {
    LevelMeter m(100);
    m.update(1, 0);
    EXPECT(m.update(1, 100) == 1.0f);
    EXPECT(!m.update(0, 150));
    EXPECT(m.update(0, 200) == 0.0f);
}

namespace {
std::vector<MicWatcher::Event> run(MicWatcher& w, const std::set<std::uint32_t>& holders, std::uint64_t from, std::uint64_t to) {
    std::vector<MicWatcher::Event> out;
    for (auto t = from; t <= to; ++t)
        if (auto e = w.update(holders, t * kSecond)) out.push_back(*e);
    return out;
}
using Mic = MicWatcher::Event;
}  // namespace

TEST(aCallApplicationLettingGoIsReportedOnceAfterFiveSeconds) {
    MicWatcher w(10, 5);
    EXPECT(run(w, {501}, 0, 60).empty());
    EXPECT(run(w, {}, 61, 65).empty());
    EXPECT(w.update({}, 66 * kSecond) == Mic::Released);
    EXPECT(run(w, {}, 67, 120).empty());
}

TEST(takingTheMicrophoneAgainIsReportedAndRearms) {
    MicWatcher w(10, 5);
    run(w, {501}, 0, 20);
    EXPECT(run(w, {}, 21, 30) == std::vector{Mic::Released});
    EXPECT(w.update({501}, 31 * kSecond) == Mic::Taken);
    EXPECT(run(w, {}, 32, 40) == std::vector{Mic::Released});
}

TEST(aShortDropOutIsNotTheEnd) {
    MicWatcher w(10, 5);
    run(w, {501}, 0, 20);
    EXPECT(run(w, {}, 21, 24).empty());
    EXPECT(run(w, {501}, 25, 40).empty());
}

TEST(nobodyHoldingTheMicrophoneAsksNothing) {
    MicWatcher w(10, 5);
    EXPECT(run(w, {}, 0, 120).empty());
}

TEST(aProcessThatHeldItBrieflyDoesNotCount) {
    MicWatcher w(10, 5);
    EXPECT(run(w, {777}, 0, 8).empty());
    EXPECT(run(w, {}, 9, 60).empty());
}

TEST(theEndWaitsForEveryHolder) {
    MicWatcher w(10, 5);
    run(w, {501, 502}, 0, 20);
    EXPECT(run(w, {502}, 21, 40).empty());
    EXPECT(run(w, {}, 41, 46) == std::vector{Mic::Released});
}

TEST(pisarsOwnProcessesNeverHoldTheMicrophoneForTheWatch) {
    std::vector<ProcessInfo> ps{
        {30, 1, "java.exe", false, true},                // the app
        {31, 30, "pisar-companion.exe", false, true},    // this companion
        {32, 30, "pisar-companion.exe", false, true},    // the sheet's monitor
        {40, 1, "Zoom.exe", true, true},
        {41, 1, "Spotify.exe", true, false},
    };
    EXPECT(micHolders(ps, {31, 30}, 30) == (std::set<std::uint32_t>{40}));
}

// --- The sources ----------------------------------------------------------------------------------

TEST(aSourceIsSystemOrAnAppByItsExecutable) {
    EXPECT(CaptureSource::fromWire("system") == (CaptureSource{CaptureSource::Kind::System, ""}));
    EXPECT(CaptureSource::fromWire("app:Zoom.exe") == (CaptureSource{CaptureSource::Kind::App, "Zoom.exe"}));
    EXPECT(!CaptureSource::fromWire("app:"));
    EXPECT(!CaptureSource::fromWire("zoom"));
}

TEST(aBrowsersAudioServiceCountsAsTheBrowserAndTheAppIsNeverOffered) {
    std::vector<ProcessInfo> ps{
        {1, 0, "explorer.exe", false},
        {10, 1, "chrome.exe", false},
        {11, 10, "chrome.exe", true},  // the audio service, a child of the browser
        {20, 1, "Zoom.exe", true},
        {30, 1, "java.exe", true},     // the app, the companion's parent
        {31, 30, "pisar-companion.exe", false},
        {40, 1, "svchost.exe", false},
    };
    auto sources = groupSources(ps, {31, 30}, [](const std::string& exe) -> std::optional<std::string> {
        if (exe == "chrome.exe") return std::string("Google Chrome");
        return std::nullopt;
    });
    EXPECT(sources == (std::vector<ControlMessage::Source>{{"system", "All system sound", std::nullopt},
                                                           {"app:chrome.exe", "Google Chrome", "chrome.exe"},
                                                           {"app:Zoom.exe", "Zoom.exe", "Zoom.exe"}}));
    EXPECT(rootOf(ps, "chrome.exe") == 10u);
    EXPECT(rootOf(ps, "CHROME.EXE") == 10u);
    EXPECT(!rootOf(ps, "teams.exe"));
}

TEST(ofTwoInstancesTheOnePlayingIsCaptured) {
    // Two PowerShell windows; the second, with the higher pid, plays. Seen live on 2026-12-01: the lowest
    // pid captured silence.
    std::vector<ProcessInfo> ps{
        {1, 0, "explorer.exe", false},
        {5, 1, "powershell.exe", false},
        {9, 1, "powershell.exe", true},
    };
    EXPECT(rootOf(ps, "powershell.exe") == 9u);
    ps[2].playing = false;
    EXPECT(rootOf(ps, "powershell.exe") == 5u);
}

// --- The executable over real pipes ----------------------------------------------------------------

namespace {

struct Child {
    HANDLE process = nullptr;
    HANDLE in = nullptr;   // our end of its stdin
    HANDLE out = nullptr;  // our end of its stdout

    static Child run(const std::string& exe) {
        SECURITY_ATTRIBUTES sa{sizeof sa, nullptr, TRUE};
        HANDLE inRead, inWrite, outRead, outWrite;
        CreatePipe(&inRead, &inWrite, &sa, 0);
        CreatePipe(&outRead, &outWrite, &sa, 0);
        SetHandleInformation(inWrite, HANDLE_FLAG_INHERIT, 0);
        SetHandleInformation(outRead, HANDLE_FLAG_INHERIT, 0);
        // The companion's log goes to PISAR_COMPANION_LOG when it names a file, else nowhere.
        char* logPath = nullptr;
        std::size_t logLen = 0;
        HANDLE nul = nullptr;
        if (!_dupenv_s(&logPath, &logLen, "PISAR_COMPANION_LOG") && logPath) {
            nul = CreateFileA(logPath, FILE_APPEND_DATA, FILE_SHARE_READ | FILE_SHARE_WRITE, &sa, OPEN_ALWAYS, 0, nullptr);
            free(logPath);
        } else {
            nul = CreateFileW(L"NUL", GENERIC_WRITE, FILE_SHARE_WRITE, &sa, OPEN_EXISTING, 0, nullptr);
        }
        STARTUPINFOA si{};
        si.cb = sizeof si;
        si.dwFlags = STARTF_USESTDHANDLES;
        si.hStdInput = inRead;
        si.hStdOutput = outWrite;
        si.hStdError = nul;
        PROCESS_INFORMATION pi{};
        std::string cmd = "\"" + exe + "\"";
        BOOL ok = CreateProcessA(nullptr, cmd.data(), nullptr, nullptr, TRUE, CREATE_NO_WINDOW, nullptr, nullptr, &si, &pi);
        CloseHandle(inRead);
        CloseHandle(outWrite);
        CloseHandle(nul);
        if (!ok) throw Failure{"cannot start " + exe};
        CloseHandle(pi.hThread);
        return {pi.hProcess, inWrite, outRead};
    }

    void send(const WireFrame& f) {
        auto b = encode(f);
        DWORD w = 0;
        WriteFile(in, b.data(), static_cast<DWORD>(b.size()), &w, nullptr);
    }

    void closeStdin() {
        CloseHandle(in);
        in = nullptr;
    }

    /// Frames until `count` arrived or `timeoutMs` passed.
    std::vector<WireFrame> read(WireReader& reader, std::size_t count, DWORD timeoutMs) {
        std::vector<WireFrame> frames;
        auto deadline = GetTickCount64() + timeoutMs;
        std::uint8_t buf[65536];
        while (frames.size() < count && GetTickCount64() < deadline) {
            DWORD avail = 0;
            if (!PeekNamedPipe(out, nullptr, 0, nullptr, &avail, nullptr)) break;
            if (avail == 0) {
                Sleep(5);
                continue;
            }
            DWORD n = 0;
            if (!ReadFile(out, buf, std::min<DWORD>(avail, sizeof buf), &n, nullptr) || n == 0) break;
            for (auto& f : reader.feed(buf, n)) frames.push_back(std::move(f));
        }
        return frames;
    }

    DWORD exitCode(DWORD timeoutMs) {
        if (WaitForSingleObject(process, timeoutMs) != WAIT_OBJECT_0) {
            TerminateProcess(process, 99);
            return 99;
        }
        DWORD code = 0;
        GetExitCodeProcess(process, &code);
        return code;
    }

    ~Child() {
        if (in) CloseHandle(in);
        if (out) CloseHandle(out);
        if (process) CloseHandle(process);
    }
};

}  // namespace

TEST(theBinaryAnswersHelloListSourcesAndListInputsAndExitsWhenStdinCloses) {
    auto child = Child::run(PISAR_COMPANION_EXE);
    child.send(ControlMessage::appHello());
    child.send(ControlMessage::listSources(1));
    child.send(ControlMessage::listInputs(2));
    WireReader reader;
    auto frames = child.read(reader, 3, 10'000);
    child.closeStdin();
    EXPECT(child.exitCode(10'000) == 0);
    EXPECT(frames.size() == 3);
    EXPECT(std::get<ControlMessage>(frames[0]) == ControlMessage::hello());
    auto sources = std::get<ControlMessage>(frames[1]);
    EXPECT(sources.type == "sources" && sources.id == 1 && sources.sources && sources.sources->front().id == "system");
    auto inputs = std::get<ControlMessage>(frames[2]);
    EXPECT(inputs.type == "inputs" && inputs.id == 2 && inputs.inputs);
    int defaults = 0;
    for (auto& i : *inputs.inputs) defaults += i.isDefault ? 1 : 0;
    EXPECT(defaults <= 1);
}

TEST(theBinarySaysStoppedAfterTheLastAudioFrame) {
    // A monitor needs a microphone; a machine without one answers capture_failed, which is also an answer.
    auto child = Child::run(PISAR_COMPANION_EXE);
    child.send(ControlMessage::appHello());
    child.send(ControlMessage::monitor(1));
    WireReader reader;
    auto first = child.read(reader, 2, 10'000);
    EXPECT(first.size() >= 2);
    auto answer = std::get<ControlMessage>(first[1]);
    if (answer.type == "monitoring") {
        Sleep(300);
        child.send(ControlMessage::stop(2));
        auto rest = child.read(reader, 1000, 2'000);
        EXPECT(!rest.empty());
        EXPECT(std::get<ControlMessage>(rest.back()) == ControlMessage::stopped(2));
    } else {
        EXPECT(answer.type == "error" && answer.code == "capture_failed");
    }
    child.closeStdin();
    EXPECT(child.exitCode(10'000) == 0);
}

// --- A real capture, on request --------------------------------------------------------------------

// PISAR_LIVE_CAPTURE=<seconds> [PISAR_LIVE_SOURCE=system|app:<exe>]: records through the executable and
// prints what each channel delivered. It fails when a channel's sample indices are not continuous.
TEST(liveCaptureOnRequest) {
    char* seconds = nullptr;
    std::size_t len = 0;
    if (_dupenv_s(&seconds, &len, "PISAR_LIVE_CAPTURE") || !seconds) return;
    double duration = std::atof(seconds);
    free(seconds);
    std::string source = "system";
    char* s = nullptr;
    if (!_dupenv_s(&s, &len, "PISAR_LIVE_SOURCE") && s) {
        source = s;
        free(s);
    }
    auto child = Child::run(PISAR_COMPANION_EXE);
    child.send(ControlMessage::appHello());
    child.send(ControlMessage::start(1, source));
    WireReader reader;
    // One read can bring more than two frames: `started` is the second, and audio only after it.
    auto frames = child.read(reader, 2, 10'000);
    EXPECT(frames.size() >= 2);
    auto started = std::get<ControlMessage>(frames[1]);
    std::cout << "    start " << source << ": " << started.json() << "\n";
    EXPECT(started.type == "started");
    auto t0 = GetTickCount64();
    std::vector<WireFrame> all(frames.begin() + 2, frames.end());
    auto more = child.read(reader, SIZE_MAX, static_cast<DWORD>(duration * 1000));
    all.insert(all.end(), more.begin(), more.end());
    child.send(ControlMessage::stop(2));
    auto rest = child.read(reader, SIZE_MAX, 2'000);
    all.insert(all.end(), rest.begin(), rest.end());
    child.closeStdin();
    EXPECT(child.exitCode(10'000) == 0);
    double elapsed = (GetTickCount64() - t0) / 1000.0;
    struct Stats {
        std::size_t frames = 0, samples = 0, gaps = 0, gapSamples = 0;
        std::uint64_t next = 0, firstSample = 0, firstHost = 0, lastHost = 0;
        float peak = 0;
        std::uint16_t channels = 0;
    };
    std::map<int, Stats> stats;
    for (auto& f : all) {
        if (auto m = std::get_if<ControlMessage>(&f)) {
            std::cout << "    event " << m->json() << "\n";
            continue;
        }
        auto& a = std::get<AudioFrame>(f);
        auto& st = stats[static_cast<int>(a.channel)];
        if (st.frames && a.firstSample != st.next) {
            ++st.gaps;
            st.gapSamples += static_cast<std::size_t>(a.firstSample - st.next);
        }
        if (!st.frames) {
            st.firstHost = a.hostTimeNanos;
            st.firstSample = a.firstSample;
        }
        st.lastHost = a.hostTimeNanos;
        st.next = a.firstSample + a.frameCount();
        st.frames++;
        st.samples += a.frameCount();
        st.channels = a.channels;
        st.peak = std::max(st.peak, peakOf(a.samples));
    }
    for (auto& [ch, st] : stats) {
        double counted = (st.next - st.firstSample) / 48000.0;   // what the indices say passed
        double hostSpan = (st.lastHost - st.firstHost) / 1e9;    // what the clock says, to the last frame's start
        std::cout << "    " << (ch == 0 ? "call" : "microphone") << ": " << st.frames << " frames, " << st.samples / 48000.0 << " s of audio, "
                  << st.channels << " ch, peak " << st.peak << ", " << st.gaps << " gaps of " << st.gapSamples / 48000.0 << " s, indices span "
                  << counted << " s, host span " << hostSpan << " s (+ the last frame)\n";
        // Nothing is lost without a gap: the indices cover the host time, to within a frame or two.
        EXPECT(counted >= hostSpan && counted - hostSpan < 0.05);
    }
    std::cout << "    over " << elapsed << " s\n";
    EXPECT(stats.count(0) && stats.count(1));
}

int main() {
    for (auto& [name, test] : registry()) {
        try {
            test();
            std::cout << "ok   " << name << "\n";
        } catch (const Failure& f) {
            ++failures;
            std::cout << "FAIL " << name << "\n     " << f.what << "\n";
        } catch (const std::exception& e) {
            ++failures;
            std::cout << "FAIL " << name << "\n     threw " << e.what() << "\n";
        }
    }
    std::cout << registry().size() << " tests, " << failures << " failed\n";
    return failures ? 1 : 0;
}
