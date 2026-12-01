---
id: B-68
title: "The app records through companion-windows: built with the app, found, launched"
status: open
priority: P2
size: M
stage: stage-7-windows
epic: feature-capture-call
blocked_by: [B-60, B-66]
---

# B-68 — The app records through companion-windows: built with the app, found, launched

Once `companion-windows` exists ([B-66](B-66-companion-windows.md)), the app still looks for
`pisar-companion` built by SwiftPM (`AppPaths`: the bundle's resources, else
`companion-macos/.build/debug/pisar-companion`), and the Gradle build makes and bundles only the Swift
one.

- **The decision and its reason.** The app's build builds the companion of the OS it runs on: on
  Windows a `buildCompanion` that runs CMake and copies `pisar-companion.exe` into the bundle's
  resources (`bundle-resources/windows`), as the macOS one does with SwiftPM. `AppPaths` looks for
  the executable under its OS's name: `pisar-companion.exe` on Windows, in the resources, else in
  `companion-windows`' build directory. The recorder, the sources, the microphones and their tests
  speak to whichever companion that is: the protocol is the same, so nothing above `AppPaths`
  changes.
  - `RealCompanionTest` runs against the companion of the OS the tests run on.
  - The `windows` CI job ([B-65](B-65-ci-on-windows.md)) builds and tests the companion too.
- AC: on Windows, `gradlew.bat :app:run` with no environment set records 30 s of a browser playing a
  video, from the window: the meeting appears in the library with two channels, and its transcript
  with it once B-67 is done.
- AC: `RealCompanionTest` is green on Windows against `companion-windows` and on macOS against
  `companion-macos`.
- Anchors: `app/build.gradle.kts`, `app/src/main/kotlin/io/github/youndie/pisar/app/AppPaths.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RealCompanionTest.kt`,
  `.github/workflows/build.yaml`, `docs/services/app.md`.
