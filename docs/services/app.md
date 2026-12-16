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
and the [`Recording` screen](../screens/screen-recording.md), drawn to the design since B-47 and B-53, with its three entries —
the title bar's button, the menu bar item, the empty screen — and the last source the menu bar's quick
start takes ([B-16](../backlog/B-16-start-and-stop-from-the-app.md)), with the sheet's microphone and its
level, both levels while recording, and the title and participants edited while it runs
([B-35](../backlog/B-35-the-panel-shows-and-edits.md)); the store, opened at launch, and
the MCP server, run when the owner turns it on in [`Settings`](../screens/screen-settings.md)
([B-24](../backlog/B-24-mcp-auth-and-client-setup.md)); and the processing of every stored recording —
models asked for and installed, the pipeline, the import — with a panel showing where it is
([B-36](../backlog/B-36-the-app-transcribes-what-it-records.md)); and the bundle, `pisar.app` in a
`.dmg` carrying its companion, signed and notarized when the owner's identity is given, and `make app`, the
bundle signed for this Mac with an `Apple Development` identity
([B-30](../backlog/B-30-signed-notarized-build.md)). Every screen the design draws is drawn to it (stage 5, B-40–B-53) but
Settings' permissions (B-84); the menu bar item is AWT's tray icon with the design's glyphs and a Compose
popover (B-50); the first run, onboarding, asks for the
permissions through the companion (B-49); a disk image for testers is `make dmg` (§3b). **Not yet observed:** a Zoom or Google Meet call recorded end to end —
it needs the system's permissions (B-03, research D17).

## 2. API contracts

* **Contract it speaks:** [endpoint-companion-protocol](../api/endpoint-companion-protocol.md).

## 2a. Code anchors

| File | What is there |
|---|---|
| `app/build.gradle.kts` | the module: Compose Desktop, toon-ui, appframe, kotlinx.serialization |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MenuBarItem.kt`, `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MenuBarPopover.kt` | the menu bar item: the tray icon's template glyphs, and the popover it opens (B-50) |
| `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` | the window, the menu bar item, and the toon-ui → MaterialTheme bridge appframe's title bar needs |
| `app/src/main/kotlin/io/github/youndie/pisar/app/AppPaths.kt` | the data directory and the companion binary, and their overrides |
| `app/src/main/kotlin/io/github/youndie/pisar/app/BundledCompanion.kt` | the bundle's companion copied to `bin` with its executable bit, again when the bundle changes |
| `app/src/test/kotlin/io/github/youndie/pisar/app/BundledCompanionTest.kt` | run in place when executable, copied when not, the bit restored, an update copied |
| `app/macos/` | the entitlements of the app, of the JVM it launches, and of the companion |
| `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/McpAccess.kt` | MCP on and off, the kept token, the last request; the snippets |
| `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/RecordingsInProgress.kt` | the meetings not stored yet, for `get_live_transcript`: the recording in progress and the ones waiting for processing, with their live lines (B-79) |
| `app/src/main/kotlin/io/github/youndie/pisar/app/storage/AudioRetention.kt` | how long audio is kept, applied at launch and when changed |
| `app/src/main/kotlin/io/github/youndie/pisar/app/processing/Processor.kt` | a stored recording to a meeting: the queue, the models, the pipeline, the import |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/ProcessingPanel.kt` | the panel above the open screen: models needed, downloading, the three stages, done, failed |
| `app/src/test/kotlin/io/github/youndie/pisar/app/processing/ProcessorTest.kt` | the wait for models, the download, the order, a failure and its retry |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/OnboardingScreen.kt`, `app/src/main/kotlin/io/github/youndie/pisar/app/ui/Onboarding.kt` | the first run: the six `Onboarding_*` states, and the steps behind them (B-49) |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/SystemAccess.kt`, `app/src/main/kotlin/io/github/youndie/pisar/app/recording/CaptureProbe.kt` | what the system allows, and the first run's sound check, each from a companion of its own |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt` | `Settings_McpOff`, `Settings_McpOn`; the live transcript's switch, drawn only in the app (the design has no artboard for it yet, B-80) |
| `app/src/test/kotlin/io/github/youndie/pisar/app/mcp/McpAccessTest.kt` | on, off, the token across launches and its mode, a new token, a taken port, the last request |
| `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt` | the `Recording` screen and the title bar's record button |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Sources.kt` | the source list from a companion of its own, the last source, the default title |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Microphones.kt` | the inputs, and the sheet's microphone monitor, each from a companion of its own |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Levels.kt` | both channels' levels: the highest peak of every 100 ms, and the bar's decibels |
| `app/src/test/kotlin/io/github/youndie/pisar/app/ui/RecordingScreenTest.kt` | every state of the screen reached by clicks |
| `app/src/main/kotlin/io/github/youndie/pisar/app/companion/` | the companion protocol: frames, messages, audio frames, the reader |
| `app/src/test/kotlin/io/github/youndie/pisar/app/companion/WireProtocolTest.kt` | writes `protocol/fixtures/app-to-companion.bin`, reads the companion's |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Recorder.kt` | a recording's directory: `meta.json`, `call.wav`, `mic.wav`, `gaps.jsonl`, `events.jsonl`, `end.json` |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/CompanionClient.kt` | the conversation with one companion process |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/RecordingController.kt` | the screen's states: `Setup` / `SetupNoSource` → `Starting` → `Recording` ⇄ `Silent` → `Stopping` → `Ended`, `StartFailed`; fires `recordStart`, `captureSilent`, `recordStop` |
| `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecordingControllerTest.kt` | the states and events, and the brief's silence scenario on the real recorder |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/LiveRecording.kt` | the live transcript's setting (`live-transcript` in the data root, off when absent), and the starter that runs the live layer beside a recording and ends the recording only after it (B-78) |
| `app/src/test/kotlin/io/github/youndie/pisar/app/recording/LiveRecordingTest.kt` | off: the recorder's own handle and no model; on: the last piece on disk and the model released before `stop` returns |
| `app/src/main/kotlin/io/github/youndie/pisar/app/recording/WavWriter.kt` | 16-bit PCM WAV written as frames arrive, sizes patched on close |
| `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecorderTest.kt` | a fake companion over pipes: stop, a gap, a crash, a refusal, a version, an event |

