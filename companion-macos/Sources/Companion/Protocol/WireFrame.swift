import Foundation

public enum WireError: Error, Equatable {
    case emptyFrame(offset: Int)
    case tooLarge(length: Int, offset: Int)
    case unknownKind(UInt8, offset: Int)
    case badControl(String)
    case badAudio(String)
}

/// One frame of the companion protocol: a little-endian length, a kind, a payload
/// (endpoint-companion-protocol, "Framing").
public enum WireFrame: Equatable, Sendable {
    case control(ControlMessage)
    case audio(AudioFrame)

    public static let maxLength = 16 << 20
    static let controlKind: UInt8 = 1
    static let audioKind: UInt8 = 2

    public func encoded() throws -> Data {
        let kind: UInt8
        let payload: Data
        switch self {
        case .control(let message):
            kind = Self.controlKind
            payload = try message.jsonData()
        case .audio(let frame):
            kind = Self.audioKind
            payload = frame.payload()
        }
        var out = Data(capacity: 5 + payload.count)
        out.appendLE(UInt32(payload.count + 1))
        out.append(kind)
        out.append(payload)
        return out
    }
}

/// Bytes in as they arrive from a pipe, whole frames out. A broken frame stops the reader: it never
/// skips ahead to guess where the next frame starts.
public struct WireReader {
    private var buffer: [UInt8] = []
    /// Bytes consumed before `buffer`, for the offset an error reports.
    private var consumed = 0

    public init() {}

    public mutating func feed(_ data: Data) throws -> [WireFrame] {
        buffer.append(contentsOf: data)
        var frames: [WireFrame] = []
        var start = 0
        while buffer.count - start >= 4 {
            var cursor = ByteCursor(buffer, at: start)
            let length = Int(cursor.read(UInt32.self))
            let offset = consumed + start
            if length == 0 { throw WireError.emptyFrame(offset: offset) }
            if length > WireFrame.maxLength { throw WireError.tooLarge(length: length, offset: offset) }
            guard buffer.count - start - 4 >= length else { break }
            let kind = buffer[start + 4]
            let payloadStart = start + 5
            let payloadCount = length - 1
            switch kind {
            case WireFrame.controlKind:
                do {
                    let message = try JSONDecoder().decode(ControlMessage.self, from: Data(buffer[payloadStart..<payloadStart + payloadCount]))
                    frames.append(.control(message))
                } catch {
                    throw WireError.badControl("control frame at \(offset): \(error)")
                }
            case WireFrame.audioKind:
                frames.append(.audio(try AudioFrame.decode(buffer, from: payloadStart, count: payloadCount)))
            default:
                throw WireError.unknownKind(kind, offset: offset)
            }
            start += 4 + length
        }
        buffer.removeFirst(start)
        consumed += start
        return frames
    }
}
