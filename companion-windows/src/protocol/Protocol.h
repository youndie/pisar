#pragma once

// The companion protocol (docs/api/endpoint-companion-protocol.md), as companion-macos speaks it: the
// same frames, the same messages, the same JSON. protocol/fixtures/ holds the bytes both ends are held to.

#include <cstdint>
#include <optional>
#include <stdexcept>
#include <string>
#include <variant>
#include <vector>

namespace pisar {

/// The version named in `hello`. 0.2 added the inputs, the microphone's monitor and `level` (B-35); 0.3
/// `micReleased` and `micTaken` (B-76); 0.4 `checkPermissions`, `requestPermission` and `permissions` (B-49).
struct ProtocolVersion {
    int major = 0;
    int minor = 2;
    std::string text() const { return std::to_string(major) + "." + std::to_string(minor); }
};
inline constexpr ProtocolVersion kProtocol{0, 4};

/// One flat message with optional fields, so a field a later minor version adds is ignored, not fatal.
struct ControlMessage {
    struct Source {
        std::string id;
        std::string name;
        std::optional<std::string> bundleId;
        bool operator==(const Source&) const = default;
    };
    struct Input {
        std::string id;
        std::string name;
        bool isDefault = false;
        bool operator==(const Input&) const = default;
    };
    /// What the system allows (0.4): `granted`, `denied` or `undetermined` for each.
    struct Grants {
        std::string microphone;
        std::string systemAudio;
        bool operator==(const Grants&) const = default;
    };

    std::string type;
    std::optional<std::int64_t> id;
    std::optional<std::string> role;
    std::optional<std::string> protocol;
    std::optional<std::vector<Source>> sources;
    std::optional<std::string> source;
    std::optional<std::string> microphone;
    std::optional<std::string> code;
    std::optional<std::string> message;
    std::optional<std::string> channel;
    std::optional<std::uint64_t> flatSinceNanos;
    std::optional<std::string> which;
    std::optional<std::string> permission;
    std::optional<std::vector<Input>> inputs;
    std::optional<float> peak;
    std::optional<Grants> grants;

    bool operator==(const ControlMessage&) const = default;

    std::string json() const;
    static ControlMessage fromJson(const std::string& text);

    // What the companion sends.
    static ControlMessage hello();
    static ControlMessage sourcesList(std::int64_t id, std::vector<Source> sources);
    static ControlMessage started(std::int64_t id);
    static ControlMessage stopped(std::int64_t id);
    static ControlMessage error(std::optional<std::int64_t> id, std::string code, std::string message);
    static ControlMessage silent(std::string channel, std::uint64_t flatSinceNanos);
    static ControlMessage sound(std::string channel);
    static ControlMessage deviceChanged(std::string which);
    static ControlMessage permissionDenied(std::string permission);
    static ControlMessage inputsList(std::int64_t id, std::vector<Input> inputs);
    static ControlMessage monitoring(std::int64_t id);
    static ControlMessage level(std::string channel, float peak);
    /// Every other process that held a microphone during the recording let go of it (0.3).
    static ControlMessage micReleased();
    /// One took a microphone again after `micReleased` (0.3).
    static ControlMessage micTaken();
    /// The answer to `checkPermissions` and to `requestPermission` (0.4).
    static ControlMessage permissions(std::int64_t id, Grants grants);

    // What the app sends; here so the tests can name what they expect to read.
    static ControlMessage appHello();
    static ControlMessage listSources(std::int64_t id);
    static ControlMessage start(std::int64_t id, std::string source, std::string microphone = "default");
    static ControlMessage stop(std::int64_t id);
    static ControlMessage listInputs(std::int64_t id);
    static ControlMessage monitor(std::int64_t id, std::string microphone = "default");
    static ControlMessage checkPermissions(std::int64_t id);
    static ControlMessage requestPermission(std::int64_t id, std::string permission);
};

/// PCM of one channel: where its first sample sits on that channel's own counter and in host time.
struct AudioFrame {
    enum class Channel : std::uint8_t { Call = 0, Microphone = 1 };

    Channel channel = Channel::Call;
    std::uint32_t sampleRate = 48000;
    std::uint16_t channels = 1;
    std::uint64_t firstSample = 0;
    std::uint64_t hostTimeNanos = 0;
    /// Interleaved, `channels` per frame.
    std::vector<float> samples;

    bool operator==(const AudioFrame&) const = default;
    std::size_t frameCount() const { return channels == 0 ? 0 : samples.size() / channels; }

    static constexpr std::size_t kHeaderSize = 1 + 4 + 2 + 8 + 8;
    std::vector<std::uint8_t> payload() const;
    static AudioFrame decode(const std::uint8_t* bytes, std::size_t count);
};

struct WireError : std::runtime_error {
    using std::runtime_error::runtime_error;
};

/// One frame: a little-endian length, a kind (1 control, 2 audio), a payload.
using WireFrame = std::variant<ControlMessage, AudioFrame>;

inline constexpr std::size_t kMaxFrameLength = 16u << 20;

std::vector<std::uint8_t> encode(const WireFrame& frame);

/// Bytes in as a pipe delivers them, whole frames out. A broken frame stops the reader with its offset:
/// it never skips ahead to guess where the next one starts.
class WireReader {
public:
    std::vector<WireFrame> feed(const std::uint8_t* data, std::size_t size);

private:
    std::vector<std::uint8_t> buffer_;
    std::size_t consumed_ = 0;
};

}  // namespace pisar
