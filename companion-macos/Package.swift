// swift-tools-version:6.0
// The capture companion (research D2, D7): captures the call and the microphone, streams them to the
// app over the companion protocol, stores nothing.
import PackageDescription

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
        .executableTarget(name: "pisar-companion", dependencies: ["Companion"]),
        .testTarget(name: "CompanionTests", dependencies: ["Companion"]),
    ],
    // Core Audio's callbacks and the stdin loop are threads, not actors; Swift 5 mode keeps the
    // sharing explicit in the code (one writer queue, one watcher per channel) instead of annotated.
    swiftLanguageModes: [.v5]
)
