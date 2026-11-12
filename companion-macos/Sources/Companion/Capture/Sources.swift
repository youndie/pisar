import AppKit
import CoreAudio
import Foundation

/// One entry of the HAL's process list.
public struct AudioProcessInfo: Equatable, Sendable {
    public var object: UInt32
    public var pid: Int32
    public var bundleID: String
    public var runningOutput: Bool

    public init(object: UInt32, pid: Int32, bundleID: String, runningOutput: Bool) {
        self.object = object
        self.pid = pid
        self.bundleID = bundleID
        self.runningOutput = runningOutput
    }
}

/// What a `start` asks to capture (endpoint-companion-protocol, `start.source`).
public enum CaptureSource: Equatable, Sendable {
    /// Every process but the app's and the companion's own (research §1.6, consequence 1).
    case system
    /// One application by bundle id, its helpers included by the system (D13).
    case app(String)

    public init?(wire: String) {
        if wire == "system" {
            self = .system
        } else if wire.hasPrefix("app:"), wire.count > 4 {
            self = .app(String(wire.dropFirst(4)))
        } else {
            return nil
        }
    }

    public var wire: String {
        switch self {
        case .system: return "system"
        case .app(let id): return "app:\(id)"
        }
    }
}

/// The sources a `listSources` answers with: `system` first, then one entry per application playing
/// sound now. A helper whose bundle id extends an application's (`com.google.Chrome.helper`) counts as
/// that application; the companion and its parent, the app, are never offered.
public func groupSources(_ processes: [AudioProcessInfo], excluding: Set<Int32>, name: (String) -> String?) -> [ControlMessage.Source] {
    let playing = processes.filter { $0.runningOutput && !$0.bundleID.isEmpty && !excluding.contains($0.pid) }
    let ids = Set(playing.map(\.bundleID))
    let roots = Set(ids.map { id in ids.filter { id.hasPrefix($0 + ".") }.min(by: { $0.count < $1.count }) ?? id })
    let apps = roots.sorted().map { ControlMessage.Source(id: "app:\($0)", name: name($0) ?? $0, bundleId: $0) }
    return [ControlMessage.Source(id: "system", name: "All system sound")] + apps
}

/// The HAL's process list. Reading it asks for no permission.
public func listAudioProcesses() -> [AudioProcessInfo] {
    guard let objects = try? HAL.objects(HAL.system, kAudioHardwarePropertyProcessObjectList) else { return [] }
    return objects.map { object in
        AudioProcessInfo(
            object: object,
            pid: (try? HAL.scalar(object, kAudioProcessPropertyPID, initial: pid_t(-1))) ?? -1,
            bundleID: HAL.string(object, kAudioProcessPropertyBundleID) ?? "",
            runningOutput: ((try? HAL.scalar(object, kAudioProcessPropertyIsRunningOutput, initial: UInt32(0))) ?? 0) != 0
        )
    }
}

/// `groupSources` over the live process list, the running applications' names, this process and its
/// parent excluded.
public func liveSources() -> [ControlMessage.Source] {
    groupSources(listAudioProcesses(), excluding: [getpid(), getppid()]) { id in
        NSRunningApplication.runningApplications(withBundleIdentifier: id).first?.localizedName
    }
}
