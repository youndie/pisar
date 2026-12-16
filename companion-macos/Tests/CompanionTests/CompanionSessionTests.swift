import Foundation
import Testing
@testable import Companion

/// A capture that delivers what the test gives it, on the test's thread.
private final class FakeCapture: CaptureBackend {
    var deliver: ((AudioFrame) -> Void)?
    var failWith: Error?
    var started: [(CaptureSource, String)] = []
    var monitored: [String] = []
    var stops = 0

    func start(source: CaptureSource, microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws {
        if let failWith { throw failWith }
        started.append((source, microphone))
        deliver = onAudio
    }

    func monitor(microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws {
        if let failWith { throw failWith }
        monitored.append(microphone)
        deliver = onAudio
    }

    func stop() {
        stops += 1
        deliver = nil
    }
}

private struct Boom: Error {}

private final class Recorder {
    var frames: [WireFrame] = []
    var controls: [ControlMessage] { frames.compactMap { if case .control(let m) = $0 { return m } else { return nil } } }
}

private func session(_ capture: FakeCapture, _ out: Recorder, window: Double = 10, holders: @escaping () -> Set<Int32> = { [] }) -> CompanionSession {
    CompanionSession(sources: { [.init(id: "system", name: "All system sound")] }, inputs: { inputs }, backend: capture,
                     silenceWindowSeconds: window, micHolders: holders) {
        out.frames.append($0)
    }
}

private let inputs: [ControlMessage.Input] = [
    .init(id: "BuiltInMicrophoneDevice", name: "MacBook Pro Microphone", isDefault: true),
    .init(id: "AppleUSBAudioEngine:Jabra", name: "Jabra Evolve2"),
]

private func audio(_ channel: AudioFrame.Channel, at seconds: Double, level: Float) -> AudioFrame {
    AudioFrame(channel: channel, sampleRate: 48_000, channels: 1, firstSample: UInt64(seconds * 48_000), hostTimeNanos: UInt64(seconds * 1e9),
               samples: [level, -level])
}

/// A system whose answers the test sets; a request is answered when the test says the person did.
private final class FakePermissions: Permissions {
    var grants = ControlMessage.Grants(microphone: "undetermined", systemAudio: "undetermined")
    var asked: [String] = []
    var pending: [(ControlMessage.Grants) -> Void] = []
    func status() -> ControlMessage.Grants { grants }
    func request(_ permission: String, answer: @escaping (ControlMessage.Grants) -> Void) {
        asked.append(permission)
        pending.append(answer)
    }
}

@Test func checkPermissionsAnswersWithTheSystemsStatus() {
    let out = Recorder()
    let system = FakePermissions()
    system.grants = .init(microphone: "granted", systemAudio: "denied")
    let s = CompanionSession(sources: { [] }, backend: FakeCapture(), permissions: system) { out.frames.append($0) }
    s.handle(.control(.checkPermissions(id: 3)))
    #expect(out.controls == [.permissions(id: 3, .init(microphone: "granted", systemAudio: "denied"))])
}

@Test func aRequestIsAnsweredOnlyOnceTheSystemHasWithTheStatusThen() {
    let out = Recorder()
    let system = FakePermissions()
    let s = CompanionSession(sources: { [] }, backend: FakeCapture(), permissions: system) { out.frames.append($0) }
    s.handle(.control(.requestPermission(id: 4, "systemAudio")))
    #expect(system.asked == ["systemAudio"])
    #expect(out.controls.isEmpty)
    system.grants = .init(microphone: "undetermined", systemAudio: "granted")
    system.pending.removeFirst()(system.grants)
    #expect(out.controls == [.permissions(id: 4, .init(microphone: "undetermined", systemAudio: "granted"))])
}

@Test func anUnknownPermissionIsRefusedWithoutAsking() {
    let out = Recorder()
    let system = FakePermissions()
    let s = CompanionSession(sources: { [] }, backend: FakeCapture(), permissions: system) { out.frames.append($0) }
    s.handle(.control(.requestPermission(id: 5, "camera")))
    s.handle(.control(ControlMessage(type: "requestPermission", id: 6)))
    #expect(system.asked.isEmpty)
    #expect(out.controls.map(\.code) == ["bad_permission", "bad_permission"])
    #expect(out.controls.map(\.id) == [5, 6])
}

@Test func helloIsAnsweredWithTheCompanionsVersion() {
    let out = Recorder()
    session(FakeCapture(), out).handle(.control(.appHello()))
    #expect(out.controls == [.hello()])
}

@Test func listSourcesAnswersWithTheRequestsId() {
    let out = Recorder()
    session(FakeCapture(), out).handle(.control(.listSources(id: 4)))
    #expect(out.controls == [.sources(id: 4, [.init(id: "system", name: "All system sound")])])
}

@Test func startCapturesStreamsAndStopEndsTheStream() {
    let capture = FakeCapture()
    let out = Recorder()
    let s = session(capture, out)
    s.handle(.control(.start(id: 2, source: "app:us.zoom.xos")))
    #expect(capture.started.first?.0 == .app("us.zoom.xos"))
    capture.deliver?(audio(.call, at: 0, level: 0.5))
    s.handle(.control(.stop(id: 3)))
    #expect(capture.stops == 1)
    #expect(out.frames == [.control(.started(id: 2)), .audio(audio(.call, at: 0, level: 0.5)), .control(.stopped(id: 3))])
}

@Test func aFailedStartIsAnErrorWithTheRequestsId() {
    let capture = FakeCapture()
    capture.failWith = Boom()
    let out = Recorder()
    session(capture, out).handle(.control(.start(id: 2, source: "system")))
    #expect(out.controls.map(\.type) == ["error"])
    #expect(out.controls.first?.id == 2)
    #expect(out.controls.first?.code == "capture_failed")
}

@Test func aSecondStartIsRefusedWhileRecording() {
    let capture = FakeCapture()
    let out = Recorder()
    let s = session(capture, out)
    s.handle(.control(.start(id: 2, source: "system")))
    s.handle(.control(.start(id: 5, source: "system")))
    #expect(out.controls.last?.code == "busy")
    #expect(capture.started.count == 1)
}

@Test func anUnknownSourceIsRefused() {
    let out = Recorder()
    session(FakeCapture(), out).handle(.control(.start(id: 2, source: "zoom")))
    #expect(out.controls.first?.code == "bad_source")
}

@Test func aCallThatStaysFlatIsReportedSilentThenSound() {
    let capture = FakeCapture()
    let out = Recorder()
    let s = session(capture, out, window: 10)
    s.handle(.control(.start(id: 2, source: "system")))
    for tenth in 0...105 { capture.deliver?(audio(.call, at: Double(tenth) / 10, level: 0)) }
    capture.deliver?(audio(.call, at: 11, level: 0.4))
    let events = out.controls.filter { $0.type == "silent" || $0.type == "sound" }
    #expect(events == [.silent(channel: "call", flatSinceNanos: 0), .sound(channel: "call")])
}

@Test func stdinClosingStopsTheCapture() {
    let capture = FakeCapture()
    let s = session(capture, Recorder())
    s.handle(.control(.start(id: 2, source: "system")))
    s.shutdown()
    #expect(capture.stops == 1)
}

@Test func listInputsAnswersWithTheRequestsIdAndTheDefaultMarked() {
    let out = Recorder()
    session(FakeCapture(), out).handle(.control(.listInputs(id: 6)))
    #expect(out.controls == [.inputs(id: 6, inputs)])
}

@Test func aMonitorSendsTheMicrophonesLevelAFewTimesASecondAndNoAudio() {
    let capture = FakeCapture()
    let out = Recorder()
    let s = session(capture, out)
    s.handle(.control(.monitor(id: 7, microphone: "AppleUSBAudioEngine:Jabra")))
    #expect(capture.monitored == ["AppleUSBAudioEngine:Jabra"])
    // A buffer every 20 ms for 0.5 s, loud only at 0.26 s: the level of the interval it falls in is its peak.
    for step in 0..<25 {
        let at = Double(step) * 0.02
        capture.deliver?(audio(.microphone, at: at, level: step == 13 ? 0.75 : 0.125))
    }
    s.handle(.control(.stop(id: 8)))
    #expect(capture.stops == 1)
    #expect(!out.frames.contains { if case .audio = $0 { return true } else { return false } })
    let levels = out.controls.filter { $0.type == "level" }
    #expect(levels.count == 4)
    #expect(levels.allSatisfy { $0.channel == "microphone" })
    #expect(levels.map { $0.peak } == [0.125, 0.125, 0.75, 0.125])
    #expect(out.controls.first == .monitoring(id: 7))
    #expect(out.controls.last == .stopped(id: 8))
}

@Test func aMonitorAndARecordingDoNotRunTogether() {
    let capture = FakeCapture()
    let out = Recorder()
    let s = session(capture, out)
    s.handle(.control(.monitor(id: 2)))
    s.handle(.control(.start(id: 3, source: "system")))
    #expect(out.controls.last?.code == "busy")
    #expect(capture.started.isEmpty)
    s.handle(.control(.stop(id: 4)))
    s.handle(.control(.start(id: 5, source: "system")))
    s.handle(.control(.monitor(id: 6)))
    #expect(out.controls.last?.code == "busy")
    #expect(capture.monitored == ["default"])
}

@Test func aMonitorThatCannotOpenTheMicrophoneIsAnError() {
    let capture = FakeCapture()
    capture.failWith = Boom()
    let out = Recorder()
    session(capture, out).handle(.control(.monitor(id: 2)))
    #expect(out.controls.map(\.type) == ["error"])
    #expect(out.controls.first?.code == "capture_failed")
}

@Test func stdinClosingStopsTheMonitor() {
    let capture = FakeCapture()
    let s = session(capture, Recorder())
    s.handle(.control(.monitor(id: 2)))
    s.shutdown()
    #expect(capture.stops == 1)
}

@Test func aCallApplicationLettingGoOfTheMicrophoneIsReportedWhileRecording() {
    let capture = FakeCapture()
    let out = Recorder()
    var holders: Set<Int32> = [501]
    let s = session(capture, out, holders: { holders })
    s.handle(.control(.start(id: 2, source: "system")))
    for second in 0...12 { s.watchMicrophones(nowNanos: UInt64(second) * 1_000_000_000) }
    holders = []
    for second in 13...20 { s.watchMicrophones(nowNanos: UInt64(second) * 1_000_000_000) }
    holders = [501]
    s.watchMicrophones(nowNanos: 21_000_000_000)
    let events = out.controls.filter { $0.type.hasPrefix("mic") }
    #expect(events == [.micReleased(), .micTaken()])
}

@Test func theMicrophoneIsNotWatchedOutsideARecording() {
    let capture = FakeCapture()
    let out = Recorder()
    var asked = 0
    let s = session(capture, out, holders: { asked += 1; return [] })
    s.watchMicrophones(nowNanos: 0)
    s.handle(.control(.start(id: 2, source: "system")))
    s.watchMicrophones(nowNanos: 1_000_000_000)
    s.handle(.control(.stop(id: 3)))
    s.watchMicrophones(nowNanos: 2_000_000_000)
    #expect(asked == 1)
}
