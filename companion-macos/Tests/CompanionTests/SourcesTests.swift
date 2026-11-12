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