## 3. How it is built

`./gradlew :app:run` opens the window; `make build` builds and tests every module and the companion.
The module runs on JVM 25: toon-core is published for it (research §1.4).

On Windows the wrapper is `gradlew.bat`, and `gradlew.bat :app:run` opens the window too
([B-60](../backlog/B-60-gradle-build-on-windows.md)). The companion's tasks (`buildCompanion`,
`companionResources`, `signCompanion`) feed `prepareAppResources` on macOS only, since SwiftPM
builds against the macOS SDK; elsewhere the app runs with no companion and logs it as missing.

The screenshot goldens are one set per OS family ([B-64](../backlog/B-64-screenshot-goldens-per-os.md)):
`src/test/snapshots/` on macOS, `src/test/snapshots-windows/` on Windows, chosen by the OS the build
runs on. A screen change re-records both (`viddikRecord` on each system); the set it leaves alone stays
red, and that tells its author.
On Windows a pixel within 4 levels of its golden, per channel, counts as the golden's
(`channelTolerance`, [B-65](../backlog/B-65-ci-on-windows.md)): the CI runner and the machine that recorded
the set draw InkGouache's paper texture up to 4 levels apart. Changes to text or layout move pixels by
48–220 levels and still fail. CI's `windows` job runs `gradlew.bat build`, the companion's build and tests
among it.

