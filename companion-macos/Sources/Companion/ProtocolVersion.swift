/// The version the companion speaks in the handshake of the companion protocol: the first message
/// either side sends (endpoint-companion-protocol). A mismatch is refused with both versions named,
/// never answered with a hang. 0.2 added the inputs, the microphone's monitor and `level` (B-35);
/// 0.3 `micReleased` and `micTaken` (B-76).
public struct ProtocolVersion: Equatable, Sendable, CustomStringConvertible {
    public let major: Int
    public let minor: Int

    public static let current = ProtocolVersion(major: 0, minor: 3)

    public init(major: Int, minor: Int) {
        self.major = major
        self.minor = minor
    }

    /// Two ends can talk when their majors match.
    public func isCompatible(with other: ProtocolVersion) -> Bool { major == other.major }

    public var description: String { "\(major).\(minor)" }
}
