# pisar

pisar records your Zoom and Google Meet calls on your own computer, without joining them. It turns
each call into a transcript that says who spoke, on the same machine, and lets your coding agent read
the transcripts over MCP.

There is no bot in the call, no cloud, and no account. The only network traffic is a one-time download
of the speech models, about 535 MB, and only after you agree to it. pisar does not summarise; it gives
an agent the transcript, and the agent does the rest.

pisar runs on macOS and Windows. Its interface is in Russian. Transcription handles Russian and English.

## Download

The latest build is on the **[Releases](https://github.com/youndie/pisar/releases/latest)** page:

| System | File | Needs |
|---|---|---|
| macOS | `pisar-<version>-macos-arm64.dmg` | Apple Silicon (M1 or later), macOS 26 or later |
| Windows | `pisar-<version>-windows-x64.msi` | Windows 11, or Windows 10 build 20348 or later, x64 |

Neither installer is signed by a certificate the system already trusts. Your system therefore warns
once before the first launch. The steps below show how to get past the warning.

### macOS

1. Open the disk image and drag pisar into Applications.
2. The app is signed, but Apple has not notarized it, so macOS refuses the first launch. Run this once
   in Terminal, then open pisar as usual:

   ```bash
   xattr -dr com.apple.quarantine /Applications/pisar.app
   ```

   Or, without Terminal: try to open pisar and click Done, then go to System Settings → Privacy &
   Security and click Open Anyway next to the line about pisar.
3. macOS asks for two permissions on the first recording. The microphone captures your side of the
   call, and recording other apps' audio captures everyone else. Allow both.

**To update:** quit pisar with ⌘Q, drag the new version into Applications, choose to replace it, and run
the `xattr` command again. Your meetings, voices, models and settings live in
`~/Library/Application Support/pisar`, outside the app, so replacing the app keeps them.

The disk image also carries these steps in Russian, in «Как установить.txt».

### Windows

1. Run the MSI. It installs for you alone, without an administrator, into `%LOCALAPPDATA%\pisar`, and
   adds pisar to the Start menu.
2. The first time, SmartScreen warns about an unrecognised app. Click More info, then Run anyway.

**To update:** run the newer MSI, and it replaces the installed version in place. Your meetings live in
`%LOCALAPPDATA%\pisar-data`. An upgrade does not touch that folder, and neither does an uninstall.

## What it does

- **Records** the call's sound and your microphone as two separate channels. You pick the app the
  call is in, or all system sound. If nothing is heard for ten seconds, pisar tells you instead of
  quietly storing silence.
- **Transcribes** both channels with Parakeet TDT 0.6B v3. On an Apple Silicon Mac, an hour of call
  takes about eight minutes.
- **Tells the speakers apart.** The microphone channel is you. The call channel is split into voices
  with pyannote segmentation and TitaNet small, and pisar drops the microphone's echo of the call. Name
  a voice once, and pisar recognises it in later meetings.
- **Keeps** every meeting in one SQLite file, with full-text search that finds a word in any of its
  Russian forms. Audio is stored as Ogg Opus, about 90 MB per hour of call. You can delete a meeting's
  audio, or have audio expire after a number of days.
- **Serves** five read-only MCP tools on `127.0.0.1`, behind a bearer token: `list_meetings`,
  `get_meeting`, `get_transcript`, `search_transcripts` and `list_speakers`.

## Connect an agent

In pisar, open Settings and turn on MCP. Settings then shows the command that adds pisar to Claude
Code, with your port and token already in it, and the same as JSON for other clients:

```bash
claude mcp add --transport http pisar http://127.0.0.1:<port>/mcp --header "Authorization: Bearer <token>"
```

The server speaks streamable HTTP and listens on loopback only. Then ask the agent
something like "what did we decide about the release in yesterday's call, and who said it?"

## Status

pisar is built end to end, and testers have used it on real calls. Real use is how the open research
questions get answered ([research D17](docs/research/research-architecture.md)):

- Is capture reliable?
- How good is the Russian transcription?
- Does pisar name a speaker correctly?
- Can an agent answer "who decided what" from the transcript alone?

The [backlog](backlog.md) shows which item holds each question.

The macOS build is the one used day to day. On Windows, every part has been checked on Windows 11:
the MSI, the capture companion, and transcription. A whole call recorded through the installed window
has not been checked yet.

## Build from source

Builds use JDK 25. Dependencies come from Maven Central and from a public Maven repository at
`reposilite.kotlin.website`, which hosts the owner's libraries: the Gradle conventions, the toon-ui
kit, and the window frame.

**macOS** also needs Xcode with Swift 6, for the capture companion:

```bash
make build      # the four Kotlin modules and the Swift companion, with their tests
make install    # build, sign with your Apple Development identity, put in /Applications
make dmg        # a disk image of that build
make check      # the documentation gate
```

**Windows** also needs CMake and Visual Studio's C++ build tools, for the capture companion:

```bat
gradlew.bat build
gradlew.bat :app:packageMsi
```

### Releasing

A release starts when someone pushes a tag `v<version>` that matches `version` in `gradle.properties`:

1. CI builds the MSI on Windows, checks what it holds, and makes a draft release with the MSI attached
   ([release.yaml](.github/workflows/release.yaml)).
2. On the owner's Mac, `make release-dmg` builds the disk image from that tag and attaches it to the
   draft. CI cannot build this one, because the image is signed with the owner's identity.
3. The owner publishes the draft.

## How it is put together

```
 companion-macos (Swift)            app (Compose Desktop, JVM)
 companion-windows (C++)
 the call + the microphone  ──▶   recorder ──▶ pipeline ──▶ store ──▶ mcp
 stdin/stdout frames              window, menu bar     (sherpa-onnx)   (SQLite)   (HTTP on loopback)
```

| Module | What it owns |
|---|---|
| [`companion-macos/`](docs/services/companion-macos.md) | The Swift process that taps the call and the microphone through Core Audio, and streams both to the app |
| [`companion-windows/`](docs/services/companion-windows.md) | The same, over WASAPI process loopback, for Windows |
| [`app/`](docs/services/app.md) | The window and the menu bar item, the recorder, processing, playback, and the installers |
| [`pipeline/`](docs/services/pipeline.md) | Turning a recording into a transcript with speakers; the models' manifest; Ogg Opus |
| [`store/`](docs/services/store.md) | Meetings, speakers, voice profiles, segments, and the search index, in one SQLite file |
| [`mcp/`](docs/services/mcp.md) | The MCP server and its five tools |
| `protocol/` | Recorded fixtures of the protocol between the app and a companion |
| `reference/design/` | The frozen design, with one reference PNG per state for the screenshot tests |
| `spikes/` | The research spikes, kept as evidence in separate builds |

## Documentation

The documentation in [docs/](docs/README.md) is written for coding agents first. It is layered, and
every layer links into the code:

1. [The research](docs/research/research-architecture.md) covers what was verified and against what,
   the owner's decisions D1–D17, and the risks.
2. [The backlog](backlog.md) gives the order of work, with one file per item in `docs/backlog/`.
3. There is one document for each feature, screen and module, and one for each of the two contracts:
   the companion protocol and the MCP tools.

## Licence

pisar is MIT-licensed; see [LICENSE](LICENSE). Vendored code keeps its own licence:

- `pipeline/src/main/java/org/concentus/`: Concentus, a Java port of libopus, under BSD-3-Clause
  (`pipeline/src/main/resources/META-INF/concentus/LICENSE`).
- `reference/design/fonts/`: the typefaces, each with its OFL text beside it.
- `reference/design/vendor/`: React and ReactDOM under MIT, with the licence in their headers, and Babel
  standalone under MIT, in its `LICENSE` file.
- `reference/design/project/`: the toon-ui files, under MIT (`reference/design/LICENSE-toon-ui`).
