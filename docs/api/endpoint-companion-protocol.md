---
id: endpoint-companion-protocol
title: The companion protocol
type: api_endpoints
status: active
services:
  - companion-macos
  - companion-windows
  - app
contract_source:
  - "companion-macos: Companion WireFrame, ControlMessage, AudioFrame"
  - "companion-windows: pisar::WireFrame, ControlMessage, AudioFrame (src/protocol/Protocol.h)"
  - "app: io.github.youndie.pisar.app.companion WireFrame, ControlMessage, AudioFrame"
  - "protocol/fixtures/ — the recorded frames both ends are tested against"
---

# API: the companion protocol

The protocol between the app and the capture companion (research D2, D7): the app speaks it to
whatever captures audio on the machine. On macOS that is `companion-macos`, on Windows
`companion-windows` ([B-66](../backlog/B-66-companion-windows.md)); each writes the same bytes for the
same messages, which `protocol/fixtures/companion-to-app.bin` holds both to.

**What exists:** the wire format, both ends' encoders and decoders, and the recorded frames each end is
tested against ([B-12](../backlog/B-12-companion-protocol.md)); the companion's session, which answers
every message and streams capture, and the executable that runs it on stdin and stdout
([B-13](../backlog/B-13-companion-capture.md)); the app launching it as a child process and recording
through it ([B-14](../backlog/B-14-app-records-a-call-to-a-file.md)); and version 0.2, the inputs, a
monitor of one microphone and its `level` for the setup sheet
([B-35](../backlog/B-35-the-panel-shows-and-edits.md)); and version 0.3, `micReleased` and `micTaken`
while a recording runs ([B-76](../backlog/B-76-ask-when-the-call-ends.md)); and version 0.4, what the system
allows the app and its requests, for the first run ([B-49](../backlog/B-49-onboarding.md)). **Not yet observed:** capture on a
real call — it asks for the system's permission, and is measured in use (B-03, research D17).

## Transport

The app starts the companion as its child process. Frames go app → companion on the companion's
**stdin** and companion → app on its **stdout**; **stderr** is the companion's log, read as text and
never parsed. Nothing listens on a port, so there is no auth tier: the channel is held by the two
processes alone. The companion's end of stdin closing is the app's death, and the companion exits.

## Framing

Every frame, either direction:

| Bytes | Field |
|---|---|
| 4 | length of what follows, unsigned, little-endian; at most 16 MiB |
| 1 | kind: `1` control, `2` audio |
| length − 1 | payload |

A length of 0, above 16 MiB, or an unknown kind is a broken stream: the reader stops and reports it,
it does not skip ahead.

**Control payload:** one UTF-8 JSON object with a `type` field. Unknown fields are ignored, so a
minor version may add them. The companion writes keys sorted; the app writes them in declaration
order; neither depends on the order it reads.

**Audio payload** (companion → app only), little-endian:

| Bytes | Field |
|---|---|
| 1 | channel: `0` the call, `1` the microphone |
| 4 | sample rate, Hz |
| 2 | channels interleaved in this frame |
| 8 | index of the frame's first sample on this channel's own counter |
| 8 | host time of the first sample, nanoseconds |
| rest | 32-bit float samples, interleaved |

The sample index lets the app see a gap as a gap and the host time lines the two channels up
(research risk 5); a frame whose index is not the previous one's end is a gap the app records with
the meeting, never closes up.

## Messages — all of them

