# pisar — brief for docs-bootstrap

Nov 12, 2026 · @Pavel

## What this is

pisar (working name) is a macOS desktop app that records Zoom and Google Meet calls from the local machine without joining them. It transcribes and diarizes them locally, stores the result locally and serves it to agents over MCP. It does not summarise: the agent on the other end of MCP answers "who decided what" from the transcript.

This brief is the input for the `docs-bootstrap` skill on an empty repository. It gives the fixed decisions, the research questions with outcomes declared in advance, the kill criteria and the non-goals. Everything else is the skill's own procedure.

Nothing here is a verified fact. The repository has no code, and the "Leads" section lists what a preliminary chat found. Each lead is re-verified at an address before it enters the research document as a fact.

## Scope answers for step 0

The skill asks these before creating a file. The answers are the owner's.

| Question | Answer |
| --- | --- |
| Layout | `docs/` inside the single product repository |
| Greenfield or brownfield | Greenfield. Verifiable artefacts are Apple SDK headers, dependency jars at pinned versions, model cards and sibling repositories at a commit |
| Is there a client | Yes, a Compose Desktop app, so `screens/` exists |
| Research form | Permanent `docs/research/research-architecture.md` |
| Backlog form | `files`: one item per file in `docs/backlog/` |
| Language | English for documents, code, comments and commits |
| First coverage | Research and backlog first, then one feature end to end: `feature-capture-call` |

What already exists and counts as research material:

