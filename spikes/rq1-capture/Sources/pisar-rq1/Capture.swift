import CoreAudio
import Foundation

/// The two tap shapes RQ1 measures (research §1.6, D13).
enum TapShape: CustomStringConvertible {
    /// Every process but this one: the default of the five existing tools.
    case global
    /// Only these bundle ids, with process restore on: possible from macOS 26.0.
    case apps([String])

    var description: String {
        switch self {
        case .global: return "global"
        case .apps(let ids): return "app:" + ids.joined(separator: "+")
        }
    }

    /// `global`, or `app:<bundle id>[+<bundle id>…]`.
    static func parse(_ text: String) -> TapShape? {
        if text == "global" { return .global }
        guard text.hasPrefix("app:") else { return nil }
        let ids = text.dropFirst(4).split(separator: "+").map(String.init)
        return ids.isEmpty ? nil : .apps(ids)
    }
}

/// One tap, the private aggregate device that reads it, and the IO block that logs every buffer.
///
/// Known traps, from research §1.6 consequence 6: `isExclusive` is never written after an
/// initialiser (it is the direction flag, and writing it inverts the tap into recording silence),
/// and the aggregate carries the tap-auto-start key (without it the tap never starts, which looks
/// exactly like a denied permission).
final class TapCapture {
    let name: String
    let log: RunLog
    let silenceAfter: Double
    private(set) var tap = AudioObjectID(kAudioObjectUnknown)
    private(set) var aggregate = AudioObjectID(kAudioObjectUnknown)
    private var procID: AudioDeviceIOProcID?
    private let queue: DispatchQueue
    private var cycle = 0
    /// The loudest sample seen on any stream; read after `stop()`, which drains the IO queue.
    private(set) var maxPeak: Float = 0
    private var quietSince: [String: UInt64] = [:]
    private var reportedQuiet: Set<String> = []

    /// The level under which a buffer counts as flat. Exact zeros are what a denied tap delivers;
    /// the floor sits far above them and far below any speech.
    static let flatPeak: Float = 1e-5

    init(name: String, log: RunLog, silenceAfter: Double) {
        self.name = name
        self.log = log
        self.silenceAfter = silenceAfter
        queue = DispatchQueue(label: "pisar.rq1.io.\(name)")
    }

    /// Builds the tap and its aggregate. `micUID` puts the microphone into the same aggregate as a
    /// sub-device, so both channels share a clock (research §1.1, consequence 4 — a hypothesis).
    func build(shape: TapShape, excluding own: [AudioObjectID], micUID: String?, selfObject: AudioObjectID? = nil) throws {
        let description: CATapDescription
        switch shape {
        case .global where selfObject != nil:
            description = CATapDescription(stereoMixdownOfProcesses: [selfObject!])
        case .global:
            description = CATapDescription(stereoGlobalTapButExcludeProcesses: own)
        case .apps(let ids):
            description = CATapDescription(stereoMixdownOfProcesses: [])
            description.bundleIDs = ids
            description.isProcessRestoreEnabled = true
        }
        description.name = "pisar rq1 \(name)"
        description.isPrivate = true
        description.muteBehavior = .unmuted

        try HAL.check(AudioHardwareCreateProcessTap(description, &tap), "AudioHardwareCreateProcessTap")
        let format = try HAL.scalar(tap, kAudioTapPropertyFormat, initial: AudioStreamBasicDescription())

        let mainUID: String
        if let micUID {
            mainUID = micUID
        } else {
            let output = try HAL.defaultDevice(input: false)
            guard let uid = HAL.uid(output) else { throw HAL.Failure(call: "default output UID", status: -1) }
            mainUID = uid
        }
        let composition: [String: Any] = [
            kAudioAggregateDeviceNameKey: "pisar rq1 \(name)",
            kAudioAggregateDeviceUIDKey: "io.github.youndie.pisar.rq1.\(name).\(UUID().uuidString)",
            kAudioAggregateDeviceIsPrivateKey: true,
            kAudioAggregateDeviceIsStackedKey: false,
            kAudioAggregateDeviceTapAutoStartKey: true,
            kAudioAggregateDeviceMainSubDeviceKey: mainUID,
            kAudioAggregateDeviceSubDeviceListKey: [[kAudioSubDeviceUIDKey: mainUID]],
            kAudioAggregateDeviceTapListKey: [[
                kAudioSubTapUIDKey: description.uuid.uuidString,
                kAudioSubTapDriftCompensationKey: true,
            ]],
        ]
        try HAL.check(AudioHardwareCreateAggregateDevice(composition as CFDictionary, &aggregate),
                      "AudioHardwareCreateAggregateDevice")

        log.setMeta("tap.\(name)", [
            "shape": shape.description,
            "excluded_process_objects": own.map { Int($0) },
            "tap_rate": format.mSampleRate,
            "tap_channels": Int(format.mChannelsPerFrame),
            "tap_format_flags": Int(format.mFormatFlags),
            "aggregate_main_subdevice": mainUID,
            "aggregate_rate": HAL.nominalRate(aggregate),
            "aggregate_input_layout": HAL.inputLayout(aggregate),
            "mic_in_aggregate": micUID != nil,
        ])
    }

