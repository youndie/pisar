/// The version the companion speaks in the handshake of the companion protocol: the first message
/// either side sends (endpoint-companion-protocol, a draft until B-12). A mismatch is refused with
/// both versions named, never answered with a hang.
public struct ProtocolVersion: Equatable, Sendable, CustomStringConvertible {
    public let major: Int
    public let minor: Int

    public static let current = ProtocolVersion(major: 0, minor: 1)

    public init(major: Int, minor: Int) {
        self.major = major
        self.minor = minor
    }

    /// Two ends can talk when their majors match.
    public func isCompatible(with other: ProtocolVersion) -> Bool { major == other.major }

    public var description: String { "\(major).\(minor)" }
}
