import Foundation

/// A control message of the companion protocol: one JSON object with a `type`. One flat struct with
/// optional fields rather than an enum, so that a field added in a minor version is ignored by an older
/// reader instead of failing it — the Kotlin side has the same shape.
public struct ControlMessage: Codable, Equatable, Sendable {
    public struct Source: Codable, Equatable, Sendable {
        public var id: String
        public var name: String
        public var bundleId: String?

        public init(id: String, name: String, bundleId: String? = nil) {
            self.id = id
            self.name = name
            self.bundleId = bundleId
        }
    }

    public var type: String
    public var id: Int?
    public var role: String?
    public var `protocol`: String?
    public var sources: [Source]?
    public var source: String?
    public var microphone: String?
    public var code: String?
    public var message: String?
    public var channel: String?
    public var flatSinceNanos: UInt64?
    public var which: String?
    public var permission: String?

    public init(
        type: String, id: Int? = nil, role: String? = nil, protocol: String? = nil, sources: [Source]? = nil,
        source: String? = nil, microphone: String? = nil, code: String? = nil, message: String? = nil,
        channel: String? = nil, flatSinceNanos: UInt64? = nil, which: String? = nil, permission: String? = nil
    ) {
        self.type = type
        self.id = id
        self.role = role
        self.protocol = `protocol`
        self.sources = sources
        self.source = source
        self.microphone = microphone
        self.code = code
        self.message = message
        self.channel = channel
        self.flatSinceNanos = flatSinceNanos
        self.which = which
        self.permission = permission
    }

    // What the companion sends.
    public static func hello(_ version: ProtocolVersion = .current) -> ControlMessage {
        ControlMessage(type: "hello", role: "companion", protocol: version.description)
    }
    public static func sources(id: Int, _ sources: [Source]) -> ControlMessage { ControlMessage(type: "sources", id: id, sources: sources) }
    public static func started(id: Int) -> ControlMessage { ControlMessage(type: "started", id: id) }
    public static func stopped(id: Int) -> ControlMessage { ControlMessage(type: "stopped", id: id) }
    public static func error(id: Int? = nil, code: String, message: String) -> ControlMessage {
        ControlMessage(type: "error", id: id, code: code, message: message)
    }
    public static func silent(channel: String, flatSinceNanos: UInt64) -> ControlMessage {
        ControlMessage(type: "silent", channel: channel, flatSinceNanos: flatSinceNanos)
    }
    public static func sound(channel: String) -> ControlMessage { ControlMessage(type: "sound", channel: channel) }
    public static func deviceChanged(which: String) -> ControlMessage { ControlMessage(type: "deviceChanged", which: which) }
    public static func permissionDenied(_ permission: String) -> ControlMessage { ControlMessage(type: "permissionDenied", permission: permission) }

    // What the app sends; here so the companion's tests can name what they expect to read.
    public static func appHello(_ version: ProtocolVersion = .current) -> ControlMessage {
        ControlMessage(type: "hello", role: "app", protocol: version.description)
    }
    public static func listSources(id: Int) -> ControlMessage { ControlMessage(type: "listSources", id: id) }
    public static func start(id: Int, source: String, microphone: String = "default") -> ControlMessage {
        ControlMessage(type: "start", id: id, source: source, microphone: microphone)
    }
    public static func stop(id: Int) -> ControlMessage { ControlMessage(type: "stop", id: id) }

    func jsonData() throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        return try encoder.encode(self)
    }
}
