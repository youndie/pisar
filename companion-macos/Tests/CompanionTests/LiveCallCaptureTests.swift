import Foundation
import Testing
@testable import Companion

/// The call channel against the real system, run by hand: `PISAR_LIVE_CAPTURE=1 swift test --filter
/// LiveCallCapture`. Needs the screen-recording grant for whatever runs the test and plays a system sound
/// itself, so it is skipped everywhere else.
@Test(.enabled(if: ProcessInfo.processInfo.environment["PISAR_LIVE_CAPTURE"] != nil))
func liveCallCaptureHearsASoundThisMacPlays() throws {
    let lock = NSLock()
    var frames: [AudioFrame] = []
    let capture = CoreAudioCapture()
    try capture.startCall(source: .system) { frame in lock.withLock { frames.append(frame) } }
    let player = Process()
    player.executableURL = URL(fileURLWithPath: "/usr/bin/afplay")
    player.arguments = ["-v", "0.15", "/System/Library/Sounds/Submarine.aiff"]
    try player.run()
    Thread.sleep(forTimeInterval: 3)
    capture.stop()
    let heard = lock.withLock { frames }
    let peak = heard.flatMap(\.samples).map(abs).max() ?? 0
    print("live call capture: \(heard.count) frames, \(heard.first.map { "\($0.sampleRate) Hz, \($0.channels) ch" } ?? "-"), peak \(peak), last first-sample \(heard.last?.firstSample ?? 0)")
    #expect(heard.count > 10)
    #expect(peak > 0.001)
    #expect(heard.allSatisfy { $0.channel == .call && $0.channels == 2 })
}

@Test
func aHelperSourceBelongsToItsApplicationAndBack() {
    #expect(CoreAudioCapture.belongs("com.google.Chrome.helper", to: "com.google.Chrome"))
    #expect(CoreAudioCapture.belongs("com.google.Chrome", to: "com.google.Chrome.helper"))
    #expect(CoreAudioCapture.belongs("us.zoom.xos", to: "us.zoom.xos"))
    #expect(!CoreAudioCapture.belongs("com.google.ChromeX", to: "com.google.Chrome"))
}
