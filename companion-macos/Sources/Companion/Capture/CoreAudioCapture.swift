import AVFoundation
import AudioToolbox
import CoreAudio
import Foundation

/// The production capture: a Core Audio process tap read through a private aggregate device for the
/// call, and AVAudioEngine for the microphone. Two clocks, each frame stamped with its own sample index
/// and host time; which aggregate buffer is which when the microphone shares the tap's aggregate is an
/// open question of RQ1, so the channels are kept apart until it is answered.
///
/// Recorded traps (research §1.6, consequence 6): `isExclusive` is never written after an initialiser,
/// and the aggregate carries the tap-auto-start key.
public final class CoreAudioCapture: CaptureBackend {
    private var tap = AudioObjectID(kAudioObjectUnknown)
    private var aggregate = AudioObjectID(kAudioObjectUnknown)
    private var procID: AudioDeviceIOProcID?
    private let ioQueue = DispatchQueue(label: "pisar.companion.tap")
    private var engine: AVAudioEngine?
    private var callOrigin: Double?
    private var micOrigin: Int64?
    private var micCounter: UInt64 = 0
    /// What the tap's IO proc has seen; read and written on [ioQueue] only, summarised when it stops.
    private var tapStats: TapStats?
    private let diagnose: (String) -> Void

    /// [diagnose] receives one line per fact about the tap — its format, the aggregate's buffers, what the
    /// IO proc saw — for the companion's log: a call channel with no frames says nothing else (B-03).
    public init(diagnose: @escaping (String) -> Void = { FileHandle.standardError.write(Data(("pisar-companion: " + $0 + "\n").utf8)) }) {
        self.diagnose = diagnose
    }

