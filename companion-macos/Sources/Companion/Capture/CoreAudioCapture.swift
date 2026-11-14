import AVFoundation
import AudioToolbox
import CoreAudio
import CoreMedia
import Foundation
import ScreenCaptureKit

/// The production capture: the call through ScreenCaptureKit's audio, the microphone through
/// AVAudioEngine. Two clocks, each frame stamped with its own sample index and host time.
///
/// The call was a Core Audio process tap until 2026-11-14: on macOS 27.0.1 a tap's aggregate never ran —
/// created, started with noErr, never running, no IO callback — with the audio-capture grant given, in
/// every variant tried and after coreaudiod was restarted, while ScreenCaptureKit heard the same Mac's
/// sound (B-03). The price is the screen-recording grant; no picture is kept, the stream's video is 2 × 2
/// pixels once a second because ScreenCaptureKit runs no stream without a display.
public final class CoreAudioCapture: CaptureBackend {
    private var stream: SCStream?
    private var output: CallOutput?
    private var engine: AVAudioEngine?
    private var micOrigin: Int64?
    private var micCounter: UInt64 = 0
    private let diagnose: (String) -> Void

    /// [diagnose] receives one line per fact about the call's capture for the companion's log: a call
    /// channel with no frames says nothing else (B-03).
    public init(diagnose: @escaping (String) -> Void = { FileHandle.standardError.write(Data(("pisar-companion: " + $0 + "\n").utf8)) }) {
        self.diagnose = diagnose
    }

    public func start(source: CaptureSource, microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws {
        micOrigin = nil
        micCounter = 0
        do {
            try startCall(source: source, onAudio: onAudio)
            try startMicrophone(microphone, onAudio: onAudio)
        } catch {
            stop()
            throw error
        }
    }

    public func monitor(microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws {
        micOrigin = nil
        micCounter = 0
        do {
            try startMicrophone(microphone, onAudio: onAudio)
        } catch {
            stop()
            throw error
        }
    }

    public func stop() {
        if let stream {
            let stopped = DispatchSemaphore(value: 0)
            stream.stopCapture { _ in stopped.signal() }
            _ = stopped.wait(timeout: .now() + 5)
        }
        stream = nil
        if let output {
            output.queue.sync {}
            diagnose("call capture ended: \(output.buffers) buffers, \(output.frames) frames")
        }
        output = nil
        if let engine {
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
        }
        engine = nil
    }

    /// The call: all the display's audio but this process's and the app's, or one application's.
    func startCall(source: CaptureSource, onAudio: @escaping (AudioFrame) -> Void) throws {
        diagnose("screen recording preflight \(Permission.preflight("kTCCServiceScreenCapture"))")
        let content = try Self.await { try await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: false) }
        guard let display = content.displays.first else { throw CaptureFailure("no display to capture the call's audio from") }
        let filter: SCContentFilter
        switch source {
        case .system:
            let ours = content.applications.filter { $0.processID == getpid() || $0.processID == getppid() }
            filter = SCContentFilter(display: display, excludingApplications: ours, exceptingWindows: [])
        case .app(let bundleID):
            let apps = content.applications.filter { Self.belongs($0.bundleIdentifier, to: bundleID) }
            guard !apps.isEmpty else { throw CaptureFailure("\(bundleID) is not running") }
            filter = SCContentFilter(display: display, including: apps, exceptingWindows: [])
        }
        let config = SCStreamConfiguration()
        config.capturesAudio = true
        config.sampleRate = 48_000
        config.channelCount = 2
        config.excludesCurrentProcessAudio = true
        config.width = 2
        config.height = 2
        config.minimumFrameInterval = CMTime(value: 1, timescale: 1)
        let output = CallOutput(onAudio: onAudio)
        let stream = SCStream(filter: filter, configuration: config, delegate: nil)
        try stream.addStreamOutput(output, type: .audio, sampleHandlerQueue: output.queue)
        try Self.await { try await stream.startCapture() }
        self.output = output
        self.stream = stream
        diagnose("call capture started: \(source)")
    }

    /// Whether an application with [candidate] belongs to the source [bundleID]: the same id, one of its
    /// helpers (`com.google.Chrome.helper` under `com.google.Chrome`), or the app a helper source names.
    static func belongs(_ candidate: String, to bundleID: String) -> Bool {
        candidate == bundleID || candidate.hasPrefix(bundleID + ".") || bundleID.hasPrefix(candidate + ".")
    }

    /// Runs [work] to the end from a thread that is not the main one; a refusal by the system names it.
    private static func `await`<T>(_ work: @escaping @Sendable () async throws -> T) throws -> T {
        let done = DispatchSemaphore(value: 0)
        let box = ResultBox<T>()
        Task {
            do { box.result = .success(try await work()) } catch { box.result = .failure(error) }
            done.signal()
        }
        guard done.wait(timeout: .now() + 20) == .success, let result = box.result else {
            throw CaptureFailure("ScreenCaptureKit did not answer in 20 s")
        }
        switch result {
        case .success(let value): return value
        case .failure(let error):
            let ns = error as NSError
            if ns.domain == SCStreamErrorDomain, ns.code == SCStreamError.userDeclined.rawValue {
                throw CaptureFailure("permission: screen recording was not granted (\(ns.localizedDescription))")
            }
            throw CaptureFailure("ScreenCaptureKit: \(ns.localizedDescription) (\(ns.domain) \(ns.code))")
        }
    }

    private func startMicrophone(_ microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws {
        let engine = AVAudioEngine()
        if microphone != "default" {
            guard var device = HAL.device(uid: microphone), let unit = engine.inputNode.audioUnit else {
                throw HAL.Failure(call: "microphone \(microphone)", status: -1)
            }
            try HAL.check(
                AudioUnitSetProperty(unit, kAudioOutputUnitProperty_CurrentDevice, kAudioUnitScope_Global, 0, &device, UInt32(MemoryLayout<AudioObjectID>.size)),
                "AudioUnitSetProperty(CurrentDevice)"
            )
        }
        let format = engine.inputNode.outputFormat(forBus: 0)
        engine.inputNode.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak self] buffer, when in
            guard let self, let data = buffer.floatChannelData else { return }
            let frames = Int(buffer.frameLength)
            let channels = Int(buffer.format.channelCount)
            var samples = [Float](repeating: 0, count: frames * channels)
            for frame in 0..<frames {
                for channel in 0..<channels { samples[frame * channels + channel] = data[channel][frame] }
            }
            let first: UInt64
            if when.isSampleTimeValid {
                let origin = self.micOrigin ?? when.sampleTime
                self.micOrigin = origin
                first = UInt64(max(0, when.sampleTime - origin))
            } else {
                first = self.micCounter
            }
            self.micCounter = first + UInt64(frames)
            onAudio(AudioFrame(channel: .microphone, sampleRate: UInt32(format.sampleRate), channels: UInt16(channels),
                               firstSample: first, hostTimeNanos: HAL.nanos(when.hostTime), samples: samples))
        }
        try engine.start()
        self.engine = engine
    }

}

