# docs — pisar

pisar (a working name) is a desktop app for macOS and Windows that records calls from the local machine without
joining them, transcribes and diarizes them locally, and serves the transcripts to agents over MCP.
The documentation is layered; links run top to bottom.

```
[ Research (why the architecture is what it is) ]
                     │
[ Feature (what and why + BDD) ] ──▶ [ Client screen ]
                                        │
                                        ▼
                              [ API (contract, auth tier) ]
                                        │
                                        ▼
                              [ Service (a module: ownership, build) ]
```

| Layer | Directory | Answers | Source of truth |
|---|---|---|---|
| Research | `research/` | *why* it is built this way; what is verified, what is a hypothesis | the artefacts each fact names |
| Feature | `features/` | *what* the app does and *why*; BDD scenarios | this repository |
| Client | `screens/` | what the user sees: states, actions, navigation | this repository, the screen's code and the design |
| API | `api/` | the two contracts: the MCP tools and the companion protocol | the modules on both sides |
| Service | `services/` | the modules of this repository: what each owns, how it is built | this repository |

**`main` describes what exists.** On 2026-11-15 that is the research, the backlog and the product built
to the end (research D17): capture, transcription with speakers and voice profiles, the store with search
and retention, the MCP tools, the screens drawn to the design but Settings' permissions,
and a disk image for testers. What is left is measured on the owner's calls (research §4). A
feature, screen, contract or module that is not built is `status: draft` in an open pull request
(research D11); one partly built says, at its top, what exists, what is target and what has not been
observed in use (research D17).

**Backlog** — [backlog.md](../backlog.md): the index and the decisions; the items themselves are
one file each in [`backlog/`](backlog/), cited as `[B-03](backlog/B-03-rq1-capture.md)`.

## Building and releasing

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

