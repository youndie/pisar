import Testing
@testable import Companion

private func process(_ pid: Int32, _ bundle: String, playing: Bool = true) -> AudioProcessInfo {
    AudioProcessInfo(object: UInt32(pid), pid: pid, bundleID: bundle, runningOutput: playing)
}

@Test func systemComesFirstAndHelpersFoldIntoTheirApplication() {
    let sources = groupSources([
        process(10, "com.google.Chrome.helper"),
        process(11, "com.google.Chrome"),
        process(12, "us.zoom.xos"),
        process(13, "com.apple.Music", playing: false),
    ], excluding: []) { $0 == "us.zoom.xos" ? "zoom.us" : nil }
    #expect(sources.map(\.id) == ["system", "app:com.google.Chrome", "app:us.zoom.xos"])
    #expect(sources.last?.name == "zoom.us")
}

@Test func aHelperAloneStandsForItself() {
    let sources = groupSources([process(10, "com.apple.WebKit.GPU")], excluding: []) { _ in nil }
    #expect(sources.map(\.id) == ["system", "app:com.apple.WebKit.GPU"])
}

@Test func theCompanionAndTheAppAreNeverOffered() {
    let sources = groupSources([process(1, "io.github.youndie.pisar"), process(2, "us.zoom.xos")], excluding: [1]) { _ in nil }
    #expect(sources.map(\.id) == ["system", "app:us.zoom.xos"])
}

@Test func aProcessWithoutABundleIdIsOnlyInSystem() {
    // `afplay` plays with no bundle id (research §1.1): a tap by bundle id cannot name it.
    #expect(groupSources([process(5, "")], excluding: []) { _ in nil }.map(\.id) == ["system"])
}

@Test func sourcesRoundTripTheirWireForm() {
    #expect(CaptureSource(wire: "system") == .system)
    #expect(CaptureSource(wire: "app:us.zoom.xos") == .app("us.zoom.xos"))
    #expect(CaptureSource(wire: "app:") == nil)
    #expect(CaptureSource(wire: "zoom") == nil)
    #expect(CaptureSource.app("us.zoom.xos").wire == "app:us.zoom.xos")
}

@Test func pisarsOwnProcessesNeverHoldTheMicrophoneForTheWatch() {
    let processes = [
        AudioProcessInfo(object: 1, pid: 100, bundleID: "", runningOutput: false, runningInput: true),           // this companion
        AudioProcessInfo(object: 2, pid: 90, bundleID: "io.github.youndie.pisar", runningOutput: false, runningInput: true), // the app
        AudioProcessInfo(object: 3, pid: 101, bundleID: "", runningOutput: false, runningInput: true),           // the sheet's monitor
        AudioProcessInfo(object: 4, pid: 501, bundleID: "us.zoom.xos", runningOutput: true, runningInput: true),
        AudioProcessInfo(object: 5, pid: 502, bundleID: "com.apple.Music", runningOutput: true, runningInput: false),
    ]
    let parents: [Int32: Int32] = [100: 90, 101: 90, 501: 1, 502: 1]
    #expect(micHolders(processes, excluding: [100, 90], parent: { parents[$0] }, ourParent: 90) == [501])
}

@Test func screenCapturesDaemonDoesNotHoldTheMicrophoneForTheWatch() {
    // Read on this Mac on 2026-12-16 while pisar recorded: replayd (parent launchd) captured input for the
    // whole recording, beside the companion.
    let processes = [
        AudioProcessInfo(object: 1, pid: 100, bundleID: "io.github.youndie.pisar.companion", runningOutput: false, runningInput: true),
        AudioProcessInfo(object: 2, pid: 62264, bundleID: "com.apple.replayd", runningOutput: false, runningInput: true),
        AudioProcessInfo(object: 3, pid: 58932, bundleID: "com.google.Chrome.helper", runningOutput: true, runningInput: true),
    ]
    let parents: [Int32: Int32] = [100: 90, 62264: 1, 58932: 600]
    #expect(micHolders(processes, excluding: [100, 90], parent: { parents[$0] }, ourParent: 90) == [58932])
    #expect(micHolders(Array(processes.prefix(2)), excluding: [100, 90], parent: { parents[$0] }, ourParent: 90).isEmpty)
}
