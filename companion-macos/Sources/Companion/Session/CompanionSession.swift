import Foundation

/// The companion's side of the conversation (endpoint-companion-protocol): answers the app's control
/// messages, forwards audio, and turns flat levels into `silent` and `sound`. It writes nothing
/// itself: every frame goes to `emit`, which the executable serialises onto stdout.
public final class CompanionSession {
    private let sources: () -> [ControlMessage.Source]
    private let backend: CaptureBackend
    private let emit: (WireFrame) -> Void
    private let windowSeconds: Double
    private var recording = false
    private var watchers: [AudioFrame.Channel: SilenceWatcher] = [:]
    private let watcherLock = NSLock()

    public init(
        sources: @escaping () -> [ControlMessage.Source],
        backend: CaptureBackend,
        silenceWindowSeconds: Double = 10,
        emit: @escaping (WireFrame) -> Void
    ) {
        self.sources = sources
        self.backend = backend
        self.windowSeconds = silenceWindowSeconds
        self.emit = emit
    }

    /// One frame from the app.
    public func handle(_ frame: WireFrame) {
        guard case .control(let message) = frame else {
            emit(.control(.error(code: "unexpected_audio", message: "the app sends no audio")))
            return
        }
        switch message.type {
        case "hello":
            emit(.control(.hello()))
        case "listSources":
            emit(.control(.sources(id: message.id ?? 0, sources())))
        case "start":
            start(message)
        case "stop":
            if recording {
                backend.stop()
                recording = false
            }
            emit(.control(.stopped(id: message.id ?? 0)))
        default:
            emit(.control(.error(id: message.id, code: "unknown_type", message: "unknown message type \(message.type)")))
        }
    }

    /// The app is gone: stdin closed.
    public func shutdown() {
        if recording {
            backend.stop()
            recording = false
        }
    }

    private func start(_ message: ControlMessage) {
        let id = message.id ?? 0
        guard !recording else {
            emit(.control(.error(id: id, code: "busy", message: "a recording is running")))
            return
        }
        guard let wire = message.source, let source = CaptureSource(wire: wire) else {
            emit(.control(.error(id: id, code: "bad_source", message: "unknown source \(message.source ?? "nil")")))
            return
        }
        watcherLock.lock()
        watchers = [.call: SilenceWatcher(windowSeconds: windowSeconds), .microphone: SilenceWatcher(windowSeconds: windowSeconds)]
        watcherLock.unlock()
        do {
            try backend.start(source: source, microphone: message.microphone ?? "default") { [weak self] frame in
                self?.deliver(frame)
            }
        } catch {
            emit(.control(.error(id: id, code: "capture_failed", message: "\(error)")))
            return
        }
        recording = true
        emit(.control(.started(id: id)))
    }

    private func deliver(_ frame: AudioFrame) {
        emit(.audio(frame))
        let peak = frame.samples.reduce(Float(0)) { max($0, abs($1)) }
        watcherLock.lock()
        let event = watchers[frame.channel]?.update(peak: peak, hostNanos: frame.hostTimeNanos)
        watcherLock.unlock()
        let channel = frame.channel == .call ? "call" : "microphone"
        switch event {
        case .silent(let since): emit(.control(.silent(channel: channel, flatSinceNanos: since)))
        case .sound: emit(.control(.sound(channel: channel)))
        case nil: break
        }
    }
}
