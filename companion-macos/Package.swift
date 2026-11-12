// swift-tools-version:6.0
// The capture companion (research D2, D7): captures the call and the microphone, streams them to the
// app, stores nothing. Empty until RQ1 has a verdict; RQ1's harness is spikes/rq1-capture.
import PackageDescription

let package = Package(
    name: "companion-macos",
    platforms: [.macOS("26.0")],
    products: [
        .executable(name: "pisar-companion", targets: ["pisar-companion"]),
    ],
    targets: [
        .target(name: "Companion"),
        .executableTarget(name: "pisar-companion", dependencies: ["Companion"]),
        .testTarget(name: "CompanionTests", dependencies: ["Companion"]),
    ]
)