    func start() throws {
        let status = AudioDeviceCreateIOProcIDWithBlock(&procID, aggregate, queue) { [weak self] _, input, inputTime, _, _ in
            self?.handle(input, inputTime.pointee)
        }
        try HAL.check(status, "AudioDeviceCreateIOProcIDWithBlock")
        try HAL.check(AudioDeviceStart(aggregate, procID), "AudioDeviceStart")
        log.event("tap_started", ["tap": name])
    }

    private func handle(_ input: UnsafePointer<AudioBufferList>, _ time: AudioTimeStamp) {
        cycle += 1
        let host = HAL.nanos(time.mHostTime)
        let buffers = UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: input))
        for (index, buffer) in buffers.enumerated() {
            guard let data = buffer.mData else { continue }
            let channels = Int(buffer.mNumberChannels)
            let count = Int(buffer.mDataByteSize) / MemoryLayout<Float>.size
            let frames = channels > 0 ? count / channels : 0
            let floats = data.assumingMemoryBound(to: Float.self)
            var peak: Float = 0
            for k in 0..<count { peak = max(peak, abs(floats[k])) }
            maxPeak = max(maxPeak, peak)
            let stream = "\(name).in\(index)"
            log.samples(stream: stream, data, count: Int(buffer.mDataByteSize))
            log.row(stream: stream, cycle: cycle, hostNanos: host, sampleTime: time.mSampleTime,
                    frames: frames, channels: channels, peak: peak)
            watchSilence(stream: stream, peak: peak, host: host)
        }
    }

    /// The `silent` event of the companion protocol, in miniature: a stream whose peak stays under
    /// the floor for `silenceAfter` seconds is reported once, and again as `sound` when it returns.
    private func watchSilence(stream: String, peak: Float, host: UInt64) {
        if peak < TapCapture.flatPeak {
            let since = quietSince[stream] ?? host
            quietSince[stream] = since
            if !reportedQuiet.contains(stream), Double(host - since) / 1e9 >= silenceAfter {
                reportedQuiet.insert(stream)
                log.event("silent", ["stream": stream, "flat_since_ns": since])
            }
        } else {
            if reportedQuiet.remove(stream) != nil { log.event("sound", ["stream": stream]) }
            quietSince[stream] = nil
        }
    }

    func stop() {
        if aggregate != kAudioObjectUnknown, let procID {
            AudioDeviceStop(aggregate, procID)
            AudioDeviceDestroyIOProcID(aggregate, procID)
        }
        queue.sync {}
        if aggregate != kAudioObjectUnknown { AudioHardwareDestroyAggregateDevice(aggregate) }
        if tap != kAudioObjectUnknown { AudioHardwareDestroyProcessTap(tap) }
        log.event("tap_stopped", ["tap": name, "cycles": cycle])
    }
}
