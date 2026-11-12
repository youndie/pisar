import AVFoundation
import CoreAudio
import Foundation

/// The microphone on a clock of its own, through AVAudioEngine: the arm that is compared with the
/// microphone inside the tap's aggregate device. Logged in the same rows, as stream `mic`.
final class SeparateMicrophone {
    private let engine = AVAudioEngine()
    private let log: RunLog
    private var cycle = 0

    init(log: RunLog) { self.log = log }

    func start() throws {
        let input = engine.inputNode
        let format = input.outputFormat(forBus: 0)
        log.setMeta("mic.separate", ["rate": format.sampleRate, "channels": Int(format.channelCount)])
        input.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak self] buffer, when in
            guard let self, let channel = buffer.floatChannelData?[0] else { return }
            self.cycle += 1
            let frames = Int(buffer.frameLength)
            var peak: Float = 0
            for k in 0..<frames { peak = max(peak, abs(channel[k])) }
            self.log.samples(stream: "mic", channel, count: frames * MemoryLayout<Float>.size)
            self.log.row(stream: "mic", cycle: self.cycle, hostNanos: HAL.nanos(when.hostTime),
                         sampleTime: Double(when.sampleTime), frames: frames, channels: 1, peak: peak)
        }
        try engine.start()
        log.event("mic_started", ["mode": "separate"])
    }

    func stop() {
        engine.inputNode.removeTap(onBus: 0)
        engine.stop()
        log.event("mic_stopped", ["cycles": cycle])
    }
}

/// An inaudible tone played by this process and heard through a tap of this process alone: the
/// permission probe of research §1.6, consequence 3. Heard is granted; zeros are denied.
enum PermissionProbe {
    static let amplitude: Float = 0.00316   // −50 dBFS
    static let heard: Float = 0.001

    static func run(log: RunLog, seconds: Double = 1.5) throws -> String {
        let engine = AVAudioEngine()
        let rate = engine.outputNode.outputFormat(forBus: 0).sampleRate
        let frequency = min(18_000, rate * 0.375)
        var phase = 0.0
        let step = 2 * Double.pi * frequency / rate
        let source = AVAudioSourceNode { _, _, frameCount, bufferList in
            let buffers = UnsafeMutableAudioBufferListPointer(bufferList)
            for frame in 0..<Int(frameCount) {
                let value = amplitude * Float(sin(phase))
                phase += step
                for buffer in buffers { buffer.mData?.assumingMemoryBound(to: Float.self)[frame] = value }
            }
            return noErr
        }
        engine.attach(source)
        engine.connect(source, to: engine.mainMixerNode, format: AVAudioFormat(standardFormatWithSampleRate: rate, channels: 1))
        try engine.start()
        defer { engine.stop() }
        Thread.sleep(forTimeInterval: 0.5)

        guard let me = HAL.processObject(pid: getpid()) else {
            log.event("probe", ["result": "unavailable", "reason": "this process has no audio process object"])
            return "unavailable"
        }
        let capture = TapCapture(name: "probe", log: log, silenceAfter: .infinity)
        try capture.buildSelfTap(object: me)
        try capture.start()
        Thread.sleep(forTimeInterval: seconds)
        capture.stop()

        let peak = capture.maxPeak
        let result = peak > heard ? "granted" : "denied"
        log.event("probe", ["result": result, "peak": Double(peak), "tone_hz": frequency, "output_rate": rate])
        return result
    }
}

extension TapCapture {
    /// A tap of exactly one process object — this one — for the probe.
    func buildSelfTap(object: AudioObjectID) throws {
        try build(shape: .global, excluding: [], micUID: nil, selfObject: object)
    }
}