/// A capture that could not start, with the reason the app shows.
struct CaptureFailure: Error, CustomStringConvertible {
    let description: String
    init(_ description: String) { self.description = description }
}

private final class ResultBox<T>: @unchecked Sendable {
    var result: Result<T, Error>?
}

/// ScreenCaptureKit's audio as the call channel's frames: interleaved Float32, the first sample counted
/// from the stream's first presentation time, so a gap in the times is a gap in the counter.
final class CallOutput: NSObject, SCStreamOutput {
    let queue = DispatchQueue(label: "pisar.companion.call")
    private let onAudio: (AudioFrame) -> Void
    private var origin: CMTime?
    private(set) var buffers = 0
    private(set) var frames = 0

    init(onAudio: @escaping (AudioFrame) -> Void) {
        self.onAudio = onAudio
    }

    func stream(_ stream: SCStream, didOutputSampleBuffer buffer: CMSampleBuffer, of type: SCStreamOutputType) {
        guard type == .audio, buffer.isValid,
              let format = CMSampleBufferGetFormatDescription(buffer),
              let asbd = CMAudioFormatDescriptionGetStreamBasicDescription(format)?.pointee else { return }
        let pts = CMSampleBufferGetPresentationTimeStamp(buffer)
        let start = origin ?? pts
        origin = start
        let rate = asbd.mSampleRate
        let first = UInt64(max(0, (CMTimeGetSeconds(pts) - CMTimeGetSeconds(start)) * rate).rounded())
        var channels: [[Float]] = []
        try? buffer.withAudioBufferList { list, _ in
            for audio in list {
                guard let data = audio.mData?.assumingMemoryBound(to: Float.self) else { continue }
                let count = Int(audio.mDataByteSize) / MemoryLayout<Float>.size
                let width = max(1, Int(audio.mNumberChannels))
                // Interleaved in one buffer, or one buffer per channel: split into channels either way.
                for c in 0..<width {
                    channels.append(stride(from: c, to: count, by: width).map { data[$0] })
                }
            }
        }
        guard let length = channels.first?.count, length > 0 else { return }
        var samples = [Float](repeating: 0, count: length * channels.count)
        for (c, channel) in channels.enumerated() {
            for i in 0..<min(length, channel.count) { samples[i * channels.count + c] = channel[i] }
        }
        buffers += 1
        frames += length
        onAudio(AudioFrame(channel: .call, sampleRate: UInt32(rate), channels: UInt16(channels.count), firstSample: first,
                           hostTimeNanos: UInt64(max(0, CMTimeGetSeconds(pts)) * 1_000_000_000), samples: samples))
    }
}

/// The system's own answer on a permission, through TCC's preflight: 0 granted, 1 denied, 2 not decided,
/// -1 when it cannot be asked. Private API, read for the log only, never to decide anything.
enum Permission {
    static func preflight(_ service: String) -> Int {
        guard let tcc = dlopen("/System/Library/PrivateFrameworks/TCC.framework/Versions/A/TCC", RTLD_NOW),
              let symbol = dlsym(tcc, "TCCAccessPreflight") else { return -1 }
        typealias Preflight = @convention(c) (CFString, CFDictionary?) -> Int
        return unsafeBitCast(symbol, to: Preflight.self)(service as CFString, nil)
    }

    /// TCC's request for [service]: the system's prompt when it has not been decided; [answer] gets whether
    /// it was granted. Private API, as AudioCap uses it.
    static func request(_ service: String, answer: @escaping (Bool) -> Void) {
        guard let tcc = dlopen("/System/Library/PrivateFrameworks/TCC.framework/Versions/A/TCC", RTLD_NOW),
              let symbol = dlsym(tcc, "TCCAccessRequest") else { return answer(false) }
        typealias Request = @convention(c) (CFString, CFDictionary?, @escaping (Bool) -> Void) -> Void
        unsafeBitCast(symbol, to: Request.self)(service as CFString, nil, answer)
    }
}
