---
id: B-68
title: "The app records through companion-windows: built with the app, found, launched"
status: done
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

## Done, 2026-12-01

- **The build.** `app/build.gradle.kts` has these tasks on Windows:
  - `configureCompanionWindows` and `buildCompanionWindows` run CMake and MSVC into
    `<Gradle home>/caches/pisar/companion-windows`. The path is short because MSBuild's file tracker
    fails in this checkout's long path (it already failed at CMake's compiler check). The build runs
    from clean when its inputs change, because that tracker missed a header once.
  - `companionWindowsResources` copies `pisar-companion.exe` into `bundle-resources/windows-x64`, and
    `prepareAppResources` depends on it on Windows.
  - `testCompanionWindows` runs `companion-tests.exe` as part of `check`.
  - `test` builds the companion first and passes its path to the JVM in `pisar.companion`.

  On macOS nothing changed.
- **`AppPaths`** looks for `pisar-companion.exe` in the resources on Windows, else under Gradle's home
  (`GRADLE_USER_HOME` if set). `SourcesTest` covers both systems.
- **`gradlew.bat :app:run`**, with `PISAR_DATA` pointing at an empty directory: `companionWindowsResources`
  and `prepareAppResources` ran, and the window opened with the bundled companion. The «Записать» button
  was not clicked by hand. The window is a Java process that computer use cannot address, and stealing
  focus with simulated keys on the owner's working machine was not an option.
- **What the button starts, run live instead.** `RealCompanionTest.a live recording through the real
  companion becomes a meeting` (`PISAR_LIVE_CAPTURE=30`) records through the app's `Recorder` and the
  real `companion-windows`, then the app's `Processor` on the installed models. The source was
  `app:powershell.exe`, playing B-67's synthetic call, and `PISAR_LIVE_EXPECT=tuesday`:
  - 1,439,274 call frames and 1,440,480 microphone frames in 30 s, one gap recorded;
  - `stored`, then `Done` with 8 segments, the call as `voice-1` and the microphone as `me`;
  - the call transcribed as «Then we move the release to Tuesday, and Maria own the refund fix.».

  The microphone's words are not printed, and the recording was deleted after.
- **One wrong turn, mine.** The first live run started the player 6 s late, so at `start` no
  `powershell.exe` was playing. `rootOf` took the lowest pid, another, silent PowerShell, and the call
  was discarded as silent (`discarded_silent`, the journal's `callPeak 0.0`). A source has to be
  playing when it is picked, which is what the sheet lists.
- **`RealCompanionTest`** (3 cases) is green on Windows against `companion-windows`. On macOS it runs
  against SwiftPM's build as before.
- **CI.** Once B-65's `windows` job is on `main`, its `gradlew.bat build` builds and tests the companion
  through `check`. That job's first run with this change is after the rebase.
