/// The `silent` event of the protocol: a channel whose peak stays under the floor for `window`
/// nanoseconds is reported once, and `sound` when it comes back. A denied capture delivers exact
/// zeros with no error (research §1.6, consequence 3); this is how the companion says so.
public struct SilenceWatcher {
    public enum Event: Equatable {
        case silent(flatSinceNanos: UInt64)
        case sound
    }

    /// Exact zeros are what a denied tap delivers; the floor sits far above them and far below speech.
    public static let floor: Float = 1e-5

    public let windowNanos: UInt64
    private var flatSince: UInt64?
    private var reported = false

    public init(windowSeconds: Double = 10) {
        windowNanos = UInt64(windowSeconds * 1e9)
    }

    /// One buffer's peak and its host time; an event when the state changes.
    public mutating func update(peak: Float, hostNanos: UInt64) -> Event? {
        if peak < Self.floor {
            let since = flatSince ?? hostNanos
            flatSince = since
            if !reported, hostNanos >= since, hostNanos - since >= windowNanos {
                reported = true
                return .silent(flatSinceNanos: since)
            }
            return nil
        }
        flatSince = nil
        if reported {
            reported = false
            return .sound
        }
        return nil
    }
}
