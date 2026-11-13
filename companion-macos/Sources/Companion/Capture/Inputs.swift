import CoreAudio
import Foundation

/// The audio inputs the microphone channel can be taken from (protocol 0.2, `listInputs`): every device
/// with an input stream, by UID and name, the default one marked. Like the source list it needs no
/// permission: it reads the HAL's device list and opens nothing.
public func liveInputs() -> [ControlMessage.Input] {
    let defaultInput = try? HAL.defaultDevice(input: true)
    let devices = (try? HAL.objects(HAL.system, kAudioHardwarePropertyDevices)) ?? []
    return devices.compactMap { device in
        guard HAL.hasInput(device), let uid = HAL.uid(device) else { return nil }
        let name = HAL.string(device, kAudioObjectPropertyName) ?? uid
        return ControlMessage.Input(id: uid, name: name, isDefault: device == defaultInput)
    }
}
