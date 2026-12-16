import Foundation
import Testing
@testable import Companion

// The companion's half of the cross-check (endpoint-companion-protocol): it writes
// protocol/fixtures/companion-to-app.bin, which the app's tests read, and it reads
// app-to-companion.bin, which the app's encoder writes. PISAR_WRITE_FIXTURES=1 rewrites this side's
// file instead of comparing with it.

private let fixtures = URL(fileURLWithPath: #filePath)
    .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
    .appendingPathComponent("protocol/fixtures")

/// What the companion sends in the recorded stream. The app's tests expect exactly this.
let companionStream: [WireFrame] = [
    .control(.hello()),
    .control(.sources(id: 1, [
        .init(id: "system", name: "All system sound"),
        .init(id: "app:us.zoom.xos", name: "zoom.us", bundleId: "us.zoom.xos"),
    ])),
    .control(.started(id: 2)),
    .audio(AudioFrame(channel: .call, sampleRate: 48_000, channels: 2, firstSample: 0, hostTimeNanos: 1_000_000_000,
                      samples: [0, 0.25, -0.25, 0.5, -0.5, 1, -1, 0.125])),
    .audio(AudioFrame(channel: .microphone, sampleRate: 48_000, channels: 1, firstSample: 0, hostTimeNanos: 1_000_000_000,
                      samples: [0.1, 0.2, 0.3, 0.4])),
    .control(.silent(channel: "call", flatSinceNanos: 2_000_000_000)),
    .control(.error(code: "capture_failed", message: "the tap delivered nothing")),
    .control(.stopped(id: 3)),
    .control(.inputs(id: 4, [
        .init(id: "BuiltInMicrophoneDevice", name: "MacBook Pro Microphone", isDefault: true),
        .init(id: "AppleUSBAudioEngine:Jabra", name: "Jabra Evolve2"),
    ])),
    .control(.monitoring(id: 5)),
    .control(.level(channel: "microphone", peak: 0.5)),
    .control(.micReleased()),
    .control(.micTaken()),
    .control(.permissions(id: 6, .init(microphone: "granted", systemAudio: "undetermined"))),
]

/// What the app sends in its recorded stream.
let appStream: [WireFrame] = [
    .control(.appHello()),
    .control(.listSources(id: 1)),
    .control(.start(id: 2, source: "app:us.zoom.xos")),
    .control(.stop(id: 3)),
    .control(.listInputs(id: 4)),
    .control(.monitor(id: 5, microphone: "AppleUSBAudioEngine:Jabra")),
    .control(.checkPermissions(id: 6)),
    .control(.requestPermission(id: 7, "systemAudio")),
]

private func encode(_ frames: [WireFrame]) throws -> Data {
    try frames.reduce(into: Data()) { $0.append(try $1.encoded()) }
}

@Test func theCompanionWritesTheRecordedStream() throws {
    let bytes = try encode(companionStream)
    let file = fixtures.appendingPathComponent("companion-to-app.bin")
    if ProcessInfo.processInfo.environment["PISAR_WRITE_FIXTURES"] == "1" {
        try FileManager.default.createDirectory(at: fixtures, withIntermediateDirectories: true)
        try bytes.write(to: file)
    }
    #expect(try Data(contentsOf: file) == bytes)
}

@Test func theCompanionReadsWhatTheAppWrote() throws {
    var reader = WireReader()
    let frames = try reader.feed(try Data(contentsOf: fixtures.appendingPathComponent("app-to-companion.bin")))
    #expect(frames == appStream)
}

@Test func framesSplitAtEveryByteStillArriveWhole() throws {
    let bytes = try encode(companionStream)
    var reader = WireReader()
    var frames: [WireFrame] = []
    for byte in bytes { frames += try reader.feed(Data([byte])) }
    #expect(frames == companionStream)
}

@Test func aFrameOfLengthZeroStopsTheReader() {
    var reader = WireReader()
    #expect(throws: WireError.emptyFrame(offset: 0)) { _ = try reader.feed(Data([0, 0, 0, 0, 1])) }
}

@Test func aFrameAbove16MiBStopsTheReader() {
    var reader = WireReader()
    var bytes = Data()
    bytes.appendLE(UInt32(WireFrame.maxLength + 1))
    #expect(throws: WireError.tooLarge(length: WireFrame.maxLength + 1, offset: 0)) { _ = try reader.feed(bytes) }
}

@Test func anUnknownKindStopsTheReader() {
    var reader = WireReader()
    #expect(throws: WireError.unknownKind(9, offset: 0)) { _ = try reader.feed(Data([2, 0, 0, 0, 9, 0])) }
}

@Test func samplesThatDoNotMakeWholeFramesAreRefused() throws {
    var payload = AudioFrame(channel: .call, sampleRate: 48_000, channels: 2, firstSample: 0, hostTimeNanos: 0, samples: [0, 0, 0]).payload()
    var bytes = Data()
    bytes.appendLE(UInt32(payload.count + 1))
    bytes.append(2)
    bytes.append(payload)
    var reader = WireReader()
    #expect(throws: WireError.self) { _ = try reader.feed(bytes) }
    payload.removeAll()
}
