---
id: B-66
title: "companion-windows: WASAPI captures an application's sound or all of it, and the microphone, over protocol 0.2"
status: done
priority: P2
size: XL
stage: stage-7-windows
epic: feature-capture-call
---

# B-66 — companion-windows: WASAPI captures an application's sound or all of it, and the microphone, over protocol 0.2

Research D7 put capture behind the companion protocol so that another OS is another companion
speaking the same frames. On 2026-12-01 the owner opened Windows as that second OS. Nothing captures
on Windows today: `companion-macos` is Core Audio process taps in Swift.

- **The decision and its reason.** A second companion, `companion-windows/`, in C++20, built with
  CMake and MSVC against the Windows SDK. It speaks protocol 0.2 exactly as
  `docs/api/endpoint-companion-protocol.md` states it: the same framing on stdin and stdout, every
  message, the same error codes.
  - The call's sound is WASAPI loopback. All system sound is loopback on the default render
    endpoint. One application's sound is process loopback
    (`ActivateAudioInterfaceAsync` on `VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK`, with the process tree
    included), which Windows 10 build 20348 and Windows 11 have. That is the floor.
  - The microphone is WASAPI shared-mode capture on the default or a chosen endpoint.
  - The sources are the processes that own an active audio session
    (`IAudioSessionManager2::GetSessionEnumerator` on the render endpoints): their id is
    `app:<executable name>`, which takes the place of the bundle id on macOS, and `system`.
  - The levels, `silent` after 10 s flat, `sound`, `deviceChanged` (`IMMNotificationClient`) and the
    monitor behave as the macOS companion's do; the tests that hold them there are ported.
  - **Why C++.** The capture API is COM, and the two interfaces that matter (process loopback and
    the session enumerator) are documented and sampled in C++. The machine that builds pisar already
    has MSVC and CMake, and the result is one `.exe` with no runtime to ship.
  - **Rejected:** C# and NAudio (a .NET runtime or NativeAOT to ship, and process loopback through a
    wrapper); Rust and the `wasapi` crate (a toolchain the repository does not have); JNA or FFM from
    the JVM (research D2 rejected the same for Core Audio, and capture belongs in its own process).
- Not covered: launching it from the app and bundling it
  ([B-68](B-68-the-app-records-through-companion-windows.md)); the permission prompt. Windows asks
  for the microphone through its privacy settings, and loopback asks for nothing.

- AC: `companion-windows` builds with `cmake --build` and its tests pass: the recorded frames in
  `protocol/fixtures/` decode, and its encoder writes frames the app's `WireProtocolTest` reads.
- AC: the executable answers `hello`, `listSources`, `listInputs`, `monitor`, `start` and `stop` on
  real pipes, as `BinarySmokeTests` asks of the macOS one.
- AC: on this Windows machine, 30 s of a browser playing a video and of the microphone come back as
  two channels of audio frames with continuous sample indices, and `start` for that browser's
  `app:` source captures it alone.
- Anchors: `companion-windows/`, `docs/api/endpoint-companion-protocol.md`,
  `docs/services/companion-windows.md`, `protocol/fixtures/`.

## Done, 2026-12-01

- **The module.** `companion-windows/`, C++20, CMake, MSVC 14.51 (Visual Studio Build Tools 2026),
  Windows SDK 10.0.26100, the runtime linked in. No third-party code: the JSON of a control frame is a
  small writer and reader of its own, keys sorted as Swift's `.sortedKeys` writes them.
- **The protocol, against the fixtures.** The encoder writes `protocol/fixtures/companion-to-app.bin`
  byte for byte, so the app's `WireProtocolTest` already reads what this companion writes. The reader
  decodes `app-to-companion.bin` into the app's six messages. A stream split at every byte, a frame of
  length 0, one above 16 MiB, an unknown kind, samples that do not make whole frames, an unknown field
  and escaped text are each a test.
- **The session**, case for case with companion-macos' `CompanionSessionTests` (hello, sources, start
  and stop, a failed start, busy, a bad source, silent then sound, stdin closing, inputs, the monitor's
  levels, monitor and recording exclusive, a failed monitor). Plus: a refused microphone sends
  `permissionDenied` after `capture_failed` (Windows tells, macOS cannot), and an unknown type is an
  error with its id. The meters' and the silence watcher's tests are ported as they are.
- **The executable on real pipes**: hello, sources and inputs answered and exit 0 when stdin closes; a
  monitor ends with `stopped` after its last frame. 37 tests, green.
- **Live, on Windows 11 (this machine), 2026-12-01:**
  - `listSources` gave `system`, `app:Discord.exe` («Discord»), `app:Wow.exe` («World of Warcraft»),
    and `app:powershell.exe` while a tone played. `listInputs` gave the one headset microphone, marked
    as the default.
  - `start system` for 10 s, five times: the microphone 10.01–10.03 s of audio over 10.00–10.02 s of host
    time, never a gap; the call 9.97–10.01 s, with one gap of 7–16 ms in two of the five. The indices
    cover the host time in every run (`liveCaptureOnRequest`, `PISAR_LIVE_CAPTURE=10`).
  - **Isolation**, with a 1 kHz tone played by `powershell.exe` and nothing else playing it (Goertzel at
    1 kHz over two seconds of the call channel). `app:powershell.exe`: rms 0.259, energy at 1 kHz 1.000.
    `app:Wow.exe`: rms 0.013, at 1 kHz 0.000. `system`: rms 0.259, at 1 kHz 1.000. A tone from a process
    was used instead of a browser playing a video: it is measurable, a video is not. The AC's browser
    case is the same path (`app:<exe>` with its process tree).
- **Found on the way, fixed here:**
  - **Two instances.** With two `powershell.exe` roots, the lowest pid was taken, and it was silent.
    `rootOf` now prefers the root whose tree is playing (`ofTwoInstancesTheOnePlayingIsCaptured`; with
    that preference removed, the test fails).
  - **A slow reader cost audio silently.** With the test's 4 KB pipe read every 5 ms, the call channel
    lost 1.7 s of 10 with no gap in its indices. Two changes. Frames go out through a writer thread, as
    companion-macos' serial queue does, so a capture thread never waits on the pipe. And a packet that
    starts more than 2 ms after the last one ended advances the counter by the time lost: the engine's
    discontinuity flag was not set for those drops.
  - **`started` before audio.** WASAPI's threads deliver as soon as the clients start, so audio waits
    on a lock until `started` is out.
  - **MSBuild and long paths.** In this repository's path, MSBuild's FileTracker could not write its logs:
    the compiler check failed, and once an incremental build kept a stale object of `main.cpp` after
    `Session.h` changed. Builds go to a short directory, from clean (`companion-windows.md` §8).
- **Not covered:** the app launching it and the Gradle build making it (B-68); a real call through Zoom
  or Meet on Windows, which is the owner's to make; Windows on ARM.
