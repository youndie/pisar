# Backlog: from nine open questions to a notarized app

> Role of this document: the product backlog. **One file per item in
> [`docs/backlog/`](docs/backlog/)** — `B-NN-<slug>.md`. What lives here is the index (generated)
> and everything that is not an item: the goal, the stages, and the decisions.
>
> New item: copy [`docs/templates/backlog-item.md`](docs/templates/backlog-item.md), take the next
> free `B-NN`, and run `make fix` after editing.

## Goal

pisar records a call without joining it, turns it into a transcript that says who spoke, and serves
it to an agent over MCP, with nothing leaving the machine. On 2026-11-12 there is no code, and
[the research](docs/research/research-architecture.md) rests on nine questions that only a
measurement can answer. Three of them can stop the project. The backlog therefore puts every risk
before every feature: stage 0 ends with each question green, red or amber in writing, and only then
is anything built to last.

## Stages

A stage is a field on the item, not a directory. The brief had stage 0 close before stage 1 opened;
since research D17 the stages are built in order without waiting for the research verdicts.

| Stage id | Contents | Exit |
|---|---|---|
| `stage-0-risks` | One item per research question, the repository skeleton, the owner's confirmation of the thresholds | Every question is green, red or amber in writing |
| `stage-1-capture` | The companion, its protocol, recording to a file | A real call recorded end to end from the app |
| `stage-2-pipeline` | Transcription, diarization, voice profiles | A recorded call becomes a transcript with speakers |
| `stage-3-store-search` | The schema, full-text search, retention | A phrase from last week's call is found |
| `stage-4-mcp` | The tools, auth, client setup | RQ6's questions answered through the shipped tools |
| `stage-5-ui` | The screens per the design, with parity against the references | Every designed state has a passing screenshot test |
| `stage-6-ship` | jpackage, signing, notarization, updates | A notarized build installs and records on a clean Mac |
| `stage-7-windows` | Windows: the build and the tests, CI, a companion over WASAPI, the pipeline, the MSI | An MSI installs on a Windows machine and records a call, and CI builds and tests on Windows |
| `stage-8-live` | The live transcript: what it costs during a call, recognition while recording, MCP reading a meeting in progress, the recording screen | The owner reads a call's text while it runs, and an agent outside pisar follows it over MCP |

## Kill criteria

From the brief. Each stop is written into the research document as a refutation, with the
measurement that caused it.

| Trigger | Consequence |
|---|---|
| RQ1 red on process taps and on the ScreenCaptureKit fallback ([B-03](docs/backlog/B-03-rq1-capture.md)) | Stop. Without capture there is no product |
| RQ3 red ([B-05](docs/backlog/B-05-rq3-transcription-quality.md)) | Stop. Local transcription is not good enough, and cloud transcription breaks D5 |
| RQ4 red and the Accessibility fallback also fails ([B-06](docs/backlog/B-06-rq4-diarization-and-names.md)) | Stop, or re-scope to an unnamed transcript only on the owner's explicit decision |
| RQ2 red ([B-04](docs/backlog/B-04-rq2-packaging-and-permissions.md)) | Stop the JVM-shell architecture and reopen D2 as a deviation. Not a project kill |
| RQ7 finds a tool that meets every must-have ([B-09](docs/backlog/B-09-rq7-existing-tools.md)) | Pause before any code. The owner decides between adopting and building |

## Marks

`[ ]` open · `[~]` in progress · `[x]` done · `[?]` open question · `[-]` dropped

<!-- BEGIN INDEX -->

## Open (8)