| Setting | Default | What for |
|---|---|---|
| `PISAR_DATA` | ~/Library/Application Support/pisar; on Windows %LOCALAPPDATA%\pisar-data ([B-67](../backlog/B-67-pipeline-on-windows.md); beside, never in, %LOCALAPPDATA%\pisar, where the MSI installs the app and which its upgrade empties, [B-70](../backlog/B-70-msi-installs-and-records.md)) | the recordings, `pisar.db`, `last-source.json`, `mcp-token` (mode 600; on Windows an ACL of the user alone, [B-62](../backlog/B-62-mcp-token-owner-only-on-windows.md)), `mcp-enabled`, `audio-retention-days`, and the companion's log in logs |
| `PISAR_MODELS` | the data directory's `models` | the model packages; a directory that already holds them, such as a cache |
| `PISAR_COMPANION` | the package's debug build, companion-macos/.build/debug/pisar-companion, beside the `app` directory `:app:run` works in; on Windows `pisar-companion.exe` from `:app:buildCompanionWindows`, under Gradle's home ([B-68](../backlog/B-68-the-app-records-through-companion-windows.md)) | the companion binary; inside a bundle, Contents/app/resources/pisar-companion, run in place in `make app`'s bundle, from its executable copy in the data directory's `bin` otherwise (§3b, §8) |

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
| `meta.json` | title, source, microphone (`default` or the device's UID), the expected participants, start time, the companion's protocol version; rewritten whole when the title or the participants are edited while recording |
| `call.wav`, `mic.wav` | 16-bit PCM at the channel's own rate and channel count, written as frames arrive |
| `call.opus`, `mic.opus` | the same channels as Ogg Opus at 96 kbit/s once the recording is a meeting; the WAV is then deleted (B-55) |
| `gaps.jsonl` | one line per gap in a channel's sample counter: where, how many frames, how many ms |
| `events.jsonl` | the companion's events with the time they arrived: `silent`, `sound`, `deviceChanged`, `error` |
| `live.jsonl`, `live-log.jsonl`, `live-done.json` | only with «Текст во время звонка» on (B-78): the text recognized while the call ran, its timing without text, and how far each channel is done (B-82); written by the pipeline's live layer ([pipeline](pipeline.md) §2) |
| `end.json` | why it ended — `stopped`, `companion_exited`, `broken_stream: …`, `stop_failed: …` — the frames per channel, and each channel's first sample on the host clock, `firstHostTimeNanos`, by which the pipeline lines the channels up |

**A gap becomes silence of its length**, so the file's time stays the call's time, and the list says
where it is. The WAV header is patched on close; a file left by a crash before the close claims no data.

**A call that never had a level is not stored.** If no buffer of the call channel rose above the
companion's floor (1e-5) in the whole recording — what a denied capture delivers — the directory is
deleted when the recording ends, for any reason, and the outcome is `discarded_silent`. The microphone
does not count: a meeting is the call.

**Every recording leaves one line in the journal, logs/recordings.log** (`JOURNAL` in `Recorder.kt`), under the same data root, discarded or
not: when it ended, its directory name, the reason, whether it was stored, the source and the
microphone, the frames and the highest peak per channel, the gaps. A discarded call leaves nothing
else, so this line is what tells a silent tap (a call peak of 0) from a quiet call.

## 3b. The bundle

`make package` runs `./gradlew :app:packageDmg` and writes
app/build/compose/binaries/main/dmg/pisar-1.0.0.dmg, about 155 MB: `pisar.app` with the whole Java
runtime (`includeAllModules`, until the module list is measured) and the companion, built by
`buildCompanion` with `swift build -c release` and put in the bundle's resources.

| What | Where it is set | Value |
|---|---|---|
| Bundle id, minimum system | `app/build.gradle.kts`, `macOS { }` | `io.github.youndie.pisar`, 26.0 |
| The prompts' strings | the same block, `infoPlist` | `NSAudioCaptureUsageDescription`, `NSMicrophoneUsageDescription` |
| Entitlements | `app/macos/` | the JVM's three under the hardened runtime and `device.audio-input`; the companion's `device.audio-input` |
| Signing identity | the Gradle property `pisar.sign.identity` | a `Developer ID Application: …` name; signs the app and, by `signCompanion`, the companion with the hardened runtime and a timestamp |
| Notarization | `PISAR_NOTARY_APPLE_ID`, `PISAR_NOTARY_PASSWORD` (an app-specific password), `PISAR_NOTARY_TEAM_ID` | `./gradlew :app:notarizeDmg -Ppisar.sign.identity=…` submits the signed `.dmg` |
| Installing, and updating | `make install`, `app/macos/install.sh`; `PISAR_INSTALL_DIR` (default `/Applications`) | `make app`, then the installed bundle swapped for the new one by two renames; refuses while `pisar` runs, and refuses a build that does not satisfy the installed app's designated requirement unless `PISAR_INSTALL_ANYWAY=1`; the data directory is not touched |
| Signing for this Mac | `make app`, `app/macos/sign-for-this-mac.sh`; `PISAR_SIGN_IDENTITY` | an `Apple Development` identity, by default the one that expires last; the runtime, the companion and the app, inside out, each with its entitlements and the hardened runtime; no timestamp, no notarization; before signing, the bundle made writable for its owner and the companion executable |
| An image for testers | `make dmg`, `app/macos/make-dmg.sh`, `app/macos/dmg/install-ru.txt` | `make app`'s bundle, a link to `/Applications` and the install note («Как установить.txt»), as app/build/dist/pisar-<version>-<sha>.dmg (about 157 MB); not notarized |
| A release | a tag `v<version>`, `.github/workflows/release.yaml`; `make release-dmg`, `scripts/release-dmg.sh` | CI builds the MSI on Microsoft's JDK 25 (Temurin 25 has no jmods to link `jdk.jlink` from), checks what it holds and drafts the release; `make release-dmg` attaches `make dmg`'s image from the tagged commit; the installers carry the version with its first number one higher (B-74) |

Without the property the bundle is ad-hoc signed and `signCompanion` is skipped: it runs on the Mac
that built it and cannot be notarized.

**The app as the owner uses it is `make app`'s** (the owner's choice, 2026-11-13: it is not given to
anyone, so it is not notarized). What its signature buys is a designated requirement that outlives a
rebuild — the bundle id and the certificate's common name instead of the code's hash — and the system
keeps a permission grant against that requirement. An update is `make install` (B-31): the meetings are
in the data directory, outside the bundle, and the one thing a new build does to them is migrate the
store, which `UpdateTest` holds from the first schema on. Checked with `codesign --verify -R` on 2026-11-13: a
rebuild satisfies the previous build's requirement, so does a build signed by the other certificate of
the same name, and an ad-hoc build satisfies neither its predecessor's nor the signed one's. Compose's
own signing cannot take this identity: it puts `Developer ID Application: ` in front of any name that
lacks it (`compose-gradle-plugin-1.12.1.jar!/org/jetbrains/compose/desktop/application/internal/validation/ValidatedMacOSSigningSettings.class`).

