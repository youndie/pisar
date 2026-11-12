import Foundation

/// PCM for one channel, with the place of its first sample on that channel's counter and in host
/// time, so the app sees a gap as a gap and lines the two channels up (research risk 5).
public struct AudioFrame: Equatable, Sendable {
    public enum Channel: UInt8, Sendable {
        case call = 0
        case microphone = 1
    }

    public var channel: Channel
    public var sampleRate: UInt32
    public var channels: UInt16
    public var firstSample: UInt64
    public var hostTimeNanos: UInt64
    /// Interleaved, `channels` per frame.
    public var samples: [Float]

    public init(channel: Channel, sampleRate: UInt32, channels: UInt16, firstSample: UInt64, hostTimeNanos: UInt64, samples: [Float]) {
        self.channel = channel
        self.sampleRate = sampleRate
        self.channels = channels
        self.firstSample = firstSample
        self.hostTimeNanos = hostTimeNanos
        self.samples = samples
    }

    /// Frames of audio in this buffer, one sample per channel each.
    public var frameCount: Int { channels == 0 ? 0 : samples.count / Int(channels) }

    static let headerSize = 1 + 4 + 2 + 8 + 8

    func payload() -> Data {
        var out = Data(capacity: Self.headerSize + samples.count * 4)
        out.append(channel.rawValue)
        out.appendLE(sampleRate)
        out.appendLE(channels)
        out.appendLE(firstSample)
        out.appendLE(hostTimeNanos)
        for sample in samples { out.appendLE(sample.bitPattern) }
        return out
    }

    static func decode(_ bytes: [UInt8], from start: Int, count: Int) throws -> AudioFrame {
        guard count >= headerSize else { throw WireError.badAudio("an audio payload of \(count) bytes is shorter than its header") }
        var cursor = ByteCursor(bytes, at: start)
        guard let channel = Channel(rawValue: cursor.read(UInt8.self)) else {
            throw WireError.badAudio("unknown channel \(bytes[start])")
        }
        let rate = cursor.read(UInt32.self)
        let channels = cursor.read(UInt16.self)
        let first = cursor.read(UInt64.self)
        let host = cursor.read(UInt64.self)
        let sampleBytes = count - headerSize
        guard sampleBytes % 4 == 0, channels > 0, (sampleBytes / 4) % Int(channels) == 0 else {
            throw WireError.badAudio("\(sampleBytes) bytes of samples do not make whole frames of \(channels) channels")
        }
        var samples = [Float](repeating: 0, count: sampleBytes / 4)
        for index in samples.indices { samples[index] = Float(bitPattern: cursor.read(UInt32.self)) }
        return AudioFrame(channel: channel, sampleRate: rate, channels: channels, firstSample: first, hostTimeNanos: host, samples: samples)
    }
}
