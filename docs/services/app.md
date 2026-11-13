---
id: app
title: app
type: service
module: app
tech_stack: [Kotlin/JVM, Compose Desktop, toon-ui, appframe]
owner: unassigned
depends_on:
  - companion-macos
publishes: []
---

# app

## 1. Responsibility

The Compose Desktop application: the window, the menu bar item, settings and the lifecycle. For
capture it launches the companion, speaks the protocol, writes the recording and drives the
`Recording` screen.

It deliberately does **not**: capture audio itself (two capture clocks is research risk 5); hold a
recording only in memory until stop.

**What exists:** an AppFrame window on toon-ui's stage with the title bar research D6 settled
([B-02](../backlog/B-02-repository-skeleton.md)); the app's end of the companion protocol
([B-12](../backlog/B-12-companion-protocol.md)); and the recorder, which launches the companion and
writes a call to a directory of its own ([B-14](../backlog/B-14-app-records-a-call-to-a-file.md)); and
the recording phase's state holder, which turns the companion's `silent` into `Recording_Silent` and
discards a call that never had a level ([B-15](../backlog/B-15-silence-is-reported-not-recorded.md));
and the [`Recording` screen](../screens/screen-recording.md) with plain controls, its three entries —
the title bar's button, the menu bar item, the empty screen — and the last source the menu bar's quick
start takes ([B-16](../backlog/B-16-start-and-stop-from-the-app.md)); the store, opened at launch, and
the MCP server, run when the owner turns it on in [`Settings`](../screens/screen-settings.md)
([B-24](../backlog/B-24-mcp-auth-and-client-setup.md)); and the processing of every stored recording —
models asked for and installed, the pipeline, the import — with a panel showing where it is
([B-36](../backlog/B-36-the-app-transcribes-what-it-records.md)). **What is target:** every other
screen, and the drawing of this one (stage 5). **Not yet observed:** a real call recorded end to end —
it needs the system's permissions (B-03, research D17).

## 2. API contracts

* **Contract it speaks:** [endpoint-companion-protocol](../api/endpoint-companion-protocol.md).

## 2a. Code anchors

| File | What is there |
|---|---|
| `app/build.gradle.kts` | the module: Compose Desktop, toon-ui, appframe, kotlinx.serialization |
| `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` | the window, the menu bar item, and the toon-ui → MaterialTheme bridge appframe's title bar needs |
| `app/src/main/kotlin/io/github/youndie/pisar/app/AppPaths.kt` | the data directory and the companion binary, and their overrides |
| `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/McpAccess.kt` | MCP on and off, the kept token, the last request; the snippets |
| `app/src/main/kotlin/io/github/youndie/pisar/app/storage/AudioRetention.kt` | how long audio is kept, applied at launch and when changed |
| `app/src/main/kotlin/io/github/youndie/pisar/app/processing/Processor.kt` | a stored recording to a meeting: the queue, the models, the pipeline, the import |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/ProcessingPanel.kt` | the panel above the open screen: models needed, downloading, the three stages, done, failed |
| `app/src/test/kotlin/io/github/youndie/pisar/app/processing/ProcessorTest.kt` | the wait for models, the download, the order, a failure and its retry |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt` | `Settings_McpOff`, `Settings_McpOn` |
| `app/src/test/kotlin/io/github/youndie/pisar/app/mcp/McpAccessTest.kt` | on, off, the token across launches and its mode, a new token, a taken port, the last request |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt` | the `Recording` screen and the title bar's record button |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Sources.kt` | the source list from a companion of its own, the last source, the default title |
| `app/src/test/kotlin/io/github/youndie/pisar/app/ui/RecordingScreenTest.kt` | every state of the screen reached by clicks |
| `app/src/main/kotlin/io/github/youndie/pisar/app/companion/` | the companion protocol: frames, messages, audio frames, the reader |
| `app/src/test/kotlin/io/github/youndie/pisar/app/companion/WireProtocolTest.kt` | writes `protocol/fixtures/app-to-companion.bin`, reads the companion's |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Recorder.kt` | a recording's directory: `meta.json`, `call.wav`, `mic.wav`, `gaps.jsonl`, `events.jsonl`, `end.json` |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/CompanionClient.kt` | the conversation with one companion process |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/RecordingController.kt` | the screen's states: `Setup` / `SetupNoSource` → `Starting` → `Recording` ⇄ `Silent` → `Stopping` → `Ended`, `StartFailed`; fires `recordStart`, `captureSilent`, `recordStop` |
| `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecordingControllerTest.kt` | the states and events, and the brief's silence scenario on the real recorder |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/WavWriter.kt` | 16-bit PCM WAV written as frames arrive, sizes patched on close |
| `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecorderTest.kt` | a fake companion over pipes: stop, a gap, a crash, a refusal, a version, an event |