- This brief.
- The design brief: [pisar — бриф для Claude Design](https://claude.ai/artifact/3d34W9JVq91bgVqzXpHYce). It fixes the screen and state names.
- [youndie/toon-ui](https://github.com/youndie/toon-ui), the UI kit, and [youndie/appframe](https://github.com/youndie/appframe), the window shell candidate.
- `youndie/sborka` (build conventions) and `youndie/viddik` (screenshot parity) as candidates. Neither was read for this brief.

The `main` rule applies from the first commit. Research, the backlog and documents for modules that exist land on `main`. A feature, screen or endpoint that is not built is `status: draft` in an open pull request, or labelled *target* in the text.

## Fixed decisions

These are the owner's and go into research §2 with their reason and the rejected alternative. Research that contradicts one records a labelled *deviation from the brief*, never a quiet substitution.

| # | Decision | Why | Rejected |
| --- | --- | --- | --- |
| D1 | Capture from the local machine; never join the call | No bot in front of the participants; works for any call app | A meeting bot; the Zoom or Meet APIs |
| D2 | Kotlin/JVM app plus a Swift companion process for capture | The macOS tap API is Objective-C and Swift (lead L1); everything else stays portable | An all-Swift app; a Kotlin/Native companion (tap bindings unverified); JNI or FFM into Core Audio |
| D3 | The pipeline is transcription and diarization only. No summary, no LLM in the app | The MCP client is the reasoning model; a local LLM costs RAM and attributes speakers poorly | A local LLM summary; a cloud summary |
| D4 | The MCP server speaks HTTP inside the JVM process, on loopback only | One process owns the database; no JVM start per client | A separate stdio binary |
| D5 | All data stays local: no account, no telemetry, no network except model downloads | The recordings are other people's speech | Cloud transcription |
| D6 | The UI is Compose Desktop with toon-ui; appframe is the window shell candidate | The owner's kit and shell | Material |
| D7 | macOS first; capture sits behind an interface, so another OS is a new companion | The capture layer is the only OS-specific part | Cross-platform capture in the first version |
| D8 | Existing open-source tools are donors of parts, not a base to fork | The stack and the UI differ from all of them | Forking one; RQ7 may reopen this |
| D9 | Speaker names come from three sources: the microphone channel is the owner, enrolled voice profiles, manual naming | Diarization alone yields "Speaker 2" | Reading the call app's UI through Accessibility; kept as the RQ4 fallback |

## Research questions

Nine questions, each with its green and red outcome declared before any measurement. A result between the two is amber, and the owner decides.

The thresholds are proposals. The owner confirms or changes them before the first run; after that they do not move. Every measurement is committed under `docs/research/<rq>/` with its method and raw logs.

### RQ1. Capture

Can a Swift companion capture a call's audio through a Core Audio process tap, with the microphone as a separate channel?

- **Method:** the companion inside a signed app bundle; one real 30-minute call each for the Zoom app, Meet in Chrome and Meet in Safari; both channels written with timestamps.
- **Green:** all three sources captured; no gap longer than 50 ms; drift between the channels under 100 ms over 30 minutes; with permission revoked the companion reports silence within 10 s.
- **Red:** any source yields silence with permission granted, or the browser's audio process cannot be targeted.
- **Fallback before the kill:** ScreenCaptureKit audio, measured the same way.

### RQ2. Packaging and permission attribution

Does a jpackage-built, signed and notarized `.app` with the companion inside get the microphone and audio-capture prompts under its own name?

- **Green:** both prompts name the app; the grant survives an update signed with the same identity.
- **Red:** a prompt names `java` or the terminal, or the grant is lost on every update.

### RQ3. Transcription quality on the owner's recordings

Candidates: Parakeet TDT 0.6B v3, GigaAM v3, Whisper large-v3-turbo. Runtime candidate: sherpa-onnx through its Java or Kotlin API.

- **Method:** six 10-minute recordings taken through RQ1's capture path and hand-corrected: Russian with English terms, English, mixed. Word error rate per model and language, processing time and peak memory on the owner's Mac.
- **Green:** one configuration, possibly a model per language, with WER at most 12 % for Russian and 10 % for English, and a 60-minute call processed in at most 10 minutes.
- **Red:** the best Russian WER is above 20 %.

### RQ4. Diarization and names

Can the transcript say who spoke, by name?

- **Method:** four meetings of three to six speakers, hand-labelled. Diarization error rate on the call channel, the share of words attributed to the right named person, and recognition of an enrolled voice in a later meeting. Run once with headphones and once with loudspeakers, where remote voices leak into the microphone channel.
- **Green:** DER at most 15 % with headphones; at least 90 % of words attributed to the right person; an enrolled voice recognised in at least 9 of 10 later meetings.
- **Red:** DER above 30 %, or the loudspeaker case duplicates remote speech into the owner's channel with no working suppression.
- **Fallback before the kill:** the active speaker read from the call app's UI through Accessibility.

### RQ5. MCP in-process

Can the official Kotlin SDK serve MCP over HTTP from inside the JVM app on 127.0.0.1, and which transport and spec revision do current clients require?

- **Green:** tools called from Claude Code and from one other client; the server refuses a non-loopback peer, a wrong `Origin` and a wrong token.
- **Red:** the SDK at the pinned version lacks the transport the clients need.

### RQ6. Is a transcript enough without a summary?

This tests D3 and the tool design together.

- **Method:** five real meetings. Before the run the owner writes 20 questions with known answers, such as "who decided X" and "what did Y commit to". An agent answers through the MCP tools only.
- **Green:** at least 16 of 20 correct with the right person named.
- **Red:** 10 of 20 or fewer. The write-up says whether the misses came from diarization, from transcription or from the tools.

### RQ7. What to take from existing tools

Candidates: akou, Daisy, Transcripted, Mnemos, Meetily, Anarlog, AudioCap.

- **Method:** each repository read at a commit: licence, capture code, MCP tool list, speaker handling.
- **Outcome:** a table of part, donor, licence and verdict (take, reference, skip). A part is taken only under a permissive licence and when it separates cleanly.
- **Flag:** a tool that meets every must-have is reported before any code is written. The must-haves are no bot, local transcription and diarization including Russian, names across meetings, and MCP over HTTP.

### RQ8. toon-ui and appframe on the desktop

appframe's README says it is themed by Material 3, and toon-ui has no Material dependency. A transcript is also a long lazy list of drawn shapes.

- **Green:** the title bar carries toon-ui drawing with no Material look, or is replaced cheaply; scrolling a transcript of 1,500 turns keeps the 95th-percentile frame at or under 16.7 ms on the owner's Mac.
- **Red:** the 95th-percentile frame is above 33 ms with no fix short of dropping toon shapes from the reading area.

### RQ9. Storage and search

SQLite with FTS5 from the JVM, and Russian morphology in full-text search.

- **Method:** the owner writes 20 queries with inflected Russian words against stored transcripts.
- **Green:** the right segment is in the top five for at least 18 of 20.
- **Red:** 12 of 20 or fewer with every tokenizer tried.

## Kill criteria

Three outcomes stop the project, one stops the architecture and one pauses the work. Each stop is written into the research document as a refutation, with the measurement that caused it.

| Trigger | Consequence |
| --- | --- |
| RQ1 red on process taps and on the ScreenCaptureKit fallback | Stop. Without capture there is no product |
| RQ3 red | Stop. Local transcription is not good enough, and cloud transcription breaks D5 |
| RQ4 red and the Accessibility fallback also fails | Stop, or re-scope to an unnamed transcript only on the owner's explicit decision. The product cannot answer "who" |
| RQ2 red | Stop the JVM-shell architecture and reopen D2 as a deviation. Not a project kill |
| RQ7 finds a tool that meets every must-have | Pause before any code. The owner decides between adopting and building |

Proposed time box: two working days per question for RQ1 to RQ4. An overrun is reported with what is known so far, not continued silently.

## Leads to re-verify

Twelve claims from the preliminary chat on 2026-11-12. None is a fact yet: the left column is what was read, the right column is what the research document has to cite instead.

| # | Claim | Read in | Verify against |
| --- | --- | --- | --- |
| L1 | Core Audio process taps (`AudioHardwareCreateProcessTap`, `CATapDescription`) capture another process's output. One source says macOS 14.2, another 14.4 | [recall.ai](https://www.recall.ai/blog/core-audio-taps), [AudioCap](https://github.com/insidegui/AudioCap) | `CATapDescription.h` in the CoreAudio framework of the pinned Xcode SDK |
| L2 | A tap is read through an aggregate device that wraps it | [catap](https://awesome.ecosyste.ms/projects/github.com%2Fsbetko%2Fcatap) | Apple's documentation for capturing system audio with taps |
| L3 | A denied permission is silent and yields empty buffers; the bundle needs `NSAudioCaptureUsageDescription`; the grant goes to the launching app | [dev.to post](https://dev.to/nickdelv/2000-buffers-of-nothing-3i8), [Apple forum thread](https://developer.apple.com/forums/thread/825780), catap | The RQ1 and RQ2 experiments |
| L4 | sherpa-onnx has Java and Kotlin APIs and covers transcription, VAD, diarization and speaker identification | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | The repository at a tag and the contents of the published jar |
| L5 | Parakeet TDT 0.6B v3 has 600M parameters and covers 25 European languages including Russian | [a mirror of the model card](https://hug-proxy.pages.dev/NexaAI/parakeet-tdt-0.6b-v3-ane) | The model card at `nvidia/parakeet-tdt-0.6b-v3` |
| L6 | GigaAM v3's card reports an average WER of 8.4 % for its RNNT variant against 25.1 % for Whisper-large-v3; a Habr measurement did not confirm the gap on its own corpus | [ai-sage/GigaAM-v3](https://huggingface.co/ai-sage/GigaAM-v3), [Habr](https://habr.com/ru/articles/1042574/) | RQ3's own measurement |
| L7 | The official MCP Kotlin SDK is multiplatform and ships a server module with Ktor transports | [SDK documentation](https://kotlin.sdk.modelcontextprotocol.io) | The artefact at the pinned version |
| L8 | akou records the microphone and the call on separate channels; Daisy is Apache 2.0 and serves MCP on 127.0.0.1; Mnemos ships a standalone MCP binary; Meetily is MIT; Transcripted has speaker lookup | Directory listings, not the repositories | Each repository at a commit (RQ7) |
| L9 | appframe 0.3.0 is themed by Material 3, needs Java 21 and Compose Multiplatform 1.12, and lays an 8 dp resize strip over every window edge | `youndie/appframe` README | `youndie/appframe@<commit>` |
| L10 | toon-ui has 27 components and three themes, draws no hover states, and publishes `io.github.youndie:toon-core:0.1.0.<build>` with no release yet | `youndie/toon-ui` README, `CLAUDE.md`, `reference/design-system/README.md` | `youndie/toon-ui@<commit>` |
| L11 | FTS5's default tokenizer does not stem Russian | Memory, which is not a source | The SQLite FTS5 documentation and RQ9 |
| L12 | Other systems would capture through WASAPI loopback (Windows) and PipeWire (Linux) | Memory, which is not a source | Out of scope until a second OS is planned |

## Layer inventory

These are candidates for the layer documents: five modules, two contracts, seven features, seven screens. Research confirms or changes the split.

### Modules (`services/`)

| id | Responsibility | Stack |
| --- | --- | --- |
| `companion-macos` | Captures the call's audio and the microphone; streams PCM and events to the app; stores nothing | Swift |
| `pipeline` | Voice activity detection, transcription, diarization, voice matching | Kotlin/JVM over a native runtime |
| `store` | Meetings, segments, speakers, voice profiles, audio files, the full-text index | Kotlin/JVM, SQLite |
| `mcp` | The MCP server over HTTP on loopback | Kotlin/JVM, Ktor |
| `app` | The Compose Desktop UI, settings, lifecycle; launches the companion | Kotlin/JVM, toon-ui |

### Contracts (`api/`)

- **`endpoint-mcp-tools`** lists every tool with its auth tier. Candidates: `list_meetings`, `get_meeting`, `get_transcript`, `search_transcripts`, `list_speakers`. All are read-only in the first version.
- **Every returned segment** carries the meeting id, start and end time, the speaker id, the speaker's name or `unnamed`, and the text. Attribution is the product.
- **`endpoint-companion-protocol`** covers the audio framing, the control messages (start, stop, list sources), the events (`silent`, `deviceChanged`, `permissionDenied`) and the version handshake.

### Features (`features/`)

`feature-capture-call`, `feature-transcribe`, `feature-speakers`, `feature-library-and-search`, `feature-mcp-access`, `feature-onboarding-permissions`, `feature-retention`.

`feature-speakers` keeps three things apart. A participant is a named person in a meeting and may have no turns. A voice is a diarized cluster inside one meeting. A voice profile is an enrolled voice that carries across meetings. The user may list expected participants before or during a recording, and voices are matched to them after processing.

Scenarios are written as *target* until the code exists. Two that set the bar:

- **An agent finds who made a decision.** Given a stored meeting where a speaker named Anna says "переносим релиз на пятницу", when a client calls `search_transcripts` with "перенос релиза", then the result holds that segment with the name Anna, the meeting id and the start time.
- **Capture reports silence instead of recording nothing.** Given the audio-capture permission is denied, when a recording has run for 10 seconds, then the app is in `Recording_Silent` and no empty meeting is stored.

### Screens (`screens/`)

`Library`, `Recording`, `Meeting`, `Speakers`, `Settings`, `Onboarding`, `MenuBar`, with the states the design brief lists.

Each screen document carries a `design:` block (SPEC §3.2.1). `canvas` is the Claude Design project, `references` is the directory beside the screenshot goldens, and the stems are `<Screen>_<State>_<Theme>`.

### Quirks to seed

- Without headphones the microphone channel also holds the remote voices.
- A denied capture permission produces silence, not an error.
- A browser may play a call's audio from a helper process, not from the process the user sees. This is unverified and belongs to RQ1.
- A scrollbar flush with the window edge sits under appframe's resize strip.

## Backlog stages

Seven stages, risks first. Stage 0 closes before stage 1 opens, the repository skeleton excepted.

| Stage | Contents | Exit |
| --- | --- | --- |
| `stage-0-risks` | One item per research question, the repository skeleton, the gates | Every question is green, red or amber in writing |
| `stage-1-capture` | The companion, its protocol, recording to a file | A real call recorded end to end from the app |
| `stage-2-pipeline` | Transcription, diarization, voice profiles | A recorded call becomes a transcript with speakers |
| `stage-3-store-search` | The schema, full-text search, retention | A phrase from last week's call is found |
| `stage-4-mcp` | The tools, auth, client setup | RQ6's questions answered through the shipped tools |
| `stage-5-ui` | The screens per the design, with parity against the references | Every designed state has a passing screenshot test |
| `stage-6-ship` | jpackage, signing, notarization, updates | A notarized build installs and records on a clean Mac |

An item for a research question closes by amending the research document: the hypothesis becomes a fact or a refutation in writing.

## Non-goals

None of these is documented, researched or put in the backlog.

- Summaries, action items or any LLM inside the app.
- Joining a call, a bot, a plugin for a call app.
- Cloud processing, accounts, sync, telemetry.
- Windows and Linux. Only the capture interface boundary of D7 is in scope.
- Live captions during a call.
- Editing the transcript text, translation, video or screen capture, calendar integration, a mobile client.
- Write tools over MCP.
- A stdio MCP binary.
- Documenting toon-ui or appframe themselves; they are cited at a commit.

## Open questions for the owner

Nine questions. The brief runs on the defaults in the middle column until the owner answers.

| Question | Default taken | Affects |
| --- | --- | --- |
| The product's name | `pisar`, a placeholder | Repository, package, bundle id |
| Minimum macOS version | Whatever RQ1 needs, no lower than 14.4 | RQ1, packaging |
| Apple Silicon only | Yes | RQ3 timings, the native runtime |
| Languages RQ3 must pass | Russian and English | Model choice |
| Keep the raw audio | Yes, deletable per meeting | Storage size, playback, re-running the pipeline |
| Live transcript during a call | No | Pipeline shape, the `Recording` screen |
| MCP auth | A bearer token on loopback | `endpoint-mcp-tools`, client setup |
| Offer to record when a call starts | No, manual start only | The companion's events, the menu bar |
| Thresholds in RQ1 to RQ9 | As proposed | Confirm before the first measurement |
