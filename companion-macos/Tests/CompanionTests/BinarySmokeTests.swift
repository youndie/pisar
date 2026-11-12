import Foundation
import Testing
@testable import Companion

// The executable itself over real pipes: hello and listSources ask for no permission, so this runs
// anywhere. Capture is not exercised here; it needs the system's permission (B-03, in use).

private let binary = URL(fileURLWithPath: #filePath)
    .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
    .appendingPathComponent(".build/debug/pisar-companion")

@Test(.enabled(if: FileManager.default.isExecutableFile(atPath: binary.path)))
func theBinaryAnswersHelloAndListSourcesAndExitsWhenStdinCloses() throws {
    let process = Process()
    process.executableURL = binary
    let stdin = Pipe()
    let stdout = Pipe()
    process.standardInput = stdin
    process.standardOutput = stdout
    process.standardError = FileHandle.nullDevice
    try process.run()

    stdin.fileHandleForWriting.write(try WireFrame.control(.appHello()).encoded())
    stdin.fileHandleForWriting.write(try WireFrame.control(.listSources(id: 1)).encoded())
    try stdin.fileHandleForWriting.close()
    process.waitUntilExit()

    var reader = WireReader()
    let frames = try reader.feed(stdout.fileHandleForReading.readDataToEndOfFile())
    #expect(process.terminationStatus == 0)
    #expect(frames.first == .control(.hello()))
    guard frames.count == 2, case .control(let sources) = frames[1] else {
        Issue.record("expected hello and sources, got \(frames)")
        return
    }
    #expect(sources.type == "sources")
    #expect(sources.id == 1)
    #expect(sources.sources?.first?.id == "system")
}