**The image for testers is `make dmg`'s** (2026-11-15: the owner hands it to people who try the app on
their own Macs). It carries the same `Apple Development` signature, so Gatekeeper, which assesses an app
that arrived quarantined, refuses it there: `spctl --assess` says `rejected`, before and after the
quarantine is cleared. The note in the image asks for `xattr -dr com.apple.quarantine
/Applications/pisar.app` once, or for «Всё равно открыть» in System Settings. Checked here on 2026-11-15:
the bundle copied out of the mounted image and quarantined whole verifies, the command clears every file
without an error, and the bundle then starts with an empty data directory and its companion answers
`protocol 0.2`. Not checked: a Mac that has never seen the bundle, and the System Settings route, whose
effect on files inside the bundle was not observed. The note also says where a meeting's folder is, for a
tester asked to send one.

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
* **Compose drops the bundle's companion's executable bit.** It copies the app's resources into the
  bundle after jpackage, and the file comes out `rw-r--r--`. `make app` sets the bit before it signs, so
  its bundle runs the companion in place. A bundle without the bit (`make package`'s) cannot be changed
  once signed, so the app copies the companion to the data directory's `bin`, makes the copy executable
  and runs that; the signature is inside the binary and goes with it, and the copy is made again when the
  bundled file's SHA-256 changes. The copy keeps the bundle's quarantine flag (the JDK's `Files.copy`
  clones the file, extended attributes and all; seen on 2026-11-15), which is why a bundle given to
  someone else should not depend on it.
* **The kit's buttons animate on their own clock.** A UI test drives `mainClock` by hand
  (`autoAdvance = false`), as toon-ui's own sample test does, or it never goes idle.
