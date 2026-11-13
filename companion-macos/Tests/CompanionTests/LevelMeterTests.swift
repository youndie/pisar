import Testing
@testable import Companion

@Test func aLevelIsTheHighestPeakOfItsIntervalAndComesOncePerInterval() {
    var meter = LevelMeter(intervalNanos: 100)
    #expect(meter.update(peak: 0.25, hostNanos: 0) == nil)
    #expect(meter.update(peak: 0.5, hostNanos: 50) == nil)
    #expect(meter.update(peak: 0.125, hostNanos: 100) == 0.5)
    #expect(meter.update(peak: 0.25, hostNanos: 150) == nil)
    #expect(meter.update(peak: 0, hostNanos: 200) == 0.25)
}

@Test func aQuietIntervalAfterALoudOneReadsQuiet() {
    var meter = LevelMeter(intervalNanos: 100)
    _ = meter.update(peak: 1, hostNanos: 0)
    #expect(meter.update(peak: 1, hostNanos: 100) == 1)
    #expect(meter.update(peak: 0, hostNanos: 150) == nil)
    #expect(meter.update(peak: 0, hostNanos: 200) == 0)
}