    public func start(source: CaptureSource, microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws {
        callOrigin = nil
        micOrigin = nil
        micCounter = 0
        do {
            try startTap(source: source, onAudio: onAudio)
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
        if aggregate != kAudioObjectUnknown, let procID {
            AudioDeviceStop(aggregate, procID)
            AudioDeviceDestroyIOProcID(aggregate, procID)
        }
        procID = nil
        ioQueue.sync {}
        if let stats = tapStats {
            diagnose("tap ended: \(stats)")
            tapStats = nil
        }
        if aggregate != kAudioObjectUnknown { AudioHardwareDestroyAggregateDevice(aggregate) }
        if tap != kAudioObjectUnknown { AudioHardwareDestroyProcessTap(tap) }
        aggregate = AudioObjectID(kAudioObjectUnknown)
        tap = AudioObjectID(kAudioObjectUnknown)
        if let engine {
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
        }
        engine = nil
    }

    private func startTap(source: CaptureSource, onAudio: @escaping (AudioFrame) -> Void) throws {
        let description: CATapDescription
        switch source {
        case .system:
            // The companion and the app that started it: neither is the call.
            let own = [getpid(), getppid()].compactMap { HAL.processObject(pid: $0) }
            description = CATapDescription(stereoGlobalTapButExcludeProcesses: own)
        case .app(let bundleID):
            description = CATapDescription(stereoMixdownOfProcesses: [])
            description.bundleIDs = [bundleID]
            description.isProcessRestoreEnabled = true
        }
        // A tap no longer asks by itself once the grant was reset: ask, and log the answer (B-03).
        let before = Permission.preflight("kTCCServiceAudioCapture")
        if before != 0 {
            diagnose("audio capture preflight \(before) before the tap: asking")
            let diagnose = self.diagnose
            Permission.request("kTCCServiceAudioCapture") { diagnose("audio capture request answered: \($0)") }
        }
        description.name = "pisar call"
        description.isPrivate = true
        description.muteBehavior = .unmuted
        try HAL.check(AudioHardwareCreateProcessTap(description, &tap), "AudioHardwareCreateProcessTap")

        let output = try HAL.defaultDevice(input: false)
        guard let outputUID = HAL.uid(output) else { throw HAL.Failure(call: "default output UID", status: -1) }
        let composition: [String: Any] = [
            kAudioAggregateDeviceNameKey: "pisar call",
            kAudioAggregateDeviceUIDKey: "io.github.youndie.pisar.call.\(UUID().uuidString)",
            kAudioAggregateDeviceIsPrivateKey: true,
            kAudioAggregateDeviceIsStackedKey: false,
            kAudioAggregateDeviceTapAutoStartKey: true,
            kAudioAggregateDeviceMainSubDeviceKey: outputUID,
            kAudioAggregateDeviceSubDeviceListKey: [[kAudioSubDeviceUIDKey: outputUID]],
            kAudioAggregateDeviceTapListKey: [[kAudioSubTapUIDKey: description.uuid.uuidString, kAudioSubTapDriftCompensationKey: true]],
        ]
        try HAL.check(AudioHardwareCreateAggregateDevice(composition as CFDictionary, &aggregate), "AudioHardwareCreateAggregateDevice")
        let rate = (try? HAL.scalar(aggregate, kAudioDevicePropertyNominalSampleRate, initial: Float64(48_000))) ?? 48_000
        // An output device with an input of its own (a headset) puts its input buffers before the tap's.
        let skip = HAL.inputChannelsPerBuffer(output).count
        let format = HAL.tapFormat(tap)
        diagnose("tap \(source) on output \"\(HAL.string(output, kAudioObjectPropertyName) ?? "?")\": tap format "
            + (format.map { "\($0.mSampleRate) Hz, \($0.mChannelsPerFrame) ch, flags \($0.mFormatFlags)" } ?? "unreadable")
            + "; aggregate \(rate) Hz, input buffers \(HAL.inputChannelsPerBuffer(aggregate)), skipping \(skip)")
        tapStats = TapStats()

        let status = AudioDeviceCreateIOProcIDWithBlock(&procID, aggregate, ioQueue) { [weak self] _, input, inputTime, _, _ in
            guard let self else { return }
            let buffers = UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: input))
            self.tapStats?.see(buffers) { self.diagnose("tap's first callback: \($0)") }
            let time = inputTime.pointee
            let origin = self.callOrigin ?? time.mSampleTime
            self.callOrigin = origin
            guard let frame = Self.interleaved(Array(buffers.dropFirst(skip)), channel: .call, rate: rate,
                                               firstSample: UInt64(max(0, time.mSampleTime - origin)),
                                               hostNanos: HAL.nanos(time.mHostTime)) else { return }
            self.tapStats?.delivered += 1
            onAudio(frame)
        }
        try HAL.check(status, "AudioDeviceCreateIOProcIDWithBlock")
        try HAL.check(AudioDeviceStart(aggregate, procID), "AudioDeviceStart")
        diagnose("permission preflight: audio capture \(Permission.preflight("kTCCServiceAudioCapture")), "
            + "microphone \(Permission.preflight("kTCCServiceMicrophone")); aggregate alive "
            + "\((try? HAL.scalar(aggregate, kAudioDevicePropertyDeviceIsAlive, initial: UInt32(0))) ?? 99), running "
            + "\((try? HAL.scalar(aggregate, kAudioDevicePropertyDeviceIsRunning, initial: UInt32(0))) ?? 99)")
        let tapUID = description.uuid.uuidString
        ioQueue.asyncAfter(deadline: .now() + 3) { [weak self] in
            guard let self, let stats = self.tapStats else { return }
            self.diagnose("tap after 3 s: \(stats)")
            if stats.callbacks == 0 {
                // Which half is dead: a tap-only aggregate tells the tap from the output sub-device.
                self.diagnose("tap-only aggregate: \(Self.probeTapOnly(tapUID: tapUID))")
                // Off the IO queue, so the call tap's own callbacks are not held up behind the probes.
                DispatchQueue.global().async { self.probeMatrix(outputUID: outputUID) }
            }
        }
    }

