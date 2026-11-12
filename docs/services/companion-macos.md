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

**What exists:** the Swift package with the companion protocol's frames, messages and incremental
reader ([B-12](../backlog/B-12-companion-protocol.md)) and an executable that prints its protocol
version. **What is target:** capture ([B-13](../backlog/B-13-companion-capture.md)), built on RQ1's
harness in `spikes/rq1-capture/`.

## 2. API contracts

* **Contract:** [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) — stdin and stdout
  of this process, length-prefixed frames.
* **Auth tiers:** none; it is a child process of the app.

## 2a. Code anchors

| File | What is there |
|---|---|
| `companion-macos/Package.swift` | the package: library `Companion`, executable `pisar-companion`, tests |
| `companion-macos/Sources/Companion/Protocol/` | frames, control messages, audio frames, the reader |
| `companion-macos/Sources/Companion/ProtocolVersion.swift` | the handshake's version |
| `companion-macos/Tests/CompanionTests/WireProtocolTests.swift` | writes `protocol/fixtures/companion-to-app.bin`, reads the app's |
| `spikes/rq1-capture/` | RQ1's capture harness, which B-13 turns into this module's capture |

## 3. How it is built

`swift build && swift test` from the package, or `make build` at the root with the Gradle modules.

Two things fixed by the research, for B-13 to keep: the tap is of every process but the app's own —
both of them, the JVM and this one — or of one application by bundle id with process restore on
(research §1.6, D13); and a denied capture is detected by its silence, never by an error, because
there is none (§1.6, consequence 3).

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| System | Core Audio, macOS 26.0 or later (D13) | process taps — from B-13 |
| Permission | audio capture (`NSAudioCaptureUsageDescription` in the bundle) | the tap — from B-13 |
| Permission | microphone | the second channel — from B-13 |

## 5. Infrastructure and deploy

Ships inside the app's bundle; where it sits and how it is signed is packaging's (B-30).

## 8. Quirks

* **The JSON keys it writes are sorted**, the app's are in declaration order. Neither reads by order;
  the recorded fixtures pin each side's bytes.
