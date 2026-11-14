---
id: companion-macos
title: companion-macos
type: service
module: companion-macos
tech_stack: [Swift, Core Audio]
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
behind it ([B-13](../backlog/B-13-companion-capture.md)): the source list, a Core Audio tap of the call
and the microphone through AVAudioEngine, the `silent` and `sound` events, and the executable that runs
the session on stdin and stdout; and for the setup sheet the input list and a monitor of one microphone
that reports its `level` and sends no audio ([B-35](../backlog/B-35-the-panel-shows-and-edits.md),
protocol 0.2). **Not yet observed:** capture on a real call. It needs the audio-capture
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
| System | Core Audio, macOS 26.0 or later (D13) | process taps — from B-13 |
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

* **The first real calls (2026-11-14) gave the call channel no frames at all**, all system sound
  included, while the microphone recorded; the cause is not known yet. The tap now writes what it sees
  to stderr, which the app appends to its companion log: the tap's format, the output device, the
  aggregate's input buffers, the first callback's layout, the counters after 3 s and at the end
  (`TapStats` in `CoreAudioCapture.swift`). An output device with an input of its own puts its buffers
  before the tap's; they are skipped.
  The second run showed the IO proc never called at all (0 callbacks), with a well-formed tap
  (48 kHz, 2 ch) and aggregate. A plain aggregate of the speakers alone runs its IO proc with the main
  thread blocked in the stdin read, so the companion's missing run loop is not it. The log now also
  carries TCC's own preflight for audio capture and the microphone (private API, read for the log only)
  and, when the tap has not called back in 3 s, a one-second probe of an aggregate holding the tap alone.
  The third run answered: both permissions granted (preflight 0), the aggregate alive but not
  running, the tap-only probe silent too. A tap's aggregate, unlike a plain one, did not start with the
  main thread blocked, so the companion now reads stdin on a thread of its own and runs the main run
  loop (`main.swift`).
  The fourth run, with the run loop, was the same. When the call tap has given no callback in 3 s,
  the companion now also runs a matrix of one-second probes — a public global tap with its own UUID as
  AudioCap makes it (`insidegui/AudioCap@6f609e8!/AudioCap/ProcessTap/ProcessTap.swift`), with and without
  the output device, a private one, one over the processes playing — then stops the microphone's
  engine and runs them again.
  Every variant stayed dead, and a tap from a process with no grant behaves the same (B-03). The
  binary now carries an Info.plist of its own (`companion-macos/Info.plist`, linked into
  `__info_plist`, identifier `io.github.youndie.pisar.companion`) with both usage descriptions, and asks
  TCC for audio capture itself when its preflight is not 0, logging the answer.

* **The JSON keys it writes are sorted**, the app's are in declaration order. Neither reads by order;
  the recorded fixtures pin each side's bytes.