    /// Runs only after the call tap gave no callback in 3 s, so the recording is already lost: tries the
    /// variants that differ from a known-working tap (AudioCap: not private, an explicit UUID; one per
    /// process), then the same with the microphone stopped, one second each, and logs each (B-03).
    private func probeMatrix(outputUID: String) {
        let own = [getpid(), getppid()].compactMap { HAL.processObject(pid: $0) }
        let playing = listAudioProcesses().filter { $0.runningOutput && !own.contains($0.object) }.map(\.object)
        func global() -> CATapDescription {
            let d = CATapDescription(stereoGlobalTapButExcludeProcesses: own)
            d.uuid = UUID()
            return d
        }
        func perProcess() -> CATapDescription {
            let d = CATapDescription(stereoMixdownOfProcesses: playing)
            d.uuid = UUID()
            return d
        }
        func round(_ label: String) {
            diagnose("\(label) global, public, own uuid, with output: \(Self.probe(global(), outputUID: outputUID))")
            diagnose("\(label) global, public, own uuid, tap only: \(Self.probe(global(), outputUID: nil))")
            let privateTap = global()
            privateTap.isPrivate = true
            diagnose("\(label) global, private, with output: \(Self.probe(privateTap, outputUID: outputUID))")
            diagnose("\(label) \(playing.count) playing processes, with output: \(Self.probe(perProcess(), outputUID: outputUID))")
        }
        round("probe, microphone on:")
        if let engine {
            engine.stop()
            Thread.sleep(forTimeInterval: 0.5)
            round("probe, microphone off:")
            diagnose("microphone stopped; call tap now: \(ioQueue.sync { tapStats.map { "\($0)" } ?? "gone" })")
        }
    }

    /// A tap of [description] in an aggregate (with the output device as its clock, or alone), run for one
    /// second: whether it was created, started, how often it called back and its peak.
    static func probe(_ description: CATapDescription, outputUID: String?) -> String {
        description.muteBehavior = .unmuted
        var tap = AudioObjectID(kAudioObjectUnknown)
        let made = AudioHardwareCreateProcessTap(description, &tap)
        guard made == noErr else { return "tap not created: \(made)" }
        defer { AudioHardwareDestroyProcessTap(tap) }
        var composition: [String: Any] = [
            kAudioAggregateDeviceNameKey: "pisar probe",
            kAudioAggregateDeviceUIDKey: "io.github.youndie.pisar.probe.\(UUID().uuidString)",
            kAudioAggregateDeviceIsPrivateKey: true,
            kAudioAggregateDeviceIsStackedKey: false,
            kAudioAggregateDeviceTapAutoStartKey: true,
            kAudioAggregateDeviceTapListKey: [[kAudioSubTapDriftCompensationKey: true, kAudioSubTapUIDKey: description.uuid.uuidString]],
        ]
        if let outputUID {
            composition[kAudioAggregateDeviceMainSubDeviceKey] = outputUID
            composition[kAudioAggregateDeviceSubDeviceListKey] = [[kAudioSubDeviceUIDKey: outputUID]]
        }
        return run(composition)
    }

