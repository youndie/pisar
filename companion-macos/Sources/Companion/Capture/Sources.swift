import AppKit
import CoreAudio
import Foundation

/// One entry of the HAL's process list.
public struct AudioProcessInfo: Equatable, Sendable {
    public var object: UInt32
    public var pid: Int32
    public var bundleID: String
    public var runningOutput: Bool
    /// Whether the process is capturing from an input device now: a call application holds one for the
    /// whole call (B-76).
    public var runningInput: Bool

    public init(object: UInt32, pid: Int32, bundleID: String, runningOutput: Bool, runningInput: Bool = false) {
        self.object = object
        self.pid = pid
        self.bundleID = bundleID
        self.runningOutput = runningOutput
        self.runningInput = runningInput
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
            runningOutput: ((try? HAL.scalar(object, kAudioProcessPropertyIsRunningOutput, initial: UInt32(0))) ?? 0) != 0,
            runningInput: ((try? HAL.scalar(object, kAudioProcessPropertyIsRunningInput, initial: UInt32(0))) ?? 0) != 0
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

/// The processes holding a microphone now, pisar's own left out: this companion, the app, and the app's
/// other companions (a sheet's monitor), which share this one's parent (B-76). ScreenCaptureKit's daemon
/// is left out too: it reads as capturing input for as long as our own stream of the call's sound runs,
/// so with it counted the microphone was never free and «Созвон закончен?» never came (2026-12-16). A
/// call application takes the microphone itself, never through that daemon.
public func micHolders(_ processes: [AudioProcessInfo], excluding: Set<Int32>, parent: (Int32) -> Int32?, ourParent: Int32) -> Set<Int32> {
    Set(processes.filter {
        $0.runningInput && $0.pid > 0 && !excluding.contains($0.pid) && parent($0.pid) != ourParent &&
            !notCallHolders.contains($0.bundleID)
    }.map(\.pid))
}

/// System processes that capture input on behalf of a screen or sound recording, not of a call.
let notCallHolders: Set<String> = ["com.apple.replayd"]

/// `micHolders` over the live process list.
public func liveMicHolders() -> Set<Int32> {
    micHolders(listAudioProcesses(), excluding: [getpid(), getppid()], parent: parentOf, ourParent: getppid())
}

/// A process's parent, from the kernel; nil when it cannot be read (a process gone, or not ours to read).
func parentOf(_ pid: Int32) -> Int32? {
    var info = proc_bsdinfo()
    let size = Int32(MemoryLayout<proc_bsdinfo>.size)
    guard proc_pidinfo(pid, PROC_PIDTBSDINFO, 0, &info, size) == size else { return nil }
    return Int32(info.pbi_ppid)
}
