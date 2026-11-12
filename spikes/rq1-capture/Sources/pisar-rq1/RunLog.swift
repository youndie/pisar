import Foundation

/// Everything a run leaves behind, in one directory:
///
/// - `meta.json`    the command, the OS, the devices, every tap's format and buffer layout
/// - `events.jsonl` one JSON object per line: start, stop, silent, sound, errors
/// - `timing.csv`   one row per buffer per IO cycle: the raw material of the gap and drift figures
/// - `<stream>.f32` raw float32 samples, interleaved — the recording itself; never committed
///
/// Written from the IO queue and the main thread alike, so every write goes through one lock.
final class RunLog {
    let directory: URL
    private let lock = NSLock()
    private let events: FileHandle
    private let timing: FileHandle
    private var audio: [String: FileHandle] = [:]
    private var meta: [String: Any] = [:]
    private let keepAudio: Bool

    init(directory: URL, keepAudio: Bool) throws {
        self.directory = directory
        self.keepAudio = keepAudio
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        events = try RunLog.create(directory.appendingPathComponent("events.jsonl"))
        timing = try RunLog.create(directory.appendingPathComponent("timing.csv"))
        timing.write(Data("stream,cycle,host_ns,sample_time,frames,channels,peak\n".utf8))
    }

    private static func create(_ url: URL) throws -> FileHandle {
        FileManager.default.createFile(atPath: url.path, contents: nil)
        return try FileHandle(forWritingTo: url)
    }

    func event(_ type: String, _ fields: [String: Any] = [:]) {
        var line = fields
        line["type"] = type
        line["host_ns"] = HAL.nowNanos()
        guard let data = try? JSONSerialization.data(withJSONObject: line, options: [.sortedKeys]) else { return }
        lock.lock(); defer { lock.unlock() }
        events.write(data)
        events.write(Data("\n".utf8))
    }

    func row(stream: String, cycle: Int, hostNanos: UInt64, sampleTime: Double, frames: Int, channels: Int, peak: Float) {
        let text = "\(stream),\(cycle),\(hostNanos),\(Int64(sampleTime)),\(frames),\(channels),\(peak)\n"
        lock.lock(); defer { lock.unlock() }
        timing.write(Data(text.utf8))
    }

    func samples(stream: String, _ bytes: UnsafeRawPointer, count: Int) {
        guard keepAudio else { return }
        lock.lock(); defer { lock.unlock() }
        let handle: FileHandle
        if let existing = audio[stream] {
            handle = existing
        } else if let created = try? RunLog.create(directory.appendingPathComponent("\(stream).f32")) {
            audio[stream] = created
            handle = created
        } else {
            return
        }
        handle.write(Data(bytes: bytes, count: count))
    }

    func setMeta(_ key: String, _ value: Any) {
        lock.lock(); defer { lock.unlock() }
        meta[key] = value
    }

    func close() {
        lock.lock(); defer { lock.unlock() }
        if let data = try? JSONSerialization.data(withJSONObject: meta, options: [.prettyPrinted, .sortedKeys]) {
            try? data.write(to: directory.appendingPathComponent("meta.json"))
        }
        try? events.close()
        try? timing.close()
        audio.values.forEach { try? $0.close() }
    }
}
