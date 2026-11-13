import Companion
import Foundation

// The companion process (endpoint-companion-protocol): frames from the app on stdin, frames to the app
// on stdout, its log on stderr. It exits when stdin closes — the app is gone.

let out = FileHandle.standardOutput
let writer = DispatchQueue(label: "pisar.companion.stdout")
func log(_ text: String) { FileHandle.standardError.write(Data((text + "\n").utf8)) }

let session = CompanionSession(sources: liveSources, inputs: liveInputs, backend: CoreAudioCapture()) { frame in
    writer.async {
        do { out.write(try frame.encoded()) } catch { log("could not encode \(frame): \(error)") }
    }
}

var reader = WireReader()
log("pisar-companion protocol \(ProtocolVersion.current)")
while true {
    let data = FileHandle.standardInput.availableData
    if data.isEmpty { break }
    do {
        for frame in try reader.feed(data) { session.handle(frame) }
    } catch {
        log("broken stream from the app: \(error)")
        break
    }
}
session.shutdown()
writer.sync {}
exit(0)