| Task | | Priority | Size | Blocked by |
|---|---|---|---|---|
| [B-03](docs/backlog/B-03-rq1-capture.md) `[?]` | RQ1: a Swift companion captures a call through a process tap, microphone on its own channel | P0 | L | B-01 |
| [B-04](docs/backlog/B-04-rq2-packaging-and-permissions.md) `[?]` | RQ2: a jpackage-built, signed app gets both permission prompts under its own name | P0 | M | B-01, B-03 |
| [B-05](docs/backlog/B-05-rq3-transcription-quality.md) `[?]` | RQ3: transcription quality and speed on the owner's recordings | P0 | L | B-01, B-03 |
| [B-06](docs/backlog/B-06-rq4-diarization-and-names.md) `[?]` | RQ4: the transcript says who spoke, by name | P0 | L | B-01, B-03 |
| [B-08](docs/backlog/B-08-rq6-transcript-without-summary.md) `[?]` | RQ6: an agent answers "who decided what" from the transcript alone | P1 | M | B-05, B-06, B-07, B-11 |
| [B-11](docs/backlog/B-11-rq9-storage-and-search.md) `[?]` | RQ9: SQLite FTS5 from the JVM finds inflected Russian | P1 | M | B-01, B-05 |
| [B-25](docs/backlog/B-25-rq6-through-the-shipped-tools.md) `[ ]` | RQ6's twenty questions are answered through the shipped tools | P1 | S | B-08, B-23 |
| [B-85](docs/backlog/B-85-the-live-layers-edges-are-tested.md) `[ ]` | The live layer's edges are tested: the echo window, a line held for the call, the regions' first frame | P3 | S | - |

## Closed (77)

**One item per research question, the repository skeleton, the owner's confirmation of the thresholds**

- [B-01](docs/backlog/B-01-confirm-thresholds-and-defaults.md) `[x]` - The owner confirms the thresholds of RQ1–RQ9 and the open defaults
- [B-02](docs/backlog/B-02-repository-skeleton.md) `[x]` - Repository skeleton: five modules that build, and a gate that runs them
- [B-07](docs/backlog/B-07-rq5-mcp-in-process.md) `[x]` - RQ5: MCP over HTTP from inside the JVM app, on 127.0.0.1
- [B-09](docs/backlog/B-09-rq7-existing-tools.md) `[x]` - RQ7: what to take from existing tools, and whether one already does all of it
- [B-10](docs/backlog/B-10-rq8-toon-ui-and-appframe.md) `[x]` - RQ8: toon-ui and appframe on the desktop — no Material look, and 1,500 turns that scroll
- [B-32](docs/backlog/B-32-adopt-or-build.md) `[x]` - The owner decides: adopt Daisy, fork it, or build pisar
- [B-34](docs/backlog/B-34-pre-run-on-public-corpora.md) `[x]` - Pre-run RQ3 and RQ4 on public corpora: an early warning, not a verdict
- [B-54](docs/backlog/B-54-pre-run-on-podlodka.md) `[x]` - Pre-run RQ3 on Podlodka: spontaneous Russian with English terms

**The companion, its protocol, recording to a file**

- [B-12](docs/backlog/B-12-companion-protocol.md) `[x]` - The companion protocol: audio framing, control messages, events, a version handshake
- [B-13](docs/backlog/B-13-companion-capture.md) `[x]` - The companion captures the chosen source and the microphone as two channels
- [B-14](docs/backlog/B-14-app-records-a-call-to-a-file.md) `[x]` - The app launches the companion and records a call to a file
- [B-15](docs/backlog/B-15-silence-is-reported-not-recorded.md) `[x]` - Capture reports silence instead of recording nothing
- [B-16](docs/backlog/B-16-start-and-stop-from-the-app.md) `[x]` - Start and stop a recording from the window and from the menu bar
- [B-35](docs/backlog/B-35-the-panel-shows-and-edits.md) `[x]` - The panel shows two live levels, and the sheet picks the microphone
- [B-76](docs/backlog/B-76-ask-when-the-call-ends.md) `[x]` - When the call ends, pisar asks whether to stop the recording

**Transcription, diarization, voice profiles**

- [B-17](docs/backlog/B-17-transcription-pipeline.md) `[x]` - A recorded call becomes a transcript
- [B-18](docs/backlog/B-18-diarization-and-voice-matching.md) `[x]` - The transcript's segments carry a speaker
- [B-19](docs/backlog/B-19-voice-profiles.md) `[x]` - A named voice is recognised in the next meeting
- [B-36](docs/backlog/B-36-the-app-transcribes-what-it-records.md) `[x]` - The app transcribes what it records, and installs the model it needs
- [B-83](docs/backlog/B-83-echo-words-rule-drops-an-answer-in-a-dialogue.md) `[x]` - The echo rule by words may drop the owner's answer that reuses the other side's words

