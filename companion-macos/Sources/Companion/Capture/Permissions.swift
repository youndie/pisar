import AVFoundation
import CoreGraphics
import Foundation
import ScreenCaptureKit

/// What the system allows the app that started this companion (protocol 0.4, B-49). TCC answers for the
/// responsible process, the app, which is what its prompts name.
public protocol Permissions: AnyObject {
    func status() -> ControlMessage.Grants
    /// [permission] is `microphone` or `systemAudio`; [answer] gets the status of both once the system has
    /// answered, which, when it asks the person, is when they have.
    func request(_ permission: String, answer: @escaping (ControlMessage.Grants) -> Void)
}

/// A companion with nothing to ask: everything is reported undetermined, and a request answers at once.
public final class NoPermissions: Permissions {
    public init() {}
    public func status() -> ControlMessage.Grants { ControlMessage.Grants(microphone: "undetermined", systemAudio: "undetermined") }
    public func request(_ permission: String, answer: @escaping (ControlMessage.Grants) -> Void) { answer(status()) }
}

/// The system's answers through its public API.
///
/// - The microphone: `AVCaptureDevice.authorizationStatus(for: .audio)`, and `requestAccess`, which shows the
///   system's prompt once.
/// - The system's audio, which ScreenCaptureKit captures under the screen-recording permission (B-03):
///   `CGPreflightScreenCaptureAccess` says only whether it is granted, so not granted is `undetermined`
///   until a request in this process was refused. The request is what the recording itself does first,
///   asking ScreenCaptureKit for the shareable content: that is the call that showed the prompt
///   «запись экрана и системного звука» on 2026-12-16 (B-31), and it fails when access is refused.
public final class SystemPermissions: Permissions {
    private let lock = NSLock()
    private var systemAudioRefused = false

    public init() {}

    public func status() -> ControlMessage.Grants {
        lock.lock()
        let refused = systemAudioRefused
        lock.unlock()
        let systemAudio = CGPreflightScreenCaptureAccess() ? "granted" : refused ? "denied" : "undetermined"
        return ControlMessage.Grants(microphone: Self.microphone(), systemAudio: systemAudio)
    }

    public func request(_ permission: String, answer: @escaping (ControlMessage.Grants) -> Void) {
        switch permission {
        case "microphone":
            AVCaptureDevice.requestAccess(for: .audio) { [self] _ in answer(status()) }
        default:
            Task { [self] in
                do {
                    _ = try await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: false)
                } catch {
                    lock.lock()
                    systemAudioRefused = true
                    lock.unlock()
                }
                answer(status())
            }
        }
    }

    static func microphone() -> String {
        switch AVCaptureDevice.authorizationStatus(for: .audio) {
        case .authorized: "granted"
        case .denied, .restricted: "denied"
        default: "undetermined"
        }
    }
}
