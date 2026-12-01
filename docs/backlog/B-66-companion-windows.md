---
id: B-66
title: "companion-windows: WASAPI captures an application's sound or all of it, and the microphone, over protocol 0.2"
status: open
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