| `type` | Direction | Fields | Meaning |
|---|---|---|---|
| `hello` | both, first | `role` (`app` / `companion`), `protocol` (`major.minor`) | Each side names its version, `0.4` since B-49. Majors differ: the app shows both and stops; nothing else is sent |
| `listSources` | app → companion | `id` | Which sources can be recorded now |
| `sources` | companion → app | `id`, `sources`: `[{id, name, bundleId?}]` | The applications playing sound now, and `system`, all system sound |
| `start` | app → companion | `id`, `source` (`system` or `app:<bundle id>`), `microphone` (`default` or a device UID) | Begin capturing the source and the microphone |
| `started` | companion → app | `id` | Capture runs; audio frames follow |
| `stop` | app → companion | `id` | End the capture, or the monitor |
| `stopped` | companion → app | `id` | Sent after the last audio frame |
| `listInputs` | app → companion | `id` | Which microphones there are (0.2) |
| `inputs` | companion → app | `id`, `inputs`: `[{id, name, isDefault}]` | Every device with an input stream: its UID, its name, whether it is the system's default input now (0.2) |
| `monitor` | app → companion | `id`, `microphone` (`default` or a device UID) | Open the microphone alone and report its level; no audio is sent (0.2) |
| `monitoring` | companion → app | `id` | The monitor runs; `level` follows (0.2) |
| `level` | companion → app | `channel` (`microphone`), `peak` | The highest peak, linear 0 to 1, of the last 100 ms of host time, while a monitor runs (0.2) |
| `error` | companion → app | `id?`, `code`, `message` | A request failed (`id`) or capture broke (no `id`) |
| `silent` | companion → app | `channel`, `flatSinceNanos` | The channel's level has been flat for 10 s (D12's reading: reported within one IO cycle) |
| `sound` | companion → app | `channel` | A channel reported silent has a level again |
| `micReleased` | companion → app | — | During a recording, every other process that held a microphone for 10 s or more has let go of every microphone for 5 s: the call has probably ended. Once, until `micTaken` (0.3) |
| `micTaken` | companion → app | — | After `micReleased`, a process holds a microphone again (0.3) |
| `deviceChanged` | companion → app | `which` (`input` / `output`) | The default device changed under the recording |
| `permissionDenied` | companion → app | `permission` (`microphone`) | A permission is known to be missing |
| `checkPermissions` | app → companion | `id` | What the system allows the app now; nothing is asked (0.4) |
| `requestPermission` | app → companion | `id`, `permission` (`microphone` / `systemAudio`) | Ask the system for it: its prompt, when it has not been decided (0.4) |
| `permissions` | companion → app | `id`, `grants`: `{microphone, systemAudio}`, each `granted` / `denied` / `undetermined` | The answer to both requests. After `requestPermission`, sent once the person has answered the system's prompt, which may be minutes later (0.4) |

`id`s are the app's, and every answer carries the `id` of its request.

## Handlers (code anchors)

| Side | Code |
|---|---|
| Companion: frames, messages, the incremental reader | `companion-macos/Sources/Companion/Protocol/` |
| Companion: what the system allows, and its requests (0.4) | `companion-macos/Sources/Companion/Capture/Permissions.swift` |
| The app asking what the system allows, from a companion of its own | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/SystemAccess.kt` |
| Companion: the inputs, and the level a monitor reports | `companion-macos/Sources/Companion/Capture/Inputs.swift`, `companion-macos/Sources/Companion/Capture/LevelMeter.swift` |
| App: the same | `app/src/main/kotlin/io/github/youndie/pisar/app/companion/` |
| The recorded frames | `protocol/fixtures/` |
| Companion tests | `companion-macos/Tests/CompanionTests/WireProtocolTests.swift` |
| The companion's answers to each message | `companion-macos/Sources/Companion/Session/CompanionSession.swift` |
| The executable on real pipes | `companion-macos/Tests/CompanionTests/BinarySmokeTests.swift` |
| App tests | `app/src/test/kotlin/io/github/youndie/pisar/app/companion/WireProtocolTest.kt` |
| The app's client: requests by `id`, the reader thread, the close reason | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/CompanionClient.kt` |
| The app and the real companion binary over its pipes | `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RealCompanionTest.kt` |
| The app asking a companion of its own for the sources, before a recording | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Sources.kt` |
| Windows companion: frames, messages, the reader | `companion-windows/src/protocol/` |
| Windows companion: the answers to each message | `companion-windows/src/session/Session.cpp` |
| Companion: who holds a microphone, and the watch that turns it into `micReleased` and `micTaken` | `companion-macos/Sources/Companion/Capture/MicWatcher.swift`, `companion-macos/Sources/Companion/Capture/Sources.swift`, `companion-windows/src/capture/Wasapi.cpp`, `companion-windows/src/session/Session.h` |
| Windows companion: its tests, the fixtures and the executable on real pipes among them | `companion-windows/tests/Tests.cpp` |
| The app asking for the inputs and monitoring the sheet's microphone, each from a companion of its own | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Microphones.kt` |

