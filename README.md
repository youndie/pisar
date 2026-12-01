# pisar

pisar records Zoom and Google Meet calls on a Mac without joining them. It transcribes the recording
and tells the speakers apart on the same machine, keeps everything on the same machine, and serves the
transcripts to coding agents over MCP.

It does not summarise, joins no call as a bot, and sends nothing anywhere. The only network traffic is
the one-time download of the speech models, and only after the user agrees to it. "pisar" is a working
name.

## Status

The product is built, and testers have tried it on real calls. Use is how the research questions are
answered ([research D17](docs/research/research-architecture.md)): whether capture is reliable, how good
Russian transcription is, whether a speaker is named right, and whether an agent can answer "who
decided what" from the transcript alone. Three of those answers could still stop the project. Each open
question waits on the owner's calls. The [backlog](backlog.md) says which item holds each one.

## What it does

- **Records** the call's sound and your microphone as two separate channels. You pick the app the call
  is in, or all system sound. If capture hears nothing for ten seconds, the app says so instead of
  storing silence.
- **Transcribes** both channels with Parakeet TDT 0.6B v3, which handles Russian and English. An hour of
  call takes about eight minutes on an Apple Silicon Mac.
- **Tells the speakers apart.** The microphone is you. The call is split into voices with pyannote
  segmentation and TitaNet small. Once you name a voice, pisar recognises it in later meetings. The
  microphone's echo of the call is dropped.
- **Keeps** meetings in one SQLite file with full-text search that finds a word in any of its Russian
  forms. Processed audio is kept as Ogg Opus at 96 kbit/s, about 90 MB per hour of call. Audio can be
  deleted per meeting, or expire after a number of days you choose.
- **Serves** five read-only MCP tools on `127.0.0.1` behind a bearer token: `list_meetings`,
  `get_meeting`, `get_transcript`, `search_transcripts` and `list_speakers`. Settings shows the command
  that adds pisar to Claude Code.

## Requirements

- A Mac with Apple Silicon and macOS 26 or later.
- About 535 MB of disk for the models, which download on the first processing.
- Permission to use the microphone and to record other apps' audio. macOS asks for both on the first
  recording.

## Install

The disk image for testers is built with `make dmg`. It carries a note in Russian, «Как установить.txt»,
on getting past Gatekeeper and on where a meeting's files live. The image is signed with an Apple
Development identity and **not notarized**, so macOS refuses it until you allow it once.
[docs/services/app.md §3b](docs/services/app.md) says how this was checked and what was not.

On Windows 10 (build 20348) or 11, `gradlew.bat :app:packageMsi` builds an MSI. It installs for the
current user, with no administrator, into `%LOCALAPPDATA%\pisar`, and adds a Start menu entry. A newer MSI
upgrades it in place. The meetings live in `%LOCALAPPDATA%\pisar-data`, which neither an upgrade nor an
uninstall touches. The MSI is **not signed**, so SmartScreen warns once. Building it needs JDK 25, CMake and
Visual Studio's C++ build tools for the capture companion.

## Build from source

You need Xcode with Swift 6 and JDK 25, the toolchain the build asks for. Dependencies come from
Maven Central and from a public Maven repository at `reposilite.kotlin.website`, for the owner's
libraries: the Gradle conventions, the toon-ui kit and the window frame.

```bash
make build      # the four Kotlin modules and the Swift companion, with their tests
make install    # build, sign for this Mac with an Apple Development identity, put in /Applications
make dmg        # the disk image for testers
make check      # the documentation gate
```

## How it is put together

```
 companion-macos (Swift)          app (Compose Desktop, JVM)
 process tap + microphone  ──▶   recorder ──▶ pipeline ──▶ store ──▶ mcp
 stdin/stdout frames              window, menu bar     (sherpa-onnx)   (SQLite)   (HTTP on loopback)
```

| Module | What it owns |
|---|---|
| [`companion-macos/`](docs/services/companion-macos.md) | The Swift process that taps the call and the microphone and streams both to the app |
| [`app/`](docs/services/app.md) | The window and the menu bar item, the recorder, processing, playback and the bundle |
| [`pipeline/`](docs/services/pipeline.md) | A recording to a transcript with speakers, the models' manifest, and Ogg Opus |
| [`store/`](docs/services/store.md) | Meetings, speakers, voice profiles, segments and the search index, in one SQLite file |
| [`mcp/`](docs/services/mcp.md) | The MCP server and its five tools |
| `protocol/` | The recorded fixtures of the protocol between the app and the companion |
| `reference/design/` | The frozen design and one reference PNG per state, which the screenshot tests are held to |
| `spikes/` | The research spikes, separate builds kept as evidence |

## Documentation

The documentation in [docs/](docs/README.md) is written for a coding agent first. It is layered, and
each layer links into the code:

1. [The research](docs/research/research-architecture.md) — what was verified and against what, the
   owner's decisions D1–D17, the risks.
2. [The backlog](backlog.md) — the order of work, one file per item in `docs/backlog/`.
3. Features, screens, the two contracts (the companion protocol and the MCP tools), and one document per
   module.

## Licence

MIT, in [LICENSE](LICENSE). What is vendored keeps its own licence:

- `pipeline/src/main/java/org/concentus/`: Concentus, a Java port of libopus, BSD-3-Clause
  (`pipeline/src/main/resources/META-INF/concentus/LICENSE`).
- `reference/design/fonts/`: the faces, each with its OFL text beside it.
- `reference/design/vendor/`: React and ReactDOM under MIT, in their headers, and Babel standalone under
  MIT, in its `LICENSE`.
- `reference/design/project/`: the toon-ui files under MIT (`reference/design/LICENSE-toon-ui`).
