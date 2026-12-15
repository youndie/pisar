/// The end of a call as the system shows it (B-76): a call application holds the microphone for the
/// whole call, muted or not, and lets go of it when the call ends. Every process that holds a microphone
/// for `hold` during a recording is watched; once none of them has held it for `release`, `released` is
/// reported once, and `taken` when one takes it again. Silence would not do: a pause in a conversation
/// is longer than `silent`'s window.
public struct MicWatcher {
    public enum Event: Equatable {
        case released
        case taken
    }

    public let holdNanos: UInt64
    public let releaseNanos: UInt64
    private var heldSince: [Int32: UInt64] = [:]
    private var watched: Set<Int32> = []
    private var freeSince: UInt64?
    private var reported = false

    public init(holdSeconds: Double = 10, releaseSeconds: Double = 5) {
        holdNanos = UInt64(holdSeconds * 1e9)
        releaseNanos = UInt64(releaseSeconds * 1e9)
    }

    /// The processes, pisar's own left out, that hold a microphone at `nowNanos`; an event when the
    /// state changes.
    public mutating func update(holders: Set<Int32>, nowNanos: UInt64) -> Event? {
        heldSince = heldSince.filter { holders.contains($0.key) }
        for pid in holders {
            let since = heldSince[pid] ?? nowNanos
            heldSince[pid] = since
            if nowNanos >= since, nowNanos - since >= holdNanos { watched.insert(pid) }
        }
        if !holders.isEmpty {
            freeSince = nil
            if reported {
                reported = false
                return .taken
            }
            return nil
        }
        guard !watched.isEmpty else { return nil }
        let since = freeSince ?? nowNanos
        freeSince = since
        if !reported, nowNanos >= since, nowNanos - since >= releaseNanos {
            reported = true
            return .released
        }
        return nil
    }
}
