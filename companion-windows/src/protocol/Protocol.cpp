#include "Protocol.h"

#include <cstring>

#include "Json.h"

namespace pisar {

namespace {

template <typename T>
void appendLE(std::vector<std::uint8_t>& out, T value) {
    for (std::size_t i = 0; i < sizeof(T); ++i) out.push_back(static_cast<std::uint8_t>(value >> (8 * i)));
}

template <typename T>
T readLE(const std::uint8_t* p) {
    T value = 0;
    for (std::size_t i = 0; i < sizeof(T); ++i) value |= static_cast<T>(p[i]) << (8 * i);
    return value;
}

const json::Value* field(const json::Object& o, const char* key) {
    auto it = o.find(key);
    return it == o.end() || std::holds_alternative<std::nullptr_t>(it->second.v) ? nullptr : &it->second;
}

std::optional<std::string> str(const json::Object& o, const char* key) {
    if (auto v = field(o, key); v && v->string()) return *v->string();
    return std::nullopt;
}

}  // namespace

std::string ControlMessage::json() const {
    json::Object o;
    o["type"] = type;
    if (id) o["id"] = *id;
    if (role) o["role"] = *role;
    if (protocol) o["protocol"] = *protocol;
    if (sources) {
        json::Array a;
        for (const auto& s : *sources) {
            json::Object e{{"id", s.id}, {"name", s.name}};
            if (s.bundleId) e["bundleId"] = *s.bundleId;
            a.emplace_back(std::move(e));
        }
        o["sources"] = std::move(a);
    }
    if (source) o["source"] = *source;
    if (microphone) o["microphone"] = *microphone;
    if (code) o["code"] = *code;
    if (message) o["message"] = *message;
    if (channel) o["channel"] = *channel;
    if (flatSinceNanos) o["flatSinceNanos"] = *flatSinceNanos;
    if (which) o["which"] = *which;
    if (permission) o["permission"] = *permission;
    if (inputs) {
        json::Array a;
        for (const auto& in : *inputs) a.emplace_back(json::Object{{"id", in.id}, {"name", in.name}, {"isDefault", in.isDefault}});
        o["inputs"] = std::move(a);
    }
    if (peak) o["peak"] = *peak;
    if (grants) o["grants"] = json::Object{{"microphone", grants->microphone}, {"systemAudio", grants->systemAudio}};
    return json::write(o);
}

ControlMessage ControlMessage::fromJson(const std::string& text) {
    json::Value root = json::parse(text);
    const json::Object* o = root.object();
    if (!o) throw WireError("a control payload is not a JSON object");
    ControlMessage m;
    auto type = str(*o, "type");
    if (!type) throw WireError("a control message without a type");
    m.type = *type;
    if (auto v = field(*o, "id")) {
        std::int64_t n;
        if (!v->integer(n)) throw WireError("id is not an integer");
        m.id = n;
    }
    m.role = str(*o, "role");
    m.protocol = str(*o, "protocol");
    m.source = str(*o, "source");
    m.microphone = str(*o, "microphone");
    m.code = str(*o, "code");
    m.message = str(*o, "message");
    m.channel = str(*o, "channel");
    m.which = str(*o, "which");
    m.permission = str(*o, "permission");
    if (auto v = field(*o, "flatSinceNanos")) {
        if (auto u = std::get_if<std::uint64_t>(&v->v)) m.flatSinceNanos = *u;
        else if (auto i = std::get_if<std::int64_t>(&v->v); i && *i >= 0) m.flatSinceNanos = static_cast<std::uint64_t>(*i);
    }
    if (auto v = field(*o, "peak")) {
        double d;
        if (v->number(d)) m.peak = static_cast<float>(d);
    }
    if (auto v = field(*o, "sources"); v && v->array()) {
        std::vector<Source> list;
        for (const auto& e : *v->array()) {
            if (!e.object()) throw WireError("a source is not an object");
            auto sid = str(*e.object(), "id");
            auto name = str(*e.object(), "name");
            if (!sid || !name) throw WireError("a source without id or name");
            list.push_back({*sid, *name, str(*e.object(), "bundleId")});
        }
        m.sources = std::move(list);
    }
    if (auto v = field(*o, "inputs"); v && v->array()) {
        std::vector<Input> list;
        for (const auto& e : *v->array()) {
            if (!e.object()) throw WireError("an input is not an object");
            auto iid = str(*e.object(), "id");
            auto name = str(*e.object(), "name");
            if (!iid || !name) throw WireError("an input without id or name");
            bool isDefault = false;
            if (auto d = field(*e.object(), "isDefault"); d && d->boolean()) isDefault = *d->boolean();
            list.push_back({*iid, *name, isDefault});
        }
        m.inputs = std::move(list);
    }
    if (auto v = field(*o, "grants"); v && v->object()) {
        auto microphone = str(*v->object(), "microphone");
        auto systemAudio = str(*v->object(), "systemAudio");
        if (!microphone || !systemAudio) throw WireError("grants without microphone or systemAudio");
        m.grants = Grants{*microphone, *systemAudio};
    }
    return m;
}

ControlMessage ControlMessage::hello() {
    ControlMessage m{"hello"};
    m.role = "companion";
    m.protocol = kProtocol.text();
    return m;
}
ControlMessage ControlMessage::sourcesList(std::int64_t id, std::vector<Source> sources) {
    ControlMessage m{"sources"};
    m.id = id;
    m.sources = std::move(sources);
    return m;
}
ControlMessage ControlMessage::started(std::int64_t id) {
    ControlMessage m{"started"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::stopped(std::int64_t id) {
    ControlMessage m{"stopped"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::error(std::optional<std::int64_t> id, std::string code, std::string message) {
    ControlMessage m{"error"};
    m.id = id;
    m.code = std::move(code);
    m.message = std::move(message);
    return m;
}
ControlMessage ControlMessage::silent(std::string channel, std::uint64_t flatSinceNanos) {
    ControlMessage m{"silent"};
    m.channel = std::move(channel);
    m.flatSinceNanos = flatSinceNanos;
    return m;
}
ControlMessage ControlMessage::sound(std::string channel) {
    ControlMessage m{"sound"};
    m.channel = std::move(channel);
    return m;
}
ControlMessage ControlMessage::deviceChanged(std::string which) {
    ControlMessage m{"deviceChanged"};
    m.which = std::move(which);
    return m;
}
ControlMessage ControlMessage::permissionDenied(std::string permission) {
    ControlMessage m{"permissionDenied"};
    m.permission = std::move(permission);
    return m;
}
ControlMessage ControlMessage::inputsList(std::int64_t id, std::vector<Input> inputs) {
    ControlMessage m{"inputs"};
    m.id = id;
    m.inputs = std::move(inputs);
    return m;
}
ControlMessage ControlMessage::monitoring(std::int64_t id) {
    ControlMessage m{"monitoring"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::level(std::string channel, float peak) {
    ControlMessage m{"level"};
    m.channel = std::move(channel);
    m.peak = peak;
    return m;
}
ControlMessage ControlMessage::micReleased() { return ControlMessage{"micReleased"}; }
ControlMessage ControlMessage::micTaken() { return ControlMessage{"micTaken"}; }
ControlMessage ControlMessage::permissions(std::int64_t id, Grants grants) {
    ControlMessage m{"permissions"};
    m.id = id;
    m.grants = std::move(grants);
    return m;
}
ControlMessage ControlMessage::appHello() {
    ControlMessage m{"hello"};
    m.role = "app";
    m.protocol = kProtocol.text();
    return m;
}
ControlMessage ControlMessage::listSources(std::int64_t id) {
    ControlMessage m{"listSources"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::start(std::int64_t id, std::string source, std::string microphone) {
    ControlMessage m{"start"};
    m.id = id;
    m.source = std::move(source);
    m.microphone = std::move(microphone);
    return m;
}
ControlMessage ControlMessage::stop(std::int64_t id) {
    ControlMessage m{"stop"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::listInputs(std::int64_t id) {
    ControlMessage m{"listInputs"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::monitor(std::int64_t id, std::string microphone) {
    ControlMessage m{"monitor"};
    m.id = id;
    m.microphone = std::move(microphone);
    return m;
}

ControlMessage ControlMessage::checkPermissions(std::int64_t id) {
    ControlMessage m{"checkPermissions"};
    m.id = id;
    return m;
}
ControlMessage ControlMessage::requestPermission(std::int64_t id, std::string permission) {
    ControlMessage m{"requestPermission"};
    m.id = id;
    m.permission = std::move(permission);
    return m;
}

std::vector<std::uint8_t> AudioFrame::payload() const {
    std::vector<std::uint8_t> out;
    out.reserve(kHeaderSize + samples.size() * 4);
    out.push_back(static_cast<std::uint8_t>(channel));
    appendLE(out, sampleRate);
    appendLE(out, channels);
    appendLE(out, firstSample);
    appendLE(out, hostTimeNanos);
    for (float s : samples) {
        std::uint32_t bits;
        std::memcpy(&bits, &s, 4);
        appendLE(out, bits);
    }
    return out;
}

AudioFrame AudioFrame::decode(const std::uint8_t* p, std::size_t count) {
    if (count < kHeaderSize) throw WireError("an audio payload of " + std::to_string(count) + " bytes is shorter than its header");
    if (p[0] > 1) throw WireError("unknown channel " + std::to_string(p[0]));
    AudioFrame f;
    f.channel = static_cast<Channel>(p[0]);
    f.sampleRate = readLE<std::uint32_t>(p + 1);
    f.channels = readLE<std::uint16_t>(p + 5);
    f.firstSample = readLE<std::uint64_t>(p + 7);
    f.hostTimeNanos = readLE<std::uint64_t>(p + 15);
    std::size_t sampleBytes = count - kHeaderSize;
    if (sampleBytes % 4 != 0 || f.channels == 0 || (sampleBytes / 4) % f.channels != 0) {
        throw WireError(std::to_string(sampleBytes) + " bytes of samples do not make whole frames of " + std::to_string(f.channels) + " channels");
    }
    f.samples.resize(sampleBytes / 4);
    for (std::size_t i = 0; i < f.samples.size(); ++i) {
        std::uint32_t bits = readLE<std::uint32_t>(p + kHeaderSize + i * 4);
        std::memcpy(&f.samples[i], &bits, 4);
    }
    return f;
}

std::vector<std::uint8_t> encode(const WireFrame& frame) {
    std::uint8_t kind;
    std::vector<std::uint8_t> payload;
    if (auto m = std::get_if<ControlMessage>(&frame)) {
        kind = 1;
        std::string text = m->json();
        payload.assign(text.begin(), text.end());
    } else {
        kind = 2;
        payload = std::get<AudioFrame>(frame).payload();
    }
    std::vector<std::uint8_t> out;
    out.reserve(5 + payload.size());
    appendLE(out, static_cast<std::uint32_t>(payload.size() + 1));
    out.push_back(kind);
    out.insert(out.end(), payload.begin(), payload.end());
    return out;
}

std::vector<WireFrame> WireReader::feed(const std::uint8_t* data, std::size_t size) {
    buffer_.insert(buffer_.end(), data, data + size);
    std::vector<WireFrame> frames;
    std::size_t start = 0;
    while (buffer_.size() - start >= 4) {
        std::size_t length = readLE<std::uint32_t>(buffer_.data() + start);
        std::size_t offset = consumed_ + start;
        if (length == 0) throw WireError("a frame of length 0 at " + std::to_string(offset));
        if (length > kMaxFrameLength) throw WireError("a frame of " + std::to_string(length) + " bytes at " + std::to_string(offset));
        if (buffer_.size() - start - 4 < length) break;
        std::uint8_t kind = buffer_[start + 4];
        const std::uint8_t* payload = buffer_.data() + start + 5;
        std::size_t count = length - 1;
        if (kind == 1) {
            try {
                frames.emplace_back(ControlMessage::fromJson(std::string(reinterpret_cast<const char*>(payload), count)));
            } catch (const std::exception& e) {
                throw WireError("control frame at " + std::to_string(offset) + ": " + e.what());
            }
        } else if (kind == 2) {
            frames.emplace_back(AudioFrame::decode(payload, count));
        } else {
            throw WireError("unknown kind " + std::to_string(kind) + " at " + std::to_string(offset));
        }
        start += 4 + length;
    }
    buffer_.erase(buffer_.begin(), buffer_.begin() + static_cast<std::ptrdiff_t>(start));
    consumed_ += start;
    return frames;
}

}  // namespace pisar
