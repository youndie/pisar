// swift-tools-version:6.0
// The capture companion (research D2, D7): captures the call and the microphone, streams them to the
// app over the companion protocol, stores nothing.
import Foundation
import PackageDescription

// The companion's own Info.plist, linked into the binary's __info_plist section: the system reads the
// usage descriptions of the process that taps, and a bare binary has none (B-03, 2026-11-14).
let infoPlist = URL(fileURLWithPath: #filePath).deletingLastPathComponent().appendingPathComponent("Info.plist").path

let package = Package(
    name: "companion-macos",
    platforms: [.macOS("26.0")],
    products: [
        .executable(name: "pisar-companion", targets: ["pisar-companion"]),
    ],
    targets: [
        .target(
            name: "Companion",
            linkerSettings: [.linkedFramework("CoreAudio"), .linkedFramework("AVFoundation"), .linkedFramework("AppKit")]
        ),
        .executableTarget(
            name: "pisar-companion",
            dependencies: ["Companion"],
            linkerSettings: [.unsafeFlags(["-Xlinker", "-sectcreate", "-Xlinker", "__TEXT", "-Xlinker", "__info_plist", "-Xlinker", infoPlist])]
        ),
        .testTarget(name: "CompanionTests", dependencies: ["Companion"]),
    ],
    // Core Audio's callbacks and the stdin loop are threads, not actors; Swift 5 mode keeps the
    // sharing explicit in the code (one writer queue, one watcher per channel) instead of annotated.
    swiftLanguageModes: [.v5]
)