**The schema, full-text search, retention**

- [B-20](docs/backlog/B-20-schema-and-store.md) `[x]` - The store: meetings, segments, speakers, voice profiles, audio files
- [B-21](docs/backlog/B-21-full-text-search.md) `[x]` - A phrase from last week's call is found, inflected or not
- [B-22](docs/backlog/B-22-retention.md) `[x]` - Audio is deletable per meeting, and old audio expires
- [B-55](docs/backlog/B-55-recordings-as-ogg-opus.md) `[x]` - A processed recording keeps its audio as Ogg Opus at 96 kbit/s

**The tools, auth, client setup**

- [B-23](docs/backlog/B-23-mcp-read-tools.md) `[x]` - The MCP tools: list, get, transcript, search, speakers — read-only
- [B-24](docs/backlog/B-24-mcp-auth-and-client-setup.md) `[x]` - MCP auth, and a config snippet the user pastes into a client
- [B-37](docs/backlog/B-37-a-taken-mcp-port-leaks-its-bind-failure.md) `[x]` - A taken MCP port leaks Ktor's bind failure into whatever coroutine test runs next

**The screens per the design, with parity against the references**

- [B-26](docs/backlog/B-26-window-shell.md) `[x]` - The window: title bar, sidebar, split handle, two sizes
- [B-27](docs/backlog/B-27-design-parity-gate.md) `[x]` - A screenshot test per designed state, checked in CI
- [B-28](docs/backlog/B-28-freeze-design-and-references.md) `[x]` - Freeze the design in the repository and export one reference PNG per artboard
- [B-29](docs/backlog/B-29-desktop-components-home.md) `[x]` - Decide where the nine desktop components and the hover rule are built
- [B-33](docs/backlog/B-33-toon-ui-desktop-components.md) `[x]` - toon-ui ships the nine desktop components and the hover rule
- [B-38](docs/backlog/B-38-rq8-on-the-kits-transcript-turn.md) `[x]` - RQ8 re-run on the kit's own transcript turn: 1,500 turns still scroll
- [B-39](docs/backlog/B-39-the-apps-russian-in-the-kits-faces.md) `[x]` - The app's own Russian is set in the kit's faces, not the platform's fallback
- [B-40](docs/backlog/B-40-meeting-content.md) `[x]` - Meeting_Content: a meeting's transcript opens beside the sidebar
- [B-41](docs/backlog/B-41-library-states.md) `[x]` - Library: Content, Recording, SearchResults and NoResults
- [B-42](docs/backlog/B-42-meeting-processing.md) `[x]` - Meeting: Processing and Failed for a meeting not yet transcribed
- [B-43](docs/backlog/B-43-meeting-find.md) `[x]` - Meeting_Find: find in a meeting, the matches marked
- [B-44](docs/backlog/B-44-meeting-playback.md) `[x]` - Meeting: Playing and AudioDeleted
- [B-45](docs/backlog/B-45-meeting-speakers.md) `[x]` - Meeting: AddParticipant and ReassignTurn
- [B-46](docs/backlog/B-46-speakers-screen.md) `[x]` - Speakers: the people pisar knows by voice
- [B-47](docs/backlog/B-47-recording-drawn.md) `[x]` - Recording drawn to the design: the panel
- [B-48](docs/backlog/B-48-settings-drawn.md) `[x]` - Settings drawn to the design: Default, ModelDownloading, McpOff, McpOn, PermissionMissing
- [B-49](docs/backlog/B-49-onboarding.md) `[x]` - Onboarding: Welcome to TestCapture, and Denied
- [B-50](docs/backlog/B-50-menu-bar.md) `[x]` - The menu bar item drawn to the design: Idle, Recording, Processing
- [B-51](docs/backlog/B-51-meeting-voice-banners.md) `[x]` - Meeting: AutoNamed and UnnamedSpeakers — the banners over the transcript
- [B-52](docs/backlog/B-52-naming-sheet.md) `[x]` - Speakers_Naming: the sheet that names a voice
- [B-53](docs/backlog/B-53-setup-sheet.md) `[x]` - Recording's setup sheet drawn to the design: Setup, SetupNoSource, Starting, StartFailed
- [B-56](docs/backlog/B-56-voice-matching-stage-line.md) `[x]` - The processing panel's voice-matching line says what happens now that profiles exist
- [B-58](docs/backlog/B-58-naming-sheet-long-lines-and-fragment.md) `[x]` - «Кто это?» holds a long line on screen and plays the voice's fragment
- [B-59](docs/backlog/B-59-rename-a-meeting.md) `[x]` - A saved meeting can be renamed
- [B-73](docs/backlog/B-73-shortcuts-shown-and-not-bound.md) `[x]` - Two shortcuts the screens show do nothing: ⌘K for the search and ⌘⇧R for stop
- [B-75](docs/backlog/B-75-rename-while-processing.md) `[x]` - A recording renamed while it is processed keeps the new title
- [B-84](docs/backlog/B-84-settings-permissions.md) `[x]` - Settings: the permissions' section and PermissionMissing

