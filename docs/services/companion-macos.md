---
id: companion-macos
title: companion-macos
type: service
module: companion-macos
tech_stack: [Swift, ScreenCaptureKit, Core Audio]
owner: unassigned
depends_on: []
publishes: []
---

# companion-macos

## 1. Responsibility

A Swift process the app starts to capture the call's audio and the microphone and stream both to the
app, with events. It exists because the capture API is Objective-C and Swift (research D2).

It deliberately does **not**: store anything; transcribe; decide when to record; talk to anything but
the app that started it; touch the network.

**What exists:** the companion protocol ([B-12](../backlog/B-12-companion-protocol.md)) and capture
behind it ([B-13](../backlog/B-13-companion-capture.md)): the source list, the call through ScreenCaptureKit (a Core Audio tap until B-03 showed it dead on macOS 27)
and the microphone through AVAudioEngine, the `silent` and `sound` events, and the executable that runs
the session on stdin and stdout; and for the setup sheet the input list and a monitor of one microphone
that reports its `level` and sends no audio ([B-35](../backlog/B-35-the-panel-shows-and-edits.md),
protocol 0.2); and what the system allows the app, the microphone and the screen and system audio recording
that ScreenCaptureKit needs, with a request for each that shows the system's prompt (protocol 0.4,
[B-49](../backlog/B-49-onboarding.md)). **Not yet observed:** capture on a real call. It needs the audio-capture
and microphone permissions, which only the owner grants; it is measured in use as RQ1 (B-03, research
D17).

## 2. API contracts

* **Contract:** [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) — stdin and stdout
  of this process, length-prefixed frames.
* **Auth tiers:** none; it is a child process of the app.

## 2a. Code anchors

| File | What is there |
|---|---|
| `companion-macos/Package.swift` | the package: library `Companion`, executable `pisar-companion`, tests |
| `companion-macos/Sources/Companion/Protocol/` | frames, control messages, audio frames, the reader |
| `companion-macos/Sources/Companion/Session/CompanionSession.swift` | answers each message, forwards audio, turns flat levels into `silent` and `sound`; one capture at a time, a recording or a monitor |
| `companion-macos/Sources/Companion/Capture/CoreAudioCapture.swift` | the tap and its aggregate device, and the microphone |
| `companion-macos/Sources/Companion/Capture/Sources.swift` | the HAL's process list grouped into sources; helpers fold into their application |
| `companion-macos/Sources/Companion/Capture/SilenceWatcher.swift` | 10 s under the floor is `silent`; a level again is `sound` |
| `companion-macos/Sources/Companion/Capture/Inputs.swift` | every device with an input stream, by UID and name, the default marked |
| `companion-macos/Sources/Companion/Capture/Permissions.swift` | the permissions: `AVCaptureDevice` for the microphone, `CGPreflightScreenCaptureAccess` for the system's audio, and their requests |
| `companion-macos/Sources/Companion/Capture/LevelMeter.swift` | the monitor's `level`: the highest peak of every 100 ms of host time |
| `companion-macos/Sources/pisar-companion/main.swift` | the process: stdin in, stdout out, exit when stdin closes |
| `companion-macos/Sources/Companion/ProtocolVersion.swift` | the handshake's version |
| `companion-macos/Tests/CompanionTests/WireProtocolTests.swift` | writes `protocol/fixtures/companion-to-app.bin`, reads the app's |
| `spikes/rq1-capture/` | RQ1's capture harness, which B-13 turns into this module's capture |

## 3. How it is built

`swift build && swift test` from the package, or `make build` at the root with the Gradle modules.

What the research fixed and B-13 keeps: the tap is of every process but the app's own — this process
and its parent, the JVM — or of one application by bundle id with process restore on (research §1.6,
D13); and a denied capture is detected by its silence, never by an error, because there is none (§1.6,
consequence 3).

**The microphone is on a clock of its own** — AVAudioEngine, not a sub-device of the tap's aggregate.
Research §1.1, consequence 4 hoped one aggregate would give one clock, but which of its input buffers is
the microphone is not documented and RQ1 has not seen it; every frame carries its own sample index and
host time, so the app lines the channels up by host time either way. If RQ1 shows the aggregate's order,
this is where it changes.

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| System | ScreenCaptureKit and Core Audio, macOS 26.0 or later (D13) | the call's audio through ScreenCaptureKit since 2026-11-14; process taps from B-13 until then |
| Permission | audio capture (`NSAudioCaptureUsageDescription` in the bundle) | the tap — from B-13 |
| Permission | microphone | the second channel — from B-13 |

## 5. Infrastructure and deploy

Ships inside the app's bundle ([B-30](../backlog/B-30-signed-notarized-build.md)): `:app:buildCompanion`
builds it with `swift build -c release`, it sits in the bundle's resources, and `:app:signCompanion`
signs it with the hardened runtime and `app/macos/companion-entitlements.plist` when the owner's
identity is given; `make app` signs it the same way with an `Apple Development` identity. The app runs it from a copy in its data directory, because the bundle's file loses
its executable bit ([app §8](app.md)).

## 8. Quirks

* **The process list asks for no permission; capture does.** `listSources` works on any Mac, which the
  binary's smoke test relies on; `start` raises the system's prompts the first time.

* **The call is captured through ScreenCaptureKit, not a process tap** (since 2026-11-14,
  `CoreAudioCapture.swift` keeps its name). On the owner's Mac (macOS 27.0.1) a tap's aggregate never
  ran — created, started with noErr, never running, no IO callback — with the audio-capture grant given
  to pisar.app, in every variant probed and after `coreaudiod` was restarted (B-03, research §1.1
  consequence 5). The capture now takes all the display's audio but the companion's and the app's, or
  the applications a source names (a helper's source takes its application, `belongs`), 48 kHz stereo,
  with a 2 × 2 video once a second because no stream runs without one. It asks for screen recording.
  `LiveCallCaptureTests` checks it against the real system when `PISAR_LIVE_CAPTURE` is set.
* **The binary carries an Info.plist** (`companion-macos/Info.plist`, linked into `__info_plist`,
  identifier `io.github.youndie.pisar.companion`) with the audio-capture and microphone usage
  descriptions, left from the tap; the companion's log says each start's screen-recording preflight and
  how many buffers and frames the call gave.

* **The JSON keys it writes are sorted**, the app's are in declaration order. Neither reads by order;
  the recorded fixtures pin each side's bytes.
