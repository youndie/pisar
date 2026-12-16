#include "Session.h"

namespace pisar {

Session::Session(std::function<std::vector<ControlMessage::Source>()> sources,
                 std::function<std::vector<ControlMessage::Input>()> inputs,
                 CaptureBackend& backend,
                 Emit emit,
                 double silenceWindowSeconds,
                 std::function<std::set<std::uint32_t>()> micHolders)
    : sources_(std::move(sources)),
      inputs_(std::move(inputs)),
      backend_(backend),
      emit_(std::move(emit)),
      window_(silenceWindowSeconds),
      micHolders_(std::move(micHolders)) {}

void Session::setMicWatcher(std::optional<MicWatcher> watcher) {
    std::lock_guard lock(micLock_);
    micWatcher_ = std::move(watcher);
}

void Session::watchMicrophones(std::uint64_t nowNanos) {
    {
        std::lock_guard lock(micLock_);
        if (!micWatcher_ || !micHolders_) return;
    }
    auto holders = micHolders_();
    std::optional<MicWatcher::Event> event;
    {
        std::lock_guard lock(micLock_);
        if (micWatcher_) event = micWatcher_->update(holders, nowNanos);
    }
    if (event == MicWatcher::Event::Released) emit_(ControlMessage::micReleased());
    else if (event == MicWatcher::Event::Taken) emit_(ControlMessage::micTaken());
}

void Session::handle(const WireFrame& frame) {
    const ControlMessage* m = std::get_if<ControlMessage>(&frame);
    if (!m) {
        emit_(ControlMessage::error(std::nullopt, "unexpected_audio", "the app sends no audio"));
        return;
    }
    const std::int64_t id = m->id.value_or(0);
    if (m->type == "hello") {
        emit_(ControlMessage::hello());
    } else if (m->type == "listSources") {
        emit_(ControlMessage::sourcesList(id, sources_()));
    } else if (m->type == "listInputs") {
        emit_(ControlMessage::inputsList(id, inputs_()));
    } else if (m->type == "start") {
        start(*m);
    } else if (m->type == "monitor") {
        monitor(*m);
    } else if (m->type == "checkPermissions") {
        emit_(ControlMessage::permissions(id, grants()));
    } else if (m->type == "requestPermission") {
        // Nothing to ask on Windows: the answer is the status, at once.
        if (m->permission == "microphone" || m->permission == "systemAudio")
            emit_(ControlMessage::permissions(id, grants()));
        else
            emit_(ControlMessage::error(m->id, "bad_permission", "unknown permission " + m->permission.value_or("nil")));
    } else if (m->type == "stop") {
        setMicWatcher(std::nullopt);
        if (recording_ || monitoring_) {
            backend_.stop();
            recording_ = false;
            monitoring_ = false;
        }
        emit_(ControlMessage::stopped(id));
    } else {
        emit_(ControlMessage::error(m->id, "unknown_type", "unknown message type " + m->type));
    }
}

void Session::shutdown() {
    setMicWatcher(std::nullopt);
    if (recording_ || monitoring_) {
        backend_.stop();
        recording_ = false;
        monitoring_ = false;
    }
}

void Session::refuse(std::int64_t id, const CaptureError& e) {
    emit_(ControlMessage::error(id, "capture_failed", e.what()));
    if (e.deniedPermission) emit_(ControlMessage::permissionDenied(*e.deniedPermission));
}

void Session::start(const ControlMessage& m) {
    const std::int64_t id = m.id.value_or(0);
    if (recording_ || monitoring_) {
        emit_(ControlMessage::error(id, "busy", recording_ ? "a recording is running" : "a microphone is monitored"));
        return;
    }
    auto source = m.source ? CaptureSource::fromWire(*m.source) : std::nullopt;
    if (!source) {
        emit_(ControlMessage::error(id, "bad_source", "unknown source " + m.source.value_or("nil")));
        return;
    }
    {
        std::lock_guard lock(watcherLock_);
        watchers_.clear();
        watchers_.emplace(AudioFrame::Channel::Call, SilenceWatcher(window_));
        watchers_.emplace(AudioFrame::Channel::Microphone, SilenceWatcher(window_));
    }
    // WASAPI's threads deliver as soon as the clients start, before `started` is out; they wait here until
    // it is, so the app reads `started` first and audio after it, as the protocol says.
    std::lock_guard gate(startGate_);
    try {
        backend_.start(
            *source, m.microphone.value_or("default"), [this](const AudioFrame& f) { deliver(f); },
            [this](const std::string& which) { emit_(ControlMessage::deviceChanged(which)); });
    } catch (const CaptureError& e) {
        refuse(id, e);
        return;
    } catch (const std::exception& e) {
        refuse(id, CaptureError(e.what()));
        return;
    }
    recording_ = true;
    setMicWatcher(MicWatcher());
    emit_(ControlMessage::started(id));
}

void Session::monitor(const ControlMessage& m) {
    const std::int64_t id = m.id.value_or(0);
    if (recording_ || monitoring_) {
        emit_(ControlMessage::error(id, "busy", recording_ ? "a recording is running" : "a microphone is monitored"));
        return;
    }
    {
        std::lock_guard lock(meterLock_);
        meter_ = LevelMeter();
    }
    try {
        backend_.monitor(m.microphone.value_or("default"), [this](const AudioFrame& f) { measure(f); });
    } catch (const CaptureError& e) {
        refuse(id, e);
        return;
    } catch (const std::exception& e) {
        refuse(id, CaptureError(e.what()));
        return;
    }
    monitoring_ = true;
    emit_(ControlMessage::monitoring(id));
}

void Session::measure(const AudioFrame& frame) {
    float peak = peakOf(frame.samples);
    std::optional<float> level;
    {
        std::lock_guard lock(meterLock_);
        level = meter_.update(peak, frame.hostTimeNanos);
    }
    if (level) emit_(ControlMessage::level("microphone", *level));
}

void Session::deliver(const AudioFrame& frame) {
    { std::lock_guard gate(startGate_); }
    emit_(frame);
    float peak = peakOf(frame.samples);
    std::optional<SilenceWatcher::Event> event;
    {
        std::lock_guard lock(watcherLock_);
        auto it = watchers_.find(frame.channel);
        if (it != watchers_.end()) event = it->second.update(peak, frame.hostTimeNanos);
    }
    if (!event) return;
    const char* channel = frame.channel == AudioFrame::Channel::Call ? "call" : "microphone";
    if (event->kind == SilenceWatcher::Event::Kind::Silent) emit_(ControlMessage::silent(channel, event->flatSinceNanos));
    else emit_(ControlMessage::sound(channel));
}

}  // namespace pisar