**jpackage, signing, notarization, updates**

- [B-30](docs/backlog/B-30-signed-notarized-build.md) `[x]` - A build signed for this Mac installs and records here
- [B-31](docs/backlog/B-31-updates-keep-the-grant.md) `[x]` - An update keeps the permissions and the data
- [B-57](docs/backlog/B-57-open-the-repository.md) `[x]` - The repository can be made public: what stands in the way, audited
- [B-74](docs/backlog/B-74-first-public-release.md) `[x]` - The first public release: a GitHub release with the disk image and the MSI

**Windows: the build and the tests, CI, a companion over WASAPI, the pipeline, the MSI**

- [B-60](docs/backlog/B-60-gradle-build-on-windows.md) `[x]` - The Gradle build runs on Windows: a wrapper script, and the companion's tasks only where Swift is
- [B-61](docs/backlog/B-61-model-packages-unpack-on-windows.md) `[x]` - A model package unpacks on Windows: the system's tar is found, not assumed at /usr/bin/tar
- [B-62](docs/backlog/B-62-mcp-token-owner-only-on-windows.md) `[x]` - The MCP token is its owner's alone on Windows too
- [B-63](docs/backlog/B-63-app-tests-hold-on-windows.md) `[x]` - The app's tests hold on Windows: a path with a drive, and no executable bit
- [B-64](docs/backlog/B-64-screenshot-goldens-per-os.md) `[x]` - Screenshot goldens per OS: Windows draws its own glyph edges
- [B-65](docs/backlog/B-65-ci-on-windows.md) `[x]` - CI builds and tests on Windows, beside the macOS build
- [B-66](docs/backlog/B-66-companion-windows.md) `[x]` - companion-windows: WASAPI captures an application's sound or all of it, and the microphone, over protocol 0.2
- [B-67](docs/backlog/B-67-pipeline-on-windows.md) `[x]` - The pipeline runs on Windows: sherpa-onnx's win-x64 library, and the data under %LOCALAPPDATA%
- [B-68](docs/backlog/B-68-the-app-records-through-companion-windows.md) `[x]` - The app records through companion-windows: built with the app, found, launched
- [B-69](docs/backlog/B-69-words-and-shortcuts-on-windows.md) `[x]` - The app's words and shortcuts on Windows: no «этот Mac», Ctrl for ⌘, and the settings that exist
- [B-70](docs/backlog/B-70-msi-installs-and-records.md) `[x]` - An MSI installs pisar on Windows, and the installed app records a call
- [B-71](docs/backlog/B-71-mcp-snippet-in-the-platforms-monospace.md) `[x]` - The MCP address, token and snippet are set in the platform's monospace, so they wrap differently on Windows
- [B-72](docs/backlog/B-72-the-kits-search-hint-on-windows.md) `[x]` - The library's search hint is the kit's «⌘K», on Windows too

**The live transcript: what it costs during a call, recognition while recording, MCP reading a meeting in progress, the recording screen**

