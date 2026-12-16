import Companion
import Foundation

// The companion process (endpoint-companion-protocol): frames from the app on stdin, frames to the app
// on stdout, its log on stderr. It exits when stdin closes — the app is gone.

let out = FileHandle.standardOutput
let writer = DispatchQueue(label: "pisar.companion.stdout")
func log(_ text: String) { FileHandle.standardError.write(Data((text + "\n").utf8)) }

let session = CompanionSession(sources: liveSources, inputs: liveInputs, backend: CoreAudioCapture(), micHolders: liveMicHolders,
                               permissions: SystemPermissions()) { frame in
    writer.async {
        do { out.write(try frame.encoded()) } catch { log("could not encode \(frame): \(error)") }
    }
}

log("pisar-companion protocol \(ProtocolVersion.current)")
// The app's frames are read on a thread of their own, because the main thread has to run its run loop:
// Core Audio starts a process tap's aggregate through notifications it delivers there, and with the main
// thread blocked in a read the tap never ran — alive, not running, no IO callback (B-03, 2026-11-14).
Thread.detachNewThread {
    var reader = WireReader()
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
}
// Who holds a microphone, once a second; the session looks only while it records (B-76).
let watch = DispatchSource.makeTimerSource(queue: DispatchQueue(label: "pisar.companion.microphones"))
watch.schedule(deadline: .now() + 1, repeating: 1)
watch.setEventHandler { session.watchMicrophones(nowNanos: DispatchTime.now().uptimeNanoseconds) }
watch.resume()
RunLoop.main.run()
