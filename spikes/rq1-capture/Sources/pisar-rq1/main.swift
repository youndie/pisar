import CoreAudio
import Foundation

// pisar-rq1 — RQ1's capture harness (B-03). Usage:
//
//   pisar-rq1 sources [--out DIR]
//   pisar-rq1 probe   --out DIR
//   pisar-rq1 record  --out DIR --seconds N [--tap global|app:<bundle id>[+…]]… [--mic aggregate|separate|none]
//                     [--silence-after S] [--no-audio]
//
// Run it from the signed bundle through `run.sh`, so that macOS holds the bundle — not the
// terminal — responsible for the audio-capture and microphone permissions (lead L3). Launched that
// way it has no terminal: every result goes to the --out directory.

struct Options {
    var command = ""
    var out: URL?
    var seconds = 30.0
    var taps: [TapShape] = []
    var mic = "aggregate"
    var silenceAfter = 10.0
    var keepAudio = true

    static func parse(_ args: [String]) throws -> Options {
        var options = Options()
        var rest = args.makeIterator()
        options.command = rest.next() ?? ""
        while let arg = rest.next() {
            func value() throws -> String {
                guard let v = rest.next() else { throw Usage("\(arg) needs a value") }
                return v
            }
            switch arg {
            case "--out": options.out = URL(fileURLWithPath: try value(), isDirectory: true)
            case "--seconds": options.seconds = Double(try value()) ?? options.seconds
            case "--tap":
                let text = try value()
                guard let shape = TapShape.parse(text) else { throw Usage("unknown tap shape \(text)") }
                options.taps.append(shape)
            case "--mic": options.mic = try value()
            case "--silence-after": options.silenceAfter = Double(try value()) ?? options.silenceAfter
            case "--no-audio": options.keepAudio = false
            default: throw Usage("unknown argument \(arg)")
            }
        }
        if options.taps.isEmpty { options.taps = [.global] }
        return options
    }
}

struct Usage: Error, CustomStringConvertible { let description: String; init(_ d: String) { description = d } }

/// This process and every process object that names this bundle: what a global tap leaves out.
/// A process that plays nothing has no object, so the list is read after the HAL has seen us.
func ownProcessObjects() -> [AudioObjectID] {
    var own: [AudioObjectID] = []
    if let me = HAL.processObject(pid: getpid()) { own.append(me) }
    if let bundle = Bundle.main.bundleIdentifier, let all = try? audioProcesses() {
        own += all.filter { $0.bundleID == bundle || $0.bundleID.hasPrefix(bundle + ".") }.map { AudioObjectID($0.object) }
    }
    return Array(Set(own))
}

func describeEnvironment(_ log: RunLog, _ options: Options) {
    let version = ProcessInfo.processInfo.operatingSystemVersion
    log.setMeta("command", CommandLine.arguments.dropFirst().joined(separator: " "))
    log.setMeta("os", "\(version.majorVersion).\(version.minorVersion).\(version.patchVersion)")
    log.setMeta("bundle", Bundle.main.bundleIdentifier ?? "(none — not run from the bundle)")
    log.setMeta("silence_after_s", options.silenceAfter)
    for (key, input) in [("default_output", false), ("default_input", true)] {
        if let device = try? HAL.defaultDevice(input: input) {
            log.setMeta(key, ["name": HAL.name(device) ?? "?", "uid": HAL.uid(device) ?? "?", "rate": HAL.nominalRate(device)])
        }
    }
    if let processes = try? audioProcesses(),
       let data = try? JSONEncoder().encode(processes),
       let list = try? JSONSerialization.jsonObject(with: data) {
        log.setMeta("processes_at_start", list)
    }
}

func record(_ options: Options, _ log: RunLog) throws {
    let micUID: String?
    if options.mic == "aggregate" {
        micUID = HAL.uid(try HAL.defaultDevice(input: true))
    } else {
        micUID = nil
    }
    var captures: [TapCapture] = []
    var microphone: SeparateMicrophone?
    defer {
        captures.forEach { $0.stop() }
        microphone?.stop()
    }
    let own = ownProcessObjects()
    for (index, shape) in options.taps.enumerated() {
        let capture = TapCapture(name: "t\(index)", log: log, silenceAfter: options.silenceAfter)
        // The microphone joins the first aggregate only: one microphone, one clock.
        try capture.build(shape: shape, excluding: own, micUID: index == 0 ? micUID : nil)
        captures.append(capture)
    }
    if options.mic == "separate" {
        microphone = SeparateMicrophone(log: log)
        try microphone?.start()
    }
    log.event("record_started", ["seconds": options.seconds, "taps": options.taps.map(\.description), "mic": options.mic])
    try captures.forEach { try $0.start() }

    let stopAt = Date().addingTimeInterval(options.seconds)
    signal(SIGINT, SIG_IGN)
    let interrupt = DispatchSource.makeSignalSource(signal: SIGINT, queue: .main)
    var interrupted = false
    interrupt.setEventHandler { interrupted = true }
    interrupt.resume()
    while Date() < stopAt, !interrupted {
        RunLoop.main.run(until: Date().addingTimeInterval(0.25))
    }
    log.event("record_stopped", ["interrupted": interrupted])
}

func main() -> Int32 {
    let options: Options
    do {
        options = try Options.parse(Array(CommandLine.arguments.dropFirst()))
    } catch {
        FileHandle.standardError.write(Data("\(error)\n".utf8))
        return 64
    }

    if options.command == "sources", options.out == nil {
        do {
            let data = try JSONEncoder.pretty.encode(try audioProcesses())
            FileHandle.standardOutput.write(data)
            FileHandle.standardOutput.write(Data("\n".utf8))
            return 0
        } catch {
            FileHandle.standardError.write(Data("\(error)\n".utf8))
            return 1
        }
    }

    guard let out = options.out else {
        FileHandle.standardError.write(Data("--out DIR is required for \(options.command)\n".utf8))
        return 64
    }
    let log: RunLog
    do {
        log = try RunLog(directory: out, keepAudio: options.keepAudio)
    } catch {
        FileHandle.standardError.write(Data("cannot write \(out.path): \(error)\n".utf8))
        return 73
    }
    defer { log.close() }
    describeEnvironment(log, options)

    do {
        switch options.command {
        case "sources":
            log.event("sources", ["count": (try? audioProcesses().count) ?? 0])
        case "probe":
            _ = try PermissionProbe.run(log: log)
        case "record":
            try record(options, log)
        default:
            throw Usage("unknown command \(options.command)")
        }
        return 0
    } catch {
        log.event("error", ["message": "\(error)"])
        FileHandle.standardError.write(Data("\(error)\n".utf8))
        return 1
    }
}

extension JSONEncoder {
    static var pretty: JSONEncoder {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return encoder
    }
}

exit(main())
