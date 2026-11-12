// swift-tools-version:5.10
// RQ1's harness (B-03): not product code. It answers the research question and is replaced by
// companion-macos once RQ1 has a verdict.
import PackageDescription

let package = Package(
    name: "pisar-rq1",
    platforms: [.macOS("26.0")],
    targets: [
        .executableTarget(
            name: "pisar-rq1",
            path: "Sources/pisar-rq1",
            linkerSettings: [
                .linkedFramework("CoreAudio"),
                .linkedFramework("AVFoundation"),
            ]
        ),
    ]
)
