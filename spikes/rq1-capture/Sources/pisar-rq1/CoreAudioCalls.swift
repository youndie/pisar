import CoreAudio
import Foundation

/// Thin wrappers over the HAL property calls the harness needs. Every failure carries the call's
/// name and the status as a four-character code, because a silent capture is the failure RQ1
/// exists to tell apart from a real error.
enum HAL {
    struct Failure: Error, CustomStringConvertible {
        let call: String
        let status: OSStatus
        var description: String { "\(call) failed: \(status) (\(HAL.fourCC(status)))" }
    }

    static let system = AudioObjectID(kAudioObjectSystemObject)

    static func address(
        _ selector: AudioObjectPropertySelector,
        _ scope: AudioObjectPropertyScope = kAudioObjectPropertyScopeGlobal
    ) -> AudioObjectPropertyAddress {
        AudioObjectPropertyAddress(mSelector: selector, mScope: scope, mElement: kAudioObjectPropertyElementMain)
    }

    static func check(_ status: OSStatus, _ call: String) throws {
        if status != noErr { throw Failure(call: call, status: status) }
    }

    static func fourCC(_ status: OSStatus) -> String {
        let value = UInt32(bitPattern: status)
        let bytes = [24, 16, 8, 0].map { UInt8((value >> UInt32($0)) & 0xFF) }
        if bytes.allSatisfy({ $0 >= 32 && $0 < 127 }), let text = String(bytes: bytes, encoding: .ascii) {
            return text
        }
        return String(status)
    }

    static func scalar<T>(
        _ object: AudioObjectID,
        _ selector: AudioObjectPropertySelector,
        _ scope: AudioObjectPropertyScope = kAudioObjectPropertyScopeGlobal,
        initial: T
    ) throws -> T {
        var address = address(selector, scope)
        var value = initial
        var size = UInt32(MemoryLayout<T>.size)
        try check(AudioObjectGetPropertyData(object, &address, 0, nil, &size, &value),
                  "AudioObjectGetPropertyData(\(fourCC(OSStatus(bitPattern: selector))))")
        return value
    }

    static func objects(_ object: AudioObjectID, _ selector: AudioObjectPropertySelector) throws -> [AudioObjectID] {
        var address = address(selector)
        var size: UInt32 = 0
        try check(AudioObjectGetPropertyDataSize(object, &address, 0, nil, &size), "AudioObjectGetPropertyDataSize")
        var ids = [AudioObjectID](repeating: 0, count: Int(size) / MemoryLayout<AudioObjectID>.size)
        try check(AudioObjectGetPropertyData(object, &address, 0, nil, &size, &ids), "AudioObjectGetPropertyData(list)")
        return ids
    }

    static func string(_ object: AudioObjectID, _ selector: AudioObjectPropertySelector) -> String? {
        var address = address(selector)
        var size = UInt32(MemoryLayout<Unmanaged<CFString>?>.size)
        var value: Unmanaged<CFString>?
        let status = withUnsafeMutablePointer(to: &value) {
            AudioObjectGetPropertyData(object, &address, 0, nil, &size, $0)
        }
        guard status == noErr, let value else { return nil }
        return value.takeRetainedValue() as String
    }

    /// The process object of a pid, or nil. A process that plays nothing may have none at all.
    static func processObject(pid: pid_t) -> AudioObjectID? {
        var address = address(kAudioHardwarePropertyTranslatePIDToProcessObject)
        var pid = pid
        var object = AudioObjectID(kAudioObjectUnknown)
        var size = UInt32(MemoryLayout<AudioObjectID>.size)
        let status = AudioObjectGetPropertyData(system, &address, UInt32(MemoryLayout<pid_t>.size), &pid, &size, &object)
        return status == noErr && object != kAudioObjectUnknown ? object : nil
    }

    static func defaultDevice(input: Bool) throws -> AudioObjectID {
        try scalar(system, input ? kAudioHardwarePropertyDefaultInputDevice : kAudioHardwarePropertyDefaultOutputDevice,
                   initial: AudioObjectID(kAudioObjectUnknown))
    }

    static func uid(_ device: AudioObjectID) -> String? { string(device, kAudioDevicePropertyDeviceUID) }
    static func name(_ device: AudioObjectID) -> String? { string(device, kAudioObjectPropertyName) }

    static func nanos(_ hostTime: UInt64) -> UInt64 { AudioConvertHostTimeToNanos(hostTime) }
    static func nowNanos() -> UInt64 { AudioConvertHostTimeToNanos(AudioGetCurrentHostTime()) }

    /// Channels per input buffer of a device, in the order the IO block receives them.
    static func inputLayout(_ device: AudioObjectID) -> [Int] {
        var address = address(kAudioDevicePropertyStreamConfiguration, kAudioObjectPropertyScopeInput)
        var size: UInt32 = 0
        guard AudioObjectGetPropertyDataSize(device, &address, 0, nil, &size) == noErr, size > 0 else { return [] }
        let raw = UnsafeMutableRawPointer.allocate(byteCount: Int(size), alignment: 16)
        defer { raw.deallocate() }
        guard AudioObjectGetPropertyData(device, &address, 0, nil, &size, raw) == noErr else { return [] }
        let list = UnsafeMutableAudioBufferListPointer(raw.assumingMemoryBound(to: AudioBufferList.self))
        return list.map { Int($0.mNumberChannels) }
    }

    static func nominalRate(_ device: AudioObjectID) -> Double {
        (try? scalar(device, kAudioDevicePropertyNominalSampleRate, initial: Float64(0))) ?? 0
    }
}

/// One entry of the HAL's process list: what `list sources` would offer.
struct AudioProcess: Codable {
    let object: UInt32
    let pid: Int32
    let bundleID: String
    let runningOutput: Bool
    let runningInput: Bool
}

func audioProcesses() throws -> [AudioProcess] {
    try HAL.objects(HAL.system, kAudioHardwarePropertyProcessObjectList).map { object in
        let pid = (try? HAL.scalar(object, kAudioProcessPropertyPID, initial: pid_t(-1))) ?? -1
        let output = (try? HAL.scalar(object, kAudioProcessPropertyIsRunningOutput, initial: UInt32(0))) ?? 0
        let input = (try? HAL.scalar(object, kAudioProcessPropertyIsRunningInput, initial: UInt32(0))) ?? 0
        return AudioProcess(
            object: object,
            pid: pid,
            bundleID: HAL.string(object, kAudioProcessPropertyBundleID) ?? "",
            runningOutput: output != 0,
            runningInput: input != 0
        )
    }
}
