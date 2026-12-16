import Foundation

/// The companion's side of the conversation (endpoint-companion-protocol): answers the app's control
/// messages, forwards audio, and turns flat levels into `silent` and `sound`; for the setup sheet it
/// lists the inputs and monitors one microphone as `level` events alone (protocol 0.2). While it records,
/// `watchMicrophones` — called about once a second by the executable — turns the other processes'
/// hold on a microphone into `micReleased` and `micTaken` (protocol 0.3, B-76). It writes
/// nothing itself: every frame goes to `emit`, which the executable serialises onto stdout. One
/// capture at a time, a recording or a monitor: `stop` ends whichever runs.
public final class CompanionSession {
    private let sources: () -> [ControlMessage.Source]
    private let inputs: () -> [ControlMessage.Input]
    private let backend: CaptureBackend
    private let permissions: Permissions
    private let emit: (WireFrame) -> Void
    private let windowSeconds: Double
    private var recording = false
    private var monitoring = false
    private var meter = LevelMeter()
    private let meterLock = NSLock()
    private var watchers: [AudioFrame.Channel: SilenceWatcher] = [:]
    private let watcherLock = NSLock()
    private let micHolders: () -> Set<Int32>
    private var micWatcher: MicWatcher?
    private let micLock = NSLock()

    public init(
        sources: @escaping () -> [ControlMessage.Source],
        inputs: @escaping () -> [ControlMessage.Input] = { [] },
        backend: CaptureBackend,
        silenceWindowSeconds: Double = 10,
        micHolders: @escaping () -> Set<Int32> = { [] },
        permissions: Permissions = NoPermissions(),
        emit: @escaping (WireFrame) -> Void
    ) {
        self.permissions = permissions
        self.micHolders = micHolders
        self.sources = sources
        self.inputs = inputs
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
        case "listInputs":
            emit(.control(.inputs(id: message.id ?? 0, inputs())))
        case "start":
            start(message)
        case "monitor":
            monitor(message)
        case "checkPermissions":
            emit(.control(.permissions(id: message.id ?? 0, permissions.status())))
        case "requestPermission":
            requestPermission(message)
        case "stop":
            if recording || monitoring {
                backend.stop()
                recording = false
                monitoring = false
            }
            setMicWatcher(nil)
            emit(.control(.stopped(id: message.id ?? 0)))
        default:
            emit(.control(.error(id: message.id, code: "unknown_type", message: "unknown message type \(message.type)")))
        }
    }

    /// The app is gone: stdin closed.
    public func shutdown() {
        if recording || monitoring {
            backend.stop()
            recording = false
            monitoring = false
        }
        setMicWatcher(nil)
    }

    /// One look at who holds a microphone, at `nowNanos` on a monotonic clock; only while recording.
    public func watchMicrophones(nowNanos: UInt64) {
        micLock.lock()
        guard micWatcher != nil else {
            micLock.unlock()
            return
        }
        micLock.unlock()
        let holders = micHolders()
        micLock.lock()
        let event = micWatcher?.update(holders: holders, nowNanos: nowNanos)
        micLock.unlock()
        switch event {
        case .released: emit(.control(.micReleased()))
        case .taken: emit(.control(.micTaken()))
        case nil: break
        }
    }

    private func setMicWatcher(_ watcher: MicWatcher?) {
        micLock.lock()
        micWatcher = watcher
        micLock.unlock()
    }

    private func start(_ message: ControlMessage) {
        let id = message.id ?? 0
        guard !recording, !monitoring else {
            emit(.control(.error(id: id, code: "busy", message: recording ? "a recording is running" : "a microphone is monitored")))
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
        setMicWatcher(MicWatcher())
        emit(.control(.started(id: id)))
    }

    /// Asks the system for one permission: its prompt when it has not been decided. The answer is the
    /// status of both once the person has answered, so it may come minutes later, on another thread.
    private func requestPermission(_ message: ControlMessage) {
        let id = message.id ?? 0
        guard let permission = message.permission, Self.permissionNames.contains(permission) else {
            emit(.control(.error(id: id, code: "bad_permission", message: "unknown permission \(message.permission ?? "nil")")))
            return
        }
        permissions.request(permission) { [emit] grants in emit(.control(.permissions(id: id, grants))) }
    }

    static let permissionNames: Set<String> = ["microphone", "systemAudio"]

    /// The microphone alone: its level a few times a second, no audio and no silence watch.
    private func monitor(_ message: ControlMessage) {
        let id = message.id ?? 0
        guard !recording, !monitoring else {
            emit(.control(.error(id: id, code: "busy", message: recording ? "a recording is running" : "a microphone is monitored")))
            return
        }
        meterLock.lock()
        meter = LevelMeter()
        meterLock.unlock()
        do {
            try backend.monitor(microphone: message.microphone ?? "default") { [weak self] frame in
                self?.measure(frame)
            }
        } catch {
            emit(.control(.error(id: id, code: "capture_failed", message: "\(error)")))
            return
        }
        monitoring = true
        emit(.control(.monitoring(id: id)))
    }

    private func measure(_ frame: AudioFrame) {
        let peak = frame.samples.reduce(Float(0)) { max($0, abs($1)) }
        meterLock.lock()
        let level = meter.update(peak: peak, hostNanos: frame.hostTimeNanos)
        meterLock.unlock()
        if let level { emit(.control(.level(channel: "microphone", peak: level))) }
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
