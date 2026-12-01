---
id: B-67
title: "The pipeline runs on Windows: sherpa-onnx's win-x64 library, and the data under %LOCALAPPDATA%"
status: open
priority: P2
size: M
stage: stage-7-windows
epic: feature-transcribe
blocked_by: [B-61]
---

# B-67 — The pipeline runs on Windows: sherpa-onnx's win-x64 library, and the data under %LOCALAPPDATA%

On Windows the app has nothing to transcribe with. `pipeline/build.gradle.kts` puts one native jar of
sherpa-onnx 2.0.1 on the classpath, `sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar`, so the recognizer
cannot load its library there. And the app keeps its data in `~/Library/Application Support/pisar`
(`AppPaths.kt`, `Transcribe.kt`), which on Windows is a `Library` folder made in the user's profile.

- **The decision and its reason.**
  - The pipeline takes the native jar of the OS and architecture it is built on:
    `osx-aarch64`, or `win-x64` from the same release. Release v2.0.1 publishes it, 8,157,016 bytes,
    sha256 `536f1c09025996a780b22f972b2e56e0e8b2064e1ceb534456ea7eba0a6ae4cd`, as GitHub's API
    states the asset. It is the same `PinnedJar` task with its own URL and digest. One build carries
    one OS's library, as a jpackage bundle is one OS's anyway.
  - The data directory is the platform's per-user application data: `~/Library/Application
    Support/pisar` on macOS as now, `%LOCALAPPDATA%\pisar` on Windows. Local and not roaming,
    because the models and the audio are gigabytes that must not sync with a domain profile.
    `PISAR_DATA` and `PISAR_MODELS` still override both.
  - **Rejected:** `%APPDATA%` (roaming), for the reason above; `~/.pisar` (no platform's convention).
- Not covered: Windows on ARM (`win-arm64` exists in the release; nothing here tests it).

- AC: on Windows, `gradlew.bat :pipeline:transcribe -Precording=<dir>` transcribes a recording made on
  the Mac, with speakers, and prints its timing; the pull request says how long an hour takes here.
- AC: on Windows the app's data, models included, lands in `%LOCALAPPDATA%\pisar`, and Settings shows
  that path.
- AC: on macOS nothing moves: the same directory and the same native jar as before.
- Anchors: `pipeline/build.gradle.kts`, `app/src/main/kotlin/io/github/youndie/pisar/app/AppPaths.kt`,
  `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Transcribe.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsData.kt`.