## 3. How it is built

`./gradlew :app:run` opens the window; `make build` builds and tests every module and the companion.
The module runs on JVM 25: toon-core is published for it (research §1.4).

| Setting | Default | What for |
|---|---|---|
| `PISAR_DATA` | ~/Library/Application Support/pisar | the recordings, `pisar.db`, `last-source.json`, `mcp-token` (mode 600), `mcp-enabled`, `audio-retention-days`, and the companion's log in logs |
| `PISAR_MODELS` | the data directory's `models` | the model packages; a directory that already holds them, such as a cache |
| `PISAR_COMPANION` | the package's debug build, companion-macos/.build/debug/pisar-companion, beside the `app` directory `:app:run` works in | the companion binary; inside a bundle, packaging's (B-30) |

A binary that is not there is the companion's refusal `no_companion`, which the screen shows as
`Recording_StartFailed`.

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Module | companion-macos | capture, over the companion protocol |
| Library | `io.github.youndie:toon-core-desktop:0.1.0.13` | the UI kit (no release yet) |
| Library | `io.github.youndie:appframe-desktop:0.3.0` | the window shell (D6) |

## 3a. A recording on disk

`recordings/<UTC yyyyMMdd-HHmmss>-<8 hex>/` under the app's data root:

| File | What it holds |
|---|---|
| `meta.json` | title, source, microphone, the expected participants, start time, the companion's protocol version |
| `call.wav`, `mic.wav` | 16-bit PCM at the channel's own rate and channel count, written as frames arrive |
| `gaps.jsonl` | one line per gap in a channel's sample counter: where, how many frames, how many ms |
| `events.jsonl` | the companion's events with the time they arrived: `silent`, `sound`, `deviceChanged`, `error` |
| `end.json` | why it ended — `stopped`, `companion_exited`, `broken_stream: …`, `stop_failed: …` — the frames per channel, and each channel's first sample on the host clock, `firstHostTimeNanos`, by which the pipeline lines the channels up |

**A gap becomes silence of its length**, so the file's time stays the call's time, and the list says
where it is. The WAV header is patched on close; a file left by a crash before the close claims no data.

**A call that never had a level is not stored.** If no buffer of the call channel rose above the
companion's floor (1e-5) in the whole recording — what a denied capture delivers — the directory is
deleted when the recording ends, for any reason, and the outcome is `discarded_silent`. The microphone
does not count: a meeting is the call.

## 8. Quirks

* **appframe's title bar takes its colours from `MaterialTheme` only.** The app builds one from
  toon-ui's tokens and sets the bar to 52 dp; without that the bar is Material-coloured and clips the
  kit's 48 dp buttons (research §1.4, consequence 6).
* **Content keeps 8 dp from the window's edges**, where appframe's resize strip lies.
* **Closing the window while recording only hides it.** The recording keeps running and the menu bar
  item brings the window back; «Выйти» stops the recording first, because a WAV header is patched on
  close.
* **The models are loaded for each recording and let go after it.** They take 1.9 GB while they work; a
  menu-bar app that holds that between calls is one the owner quits. Loading costs about 2 s a recording.
* **The kit's buttons animate on their own clock.** A UI test drives `mainClock` by hand
  (`autoAdvance = false`), as toon-ui's own sample test does, or it never goes idle.
