---
id: B-67
title: "The pipeline runs on Windows: sherpa-onnx's win-x64 library, and the data under %LOCALAPPDATA%"
status: done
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

## Done, 2026-12-01

- **The runtime.** `pipeline/build.gradle.kts` pins the native jar by the OS the build runs on:
  `sherpa-onnx-native-lib-win-x64-2.0.1.jar` (sha256 `536f1c09…ae4cd`, the release's own) on Windows,
  `osx-aarch64` as before elsewhere. Gradle fetched and checked it on Windows 11.
- **The data directory.** `defaultDataDirectory(os, env, home)` in `pipeline`: `%LOCALAPPDATA%\pisar`
  on Windows (`~/AppData/Local/pisar` when the variable is missing), `~/Library/Application
  Support/pisar` on macOS. `AppPaths` and `transcribe` both use it; `PISAR_DATA` and `PISAR_MODELS`
  still win. `SourcesTest` states both systems' defaults. Mutation: with the Windows branch off, the
  Windows assertions fail.
- **Transcribed on Windows.** No recording from the Mac was at hand, so the recording was made here: two
  Windows voices (SAPI's David and Zira) taking turns on `call.wav`, a third phrase on `mic.wav`, 33.9 s.
  The models were installed through `ModelStore` from the manifest (Parakeet in 60 s).
  `gradlew :pipeline:transcribe` gave `audio_s 33.9, speech_s 24.5, wall_s 5.1, rtf 0.150, load_s 3.1`:
  an hour of call takes about 9 minutes on this machine, against 4–5 on the M1 (research §1.2).
  The text came back almost word for word ("refund" for "refunds"), and the microphone's phrase was `me`.
- **Not shown: two voices.** Diarization ran (3.4 s) but put both synthetic voices in one, also with
  `--merge 0`. Two SAPI voices are no measure of diarization, and RQ4 (B-06) measures it on real calls;
  whether the Windows runtime separates real voices as the Mac's does is still open.
- **The real-model tests on Windows, with `PISAR_MODELS` set:** `ParakeetTest` 2 of 2 (5.2 s),
  `RealEnginesTest` green (a recording through `Processor` into the store). `WeSpeakerTest` returned
  early without the AMI meeting, so it says nothing here.
- **In the app.** `gradlew.bat :app:run` with no `PISAR_DATA` opened the window and created
  `%LOCALAPPDATA%\pisar\pisar.db`. Settings shows `homeRelative(paths.data)`, which is
  `~\AppData\Local\pisar` there; that screen was not opened by hand.
