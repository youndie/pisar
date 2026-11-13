/// The `level` event of the protocol (B-35): a channel's peak, sent at most once per `intervalNanos`
/// of host time, as the highest peak since the last one. A level meter needs a few readings a second,
/// not one per buffer; the highest of the interval keeps a short sound from falling between two.
public struct LevelMeter {
    public static let defaultIntervalNanos: UInt64 = 100_000_000

    public let intervalNanos: UInt64
    private var since: UInt64?
    private var highest: Float = 0

    public init(intervalNanos: UInt64 = LevelMeter.defaultIntervalNanos) {
        self.intervalNanos = intervalNanos
    }

    /// One buffer's peak and its host time; the interval's peak when one is due.
    public mutating func update(peak: Float, hostNanos: UInt64) -> Float? {
        highest = max(highest, peak)
        let start = since ?? hostNanos
        since = start
        guard hostNanos >= start, hostNanos - start >= intervalNanos else { return nil }
        let level = highest
        highest = 0
        since = hostNanos
        return level
    }
}