**Mutation testing** of `:pipeline`: [kaputt](https://github.com/youndie/kaputt), applied by the Gradle
conventions. It changes the module's code one small step at a time and runs the tests against each
change; a change no test fails on is code the tests do not check. Not part of `build` or CI:

```bash
git fetch origin main
./gradlew :pipeline:mutationTest                                   # the lines changed since origin/main
./gradlew :pipeline:mutationTest -Pmutation.tests=LiveLinesTest    # against the named tests only
./gradlew :pipeline:mutationTest -Pmutation.since=<ref>            # the lines changed since <ref>
```

The report is `pipeline/build/reports/mutation-test/`. A survivor is either a test to write or a change
named as one no behaviour depends on (B-85).

### Releasing

A release starts when someone pushes a tag `v<version>` that matches `version` in `gradle.properties`:

1. CI builds the MSI on Windows, checks what it holds, and makes a draft release with the MSI attached
   ([release.yaml](../.github/workflows/release.yaml)).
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
| [`companion-macos/`](services/companion-macos.md) | The Swift process that taps the call and the microphone through Core Audio, and streams both to the app |
| [`companion-windows/`](services/companion-windows.md) | The same, over WASAPI process loopback, for Windows |
| [`app/`](services/app.md) | The window and the menu bar item, the recorder, processing, playback, and the installers |
| [`pipeline/`](services/pipeline.md) | Turning a recording into a transcript with speakers; the models' manifest; Ogg Opus |
| [`store/`](services/store.md) | Meetings, speakers, voice profiles, segments, and the search index, in one SQLite file |
| [`mcp/`](services/mcp.md) | The MCP server and its five tools |
| `protocol/` | Recorded fixtures of the protocol between the app and a companion |
| `reference/design/` | The frozen design, with one reference PNG per state for the screenshot tests |
| `spikes/` | The research spikes, kept as evidence in separate builds |

## Licences

pisar is MIT-licensed; see [LICENSE](../LICENSE). Vendored code keeps its own licence:

- `pipeline/src/main/java/org/concentus/`: Concentus, a Java port of libopus, under BSD-3-Clause
  (`pipeline/src/main/resources/META-INF/concentus/LICENSE`).
- `reference/design/fonts/`: the typefaces, each with its OFL text beside it.
- `reference/design/vendor/`: React and ReactDOM under MIT, with the licence in their headers, and Babel
  standalone under MIT, in its `LICENSE` file.
- `reference/design/project/`: the toon-ui files, under MIT (`reference/design/LICENSE-toon-ui`).

## Conventions

- **`id`** in the frontmatter is unique and equals the filename.
- Cross-layer links are ids in the frontmatter and ordinary markdown links in the body.
- One document, one entity. A feature spanning three modules is **one** file with three entries in
  `involved_services`.
- BDD scenarios are written from the code, not from memory. Until the code exists a scenario is
  marked *target*.
- **The primary consumer is a coding agent.** Every document carries code anchors, so that the
  reader reaches the code in one hop. Do not duplicate what lives in code; give the path. Something
  read outside this repository is cited as an address at a version or a commit:
  `owner/repo@<sha>!/path`, `group:artifact:version!/path`.
- Screen and state names are the design's: `<Screen>_<State>_<Theme>` names the artboard, the
  reference PNG and the screenshot fixture alike.
- Language: English, for documents, code, comments and commits.

## Templates

`templates/` holds a copy of the document templates, so the format travels with the repository.
Sections marked `<!-- optional -->` can be deleted.

## Checks

The repository's Makefile runs docs-bootstrap's checks at the version `.github/workflows/check.yaml`
pins, and CI runs the same targets:

```bash
pip install pyyaml
make check      # the gate, then the reports: what CI runs
make fix        # regenerate the backlog index, append missing coverage-map lines
make docs-against BASE=origin/main   # item numbers against the branch this one merges into
```

## Coverage map

The list below is **checked** against the files on disk: a document missing here, or an entry with
no file behind it, fails the check. The grouping and the descriptions are written by a person — the
machine only guards the membership.

### Research (1)

- [x] [research-architecture](research/research-architecture.md) — what was verified and against what (capture, the runtime and models, MCP, the kit and the shell, search), decisions D1–D17, eight risks, the fate of the brief's twelve leads

### Services (6/6)

- [x] [companion-macos](services/companion-macos.md) — the Swift capture process: the source list, the tap of the call, the microphone, the silence events
- [x] [companion-windows](services/companion-windows.md) — the C++ capture process for Windows: WASAPI process loopback and the microphone, over the same protocol
- [x] [app](services/app.md) — the Compose Desktop app: the window and the menu bar, the recorder, processing, playback, the screens, the bundle and the testers' image
- [x] [pipeline](services/pipeline.md) — a recording to a transcript with speakers: Parakeet v3, pyannote and TitaNet small; the models' manifest and store
- [x] [store](services/store.md) — one SQLite file: meetings, participants, speakers and their embeddings, segments, audio files, the search index
- [x] [mcp](services/mcp.md) — the MCP server on loopback and its five read-only tools

### Features (6)

Six of the seven the brief lists:

- [x] [feature-capture-call](features/feature-capture-call.md) — record a call's audio and the microphone as two channels without joining; silence is reported, not recorded
- [x] [feature-transcribe](features/feature-transcribe.md) — a recorded call becomes segments per channel, on the Mac, an hour in under ten minutes
- [x] [feature-speakers](features/feature-speakers.md) — the owner is the microphone, the call's voices are diarized, the microphone's echo of the call is dropped
- [x] [feature-library-and-search](features/feature-library-and-search.md) — meetings in one SQLite file, and a phrase found across them in any of its forms
- [x] [feature-mcp-access](features/feature-mcp-access.md) — agents read meetings, transcripts, speakers and search over MCP, read-only
- [x] [feature-retention](features/feature-retention.md) — a meeting deleted whole or its audio alone, nothing of it left behind; audio kept for good or for a chosen number of days

### Screens / flows (7)

Five of seven:

- [x] [screen-recording](screens/screen-recording.md) — the setup sheet and the recording panel, seven states, drawn to the design
- [x] [screen-menubar](screens/screen-menubar.md) — the menu bar item: its three glyphs, and the popover a click opens
- [x] [screen-onboarding](screens/screen-onboarding.md) — the first run: the permissions, the models and a sound check, all six states drawn
- [x] [screen-settings](screens/screen-settings.md) — sound, models, storage, MCP and the look, four of five states drawn; `PermissionMissing` target
- [x] [screen-library](screens/screen-library.md) — the window and its sidebar: meetings by day, the pinned recording, search; all five states drawn
- [x] [screen-meeting](screens/screen-meeting.md) — one meeting beside the library: the transcript, find, processing, the player, the speakers; the voice banners target
- [x] [screen-speakers](screens/screen-speakers.md) — the people and their voice profiles, and the sheet that names a voice

### API (2)

- [x] [endpoint-companion-protocol](api/endpoint-companion-protocol.md) — stdin/stdout frames between the app and the companion, every message, the recorded fixtures
- [x] [endpoint-mcp-tools](api/endpoint-mcp-tools.md) — the MCP server's transport, auth tier and five read-only tools