    private static func run(_ composition: [String: Any]) -> String {
        var device = AudioObjectID(kAudioObjectUnknown)
        let created = AudioHardwareCreateAggregateDevice(composition as CFDictionary, &device)
        guard created == noErr else { return "aggregate not created: \(created)" }
        defer { AudioHardwareDestroyAggregateDevice(device) }
        let queue = DispatchQueue(label: "pisar.companion.probe")
        let counts = ProbeCounts()
        var proc: AudioDeviceIOProcID?
        let made = AudioDeviceCreateIOProcIDWithBlock(&proc, device, queue) { _, input, _, _, _ in
            counts.callbacks += 1
            for buffer in UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: input)) {
                guard let data = buffer.mData?.assumingMemoryBound(to: Float.self) else { continue }
                for i in 0..<(Int(buffer.mDataByteSize) / MemoryLayout<Float>.size) { counts.peak = max(counts.peak, abs(data[i])) }
            }
        }
        guard made == noErr, let proc else { return "no IO proc: \(made)" }
        let started = AudioDeviceStart(device, proc)
        Thread.sleep(forTimeInterval: 0.3)
        let running = (try? HAL.scalar(device, kAudioDevicePropertyDeviceIsRunning, initial: UInt32(0))) ?? 99
        Thread.sleep(forTimeInterval: 0.7)
        AudioDeviceStop(device, proc)
        AudioDeviceDestroyIOProcID(device, proc)
        return queue.sync { "start \(started), running \(running), callbacks in 1 s \(counts.callbacks), peak \(counts.peak)" }
    }

    /// A second aggregate holding the tap alone, run for one second off the IO queue: its callback count
    /// and peak. Diagnostics only (B-03).
    static func probeTapOnly(tapUID: String) -> String {
        var device = AudioObjectID(kAudioObjectUnknown)
        let composition: [String: Any] = [
            kAudioAggregateDeviceNameKey: "pisar probe",
            kAudioAggregateDeviceUIDKey: "io.github.youndie.pisar.probe.\(UUID().uuidString)",
            kAudioAggregateDeviceIsPrivateKey: true,
            kAudioAggregateDeviceTapAutoStartKey: true,
            kAudioAggregateDeviceTapListKey: [[kAudioSubTapUIDKey: tapUID]],
        ]
        let created = AudioHardwareCreateAggregateDevice(composition as CFDictionary, &device)
        guard created == noErr else { return "not created: \(created)" }
        defer { AudioHardwareDestroyAggregateDevice(device) }
        let queue = DispatchQueue(label: "pisar.companion.probe")
        let counts = ProbeCounts()
        var proc: AudioDeviceIOProcID?
        let made = AudioDeviceCreateIOProcIDWithBlock(&proc, device, queue) { _, input, _, _, _ in
            counts.callbacks += 1
            for buffer in UnsafeMutableAudioBufferListPointer(UnsafeMutablePointer(mutating: input)) {
                guard let data = buffer.mData?.assumingMemoryBound(to: Float.self) else { continue }
                for i in 0..<(Int(buffer.mDataByteSize) / MemoryLayout<Float>.size) { counts.peak = max(counts.peak, abs(data[i])) }
            }
        }
        guard made == noErr, let proc else { return "no IO proc: \(made)" }
        let started = AudioDeviceStart(device, proc)
        Thread.sleep(forTimeInterval: 1)
        AudioDeviceStop(device, proc)
        AudioDeviceDestroyIOProcID(device, proc)
        return queue.sync { "start \(started), callbacks in 1 s \(counts.callbacks), peak \(counts.peak)" }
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

    /// The tap's buffers as one interleaved frame, whether the HAL hands them over interleaved in one
    /// buffer or one buffer per channel.
    static func interleaved(_ buffers: [AudioBuffer], channel: AudioFrame.Channel, rate: Double, firstSample: UInt64, hostNanos: UInt64) -> AudioFrame? {
        guard let first = buffers.first, first.mData != nil, first.mDataByteSize > 0 else { return nil }
        if buffers.count == 1 {
            let count = Int(first.mDataByteSize) / MemoryLayout<Float>.size
            let pointer = first.mData!.assumingMemoryBound(to: Float.self)
            return AudioFrame(channel: channel, sampleRate: UInt32(rate), channels: UInt16(first.mNumberChannels), firstSample: firstSample,
                              hostTimeNanos: hostNanos, samples: Array(UnsafeBufferPointer(start: pointer, count: count)))
        }
        let frames = Int(first.mDataByteSize) / MemoryLayout<Float>.size
        var samples = [Float](repeating: 0, count: frames * buffers.count)
        for (index, buffer) in buffers.enumerated() {
            guard let data = buffer.mData?.assumingMemoryBound(to: Float.self) else { continue }
            for frame in 0..<frames { samples[frame * buffers.count + index] = data[frame] }
        }
        return AudioFrame(channel: channel, sampleRate: UInt32(rate), channels: UInt16(buffers.count), firstSample: firstSample,
                          hostTimeNanos: hostNanos, samples: samples)
    }
}

/// What a tap's IO proc saw, for the log: how often it ran, what its buffers held, how many frames left.
struct TapStats: CustomStringConvertible {
    var callbacks = 0
    var noBuffers = 0
    var nilData = 0
    var emptyData = 0
    var delivered = 0
    private var described = false

    /// Counts one callback's [buffers]; the first one's layout goes to [first].
    mutating func see(_ buffers: UnsafeMutableAudioBufferListPointer, first: (String) -> Void) {
        callbacks += 1
        if buffers.count == 0 { noBuffers += 1 }
        for buffer in buffers {
            if buffer.mData == nil { nilData += 1 } else if buffer.mDataByteSize == 0 { emptyData += 1 }
        }
        if !described {
            described = true
            first(buffers.map { "\($0.mNumberChannels) ch, \($0.mDataByteSize) B" + ($0.mData == nil ? ", no data" : "") }.description)
        }
    }

    var description: String {
        "callbacks \(callbacks), frames delivered \(delivered), callbacks with no buffers \(noBuffers), buffers with no data \(nilData), empty buffers \(emptyData)"
    }
}


private final class ProbeCounts: @unchecked Sendable {
    var callbacks = 0
    var peak: Float = 0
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