- [B-77](docs/backlog/B-77-rq10-live-recognition-load.md) `[x]` - RQ10: Parakeet keeps up with a call while it runs, on the testers' Mac, without hurting the call
- [B-78](docs/backlog/B-78-live-recognition-while-recording.md) `[x]` - The app recognizes each piece while the recording runs, and keeps that text for after stop
- [B-79](docs/backlog/B-79-mcp-reads-a-meeting-in-progress.md) `[x]` - MCP reads a meeting in progress, from a cursor, so an agent outside pisar can follow it
- [B-80](docs/backlog/B-80-recording-screen-shows-live-text.md) `[x]` - The recording screen shows the live text
- [B-81](docs/backlog/B-81-wait-for-lines-after-a-real-call.md) `[x]` - Whether get_live_transcript needs a waiting form, decided after an agent follows a real call
- [B-82](docs/backlog/B-82-live-microphone-lines-wait-for-the-next-speech.md) `[x]` - A live microphone line waits for the owner's next speech, and every line behind it waits too

<!-- END INDEX -->

## Decisions worth not re-litigating

**A research item closes by amending the research document.** The hypothesis becomes a fact or a
refutation in writing, at the place where it was stated, and the measurement is committed under
`docs/research/<rq>/` with its method and raw logs. An item closed by a sentence in a pull request
has left the research saying something nobody believes any more.

**The thresholds do not move after the first number.**
[B-01](docs/backlog/B-01-confirm-thresholds-and-defaults.md) blocks every measurement for that
reason. A result between green and red is amber, and the owner decides; it is not rounded.

**The items of stages 2 to 6 are seeds.** Each says which research question shapes it and is
blocked by that question's item. They are split and rewritten when their stage opens. Stage 5 in
particular gets one item per screen from the design's coverage table then, and one per desktop
component once [B-29](docs/backlog/B-29-desktop-components-home.md) says whose they are.

**RQ7 paused the project, and the owner lifted the pause the same day, 2026-11-12.**
[B-09](docs/backlog/B-09-rq7-existing-tools.md) found that Daisy meets every must-have, which is the
brief's pause trigger. The owner chose to build, with Daisy as a reference arm in RQ3 and RQ4
([B-32](docs/backlog/B-32-adopt-or-build.md)).

**The nine desktop components are toon-ui's.** [B-33](docs/backlog/B-33-toon-ui-desktop-components.md)
tracks them from here; the window shell waits on it.

**Build to the end, measure in use (research D17, 2026-11-12).** The owner chose to develop every
stage now and to answer the research questions on the built app. Implementation items no longer wait
on research items; RQ1–RQ4, RQ6 and RQ9 wait on the owner's calls, recordings and questions as
`question`. The kill criteria still hold when those measurements arrive. The layer documents of a
feature come with its first implementation item, from the draft branch `docs/feature-capture-call`
where they exist.

**Blocking is a fact, not a plan.** RQ2, RQ3 and RQ4 are blocked by RQ1 because they record through
its capture path. RQ7 is blocked by nothing, and it is the cheapest result that can stop the
project, so it runs first.

**Windows is the second OS (the owner, 2026-12-01).** A check on Windows 11 found the four Kotlin
modules building there, the tests failing only where they assume macOS, and nothing to capture or
transcribe with. The owner chose to port the product, not only the build: stage 7 holds it, from the
wrapper script ([B-60](docs/backlog/B-60-gradle-build-on-windows.md)) to an MSI that records a call
([B-70](docs/backlog/B-70-msi-installs-and-records.md)). The capture is a second companion speaking
the same protocol, as research D7 planned ([B-66](docs/backlog/B-66-companion-windows.md)). Linux
stays out.

**The live transcript is in (the owner, 2026-12-15).** It was «no» on 2026-11-12 (research §3). The
owner reopened it: pisar shows the text while a call runs and serves it over MCP, so that whatever
follows a meeting live is an agent outside pisar. It costs a measurement first
([B-77](docs/backlog/B-77-rq10-live-recognition-load.md)): whether Parakeet keeps up during a call on
the testers' Mac without the call noticing. The live layer reuses the pipeline's pieces and model; no
LLM and no write tool enter pisar.

**Not in this backlog, by the brief.** Summaries or any LLM inside the app; joining a call;
cloud processing, accounts, sync, telemetry; Linux beyond the capture interface; editing the
transcript text, translation, video, calendar, a mobile client; write tools over MCP; a stdio MCP
binary; documenting toon-ui or appframe themselves.
