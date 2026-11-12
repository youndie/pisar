import Testing
@testable import Companion

private let second: UInt64 = 1_000_000_000

@Test func tenSecondsOfZerosAreReportedOnceAtTenSeconds() {
    var watcher = SilenceWatcher(windowSeconds: 10)
    var events: [SilenceWatcher.Event] = []
    for tick in 0...120 {   // 12 s of 100 ms buffers
        if let event = watcher.update(peak: 0, hostNanos: 5 * second + UInt64(tick) * second / 10) { events.append(event) }
    }
    #expect(events == [.silent(flatSinceNanos: 5 * second)])
}

@Test func nineSecondsOfZerosAreNotSilence() {
    var watcher = SilenceWatcher(windowSeconds: 10)
    for tick in 0...90 { #expect(watcher.update(peak: 0, hostNanos: UInt64(tick) * second / 10) == nil) }
}

@Test func soundAfterSilenceIsReportedAndRearms() {
    var watcher = SilenceWatcher(windowSeconds: 10)
    _ = watcher.update(peak: 0, hostNanos: 0)
    #expect(watcher.update(peak: 0, hostNanos: 10 * second) == .silent(flatSinceNanos: 0))
    #expect(watcher.update(peak: 0.3, hostNanos: 11 * second) == .sound)
    #expect(watcher.update(peak: 0, hostNanos: 12 * second) == nil)
    #expect(watcher.update(peak: 0, hostNanos: 22 * second) == .silent(flatSinceNanos: 12 * second))
}

@Test func speechInterruptsTheCountdown() {
    var watcher = SilenceWatcher(windowSeconds: 10)
    _ = watcher.update(peak: 0, hostNanos: 0)
    _ = watcher.update(peak: 0.2, hostNanos: 6 * second)
    #expect(watcher.update(peak: 0, hostNanos: 12 * second) == nil)
    #expect(watcher.update(peak: 0, hostNanos: 21 * second) == nil)
}

@Test func aQuietRoomIsNotSilenceButZerosAre() {
    var watcher = SilenceWatcher(windowSeconds: 1)
    _ = watcher.update(peak: 0.0004, hostNanos: 0)    // −68 dBFS of room noise
    #expect(watcher.update(peak: 0.0004, hostNanos: 2 * second) == nil)
}