## Request and response bodies

The two `ControlMessage` types — a Swift struct and a Kotlin data class with the same optional fields —
are the bodies; this document does not copy them. `protocol/fixtures/companion-to-app.bin` is written
by the companion's encoder and read by the app's tests, `app-to-companion.bin` the other way round:
a change on one side that the other cannot read fails the other side's test.

## Errors

| Condition | What the app sees |
|---|---|
| Versions with different majors | `hello` with the companion's version; the app refuses to go on and shows both |
| `start` while a capture runs, with a source it cannot read, or capture that cannot be created | `error` with the request's `id`: `busy`, `bad_source`, `capture_failed` |
| `start` or `monitor` while the other runs — one capture per companion | `error` with the request's `id`: `busy` |
| `monitor` with a microphone that cannot be opened | `error` with the request's `id`: `capture_failed` |
| A 0.2 companion | never sends `micReleased`: majors match, and the app simply never asks whether the call ended |
| `requestPermission` with a permission other than `microphone` or `systemAudio` | `error` with the request's `id`: `bad_permission`; nothing is asked |
| `checkPermissions` or `requestPermission` sent to a 0.3 companion | `error` with `unknown_type`; the app treats the permissions as not known and asks for none |
| The system's audio on macOS before it was asked | `undetermined`: `CGPreflightScreenCaptureAccess` says only whether it is granted, so a refusal is `denied` only after a `requestPermission` in that companion was refused |
| The permissions on Windows | `systemAudio` is `granted` (loopback asks for none), `microphone` is `undetermined` (its privacy switch is not read); a request answers the same at once |
| `listInputs` or `monitor` sent to a 0.1 companion | `error` with `unknown_type`; the app offers the default microphone alone and shows no level |
| `start` for an application that is not playing | no check that it plays: the tap is by bundle id with process restore on. Whether the system creates it for an application that is not running — `started`, then `silent` — or refuses it — `capture_failed` — is not observed (B-03) |
| Capture that breaks while running | `error` without an `id`, then `stopped` is never sent |
| A broken frame | the reader stops with the offset; the app ends the recording with what it has |
| The companion exits | stdout closes; the app ends the recording with what it has |

## Quirks

* **`permissionDenied` cannot be sent for audio capture.** A denied tap delivers zeros and no error
  (research §1.6, consequence 3); `silent` is the only signal for that case, and this event is for the
  microphone alone.
* **A monitor opens the microphone, and so asks for its permission.** The system's microphone prompt
  is expected on the first setup sheet, not on the first `start`. Whether a denied microphone fails the
  monitor (`capture_failed`, and no level on the sheet) or delivers silence (a level that stays at the
  bottom) is not observed (B-03).
* **`micReleased` is a guess about the call, not a fact.** A call application holds the microphone for
  the whole call and lets go when it ends; that is all the companion sees. On macOS it is
  `kAudioProcessPropertyIsRunningInput` of each audio process (no permission asked); on Windows an
  active session on a capture endpoint. pisar's own processes — the companion, the app, and the app's
  other children — never count. A call application that keeps the microphone after the call (another
  meeting in the same browser, a voice assistant) means no `micReleased`; one that lets go of it on
  mute would send it mid-call. Neither is observed on a real call yet ([B-76](../backlog/B-76-ask-when-the-call-ends.md)).
* **`level` is the monitor's alone.** During a recording the app measures both channels from the
  audio frames it already receives, so no second stream runs beside them.
* **A source is a live thing.** It is a set of processes playing sound now (research §1.1); a source
  listed a minute ago may be gone at `start`.
* **On Windows an application is its executable** (`app:chrome.exe`; `bundleId` carries the
  executable's name), and a denied microphone is known: `capture_failed`, then `permissionDenied` with
  `Microphone` ([companion-windows](../services/companion-windows.md), §8).
