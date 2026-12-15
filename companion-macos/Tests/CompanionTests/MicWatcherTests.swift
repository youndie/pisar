import Testing
@testable import Companion

private let second: UInt64 = 1_000_000_000

/// Seconds `from...to` with the same holders, the events in order.
private func run(_ watcher: inout MicWatcher, _ holders: Set<Int32>, _ from: UInt64, _ to: UInt64) -> [MicWatcher.Event] {
    (from...to).compactMap { watcher.update(holders: holders, nowNanos: $0 * second) }
}

@Test func aCallApplicationLettingGoIsReportedOnceAfterFiveSeconds() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    #expect(run(&watcher, [501], 0, 60) == [])
    #expect(run(&watcher, [], 61, 65) == [])
    #expect(watcher.update(holders: [], nowNanos: 66 * second) == .released)
    #expect(run(&watcher, [], 67, 120) == [])
}

@Test func takingTheMicrophoneAgainIsReportedAndRearms() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    _ = run(&watcher, [501], 0, 20)
    #expect(run(&watcher, [], 21, 30) == [.released])
    #expect(watcher.update(holders: [501], nowNanos: 31 * second) == .taken)
    #expect(run(&watcher, [], 32, 40) == [.released])
}

@Test func aShortDropOutIsNotTheEnd() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    _ = run(&watcher, [501], 0, 20)
    #expect(run(&watcher, [], 21, 24) == [])
    #expect(run(&watcher, [501], 25, 40) == [])
}

@Test func nobodyHoldingTheMicrophoneAsksNothing() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    #expect(run(&watcher, [], 0, 120) == [])
}

@Test func aProcessThatHeldItBrieflyDoesNotCount() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    #expect(run(&watcher, [777], 0, 8) == [])
    #expect(run(&watcher, [], 9, 60) == [])
}

@Test func aCallJoinedAfterTheRecordingStartedCounts() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    #expect(run(&watcher, [], 0, 30) == [])
    #expect(run(&watcher, [501], 31, 90) == [])
    #expect(run(&watcher, [], 91, 96) == [.released])
}

@Test func theEndWaitsForEveryHolder() {
    var watcher = MicWatcher(holdSeconds: 10, releaseSeconds: 5)
    _ = run(&watcher, [501, 502], 0, 20)
    #expect(run(&watcher, [502], 21, 40) == [])
    #expect(run(&watcher, [], 41, 46) == [.released])
}
