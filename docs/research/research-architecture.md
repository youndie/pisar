---
id: research-architecture
title: pisar — architecture research
type: research
status: active
date: 2026-11-12
---

# Research: the architecture of pisar

pisar (a working name) is a macOS desktop app that records Zoom and Google Meet calls from the
local machine without joining them, transcribes and diarizes them locally, stores the result
locally and serves it to agents over MCP. It does not summarise. The niche is the combination: no
bot in the call, nothing leaves the machine, and the reader of the transcript is an agent that has
to be told *who* said a thing, not only what was said.

This document records **verified facts** (what was read in an SDK header, a published artefact, a
model card or a repository at a commit), **decisions taken**, and **risks**. Anything unverified is
marked as a hypothesis and says which backlog item settles it.

**There is no code.** On 2026-11-12 the repository holds this documentation and nothing else, so
every fact below is about something outside it, and every statement about pisar itself is a
decision or a *target*. Nine research questions with thresholds declared in advance stand between
this document and the first product code; their items are stage 0 of [the backlog](../../backlog.md).

Inputs, and what each was read as:

| Input | Where | Read as |
|---|---|---|
| The owner's brief, 2026-11-12 | `reference/brief/docs-bootstrap-brief.md` | Decisions D1–D9, the research questions and their thresholds, the kill criteria, the non-goals. Its twelve leads are claims, not facts |
| The design brief and its addendum, 2026-11-12 | Claude Design project `fc2c88bc-3b5a-4dc2-a976-c589ef695d0b`, files *uploads/pisar - бриф для Claude Design.md* and *uploads/pisar-brief-addendum.md* | The vocabulary of screens, states and events |
| The design project itself | the same project, its *README.md* | What is drawn: the coverage table and the designer's own deviations |

The brief links the design brief as a document at claude.ai; what was read here is the copy
uploaded into the design project. The two were not compared.

---

## 1. Verified facts

### 1.1 Capture: Core Audio process taps

Verified against the macOS SDK of Xcode 27.0 (build 27A266a) — `MacOSX27.0.sdk`, written below as
`$SDKROOT`, the path `xcrun --sdk macosx --show-sdk-path` prints — on macOS 27.0.1, and against
Apple's article
[Capturing system audio with Core Audio taps](https://developer.apple.com/documentation/coreaudio/capturing-system-audio-with-core-audio-taps)
as served on 2026-11-12.

| Fact | Where verified |
|---|---|
| `AudioHardwareCreateProcessTap` and `AudioHardwareDestroyProcessTap` are available from macOS 14.2 and on no other platform | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardwareTapping.h:43-54` |
| `CATapDescription` exists from macOS 12.0. It describes "a tap object that contains an input stream", a mix of the output of the listed processes. It is built as a stereo or mono mixdown of a list of processes, as a global tap that excludes a list of processes, or for one stream of one device | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h:44-111` |
| A tap names processes by the `AudioObjectID` of their process object, not by pid. The HAL lists process objects and translates a pid into one | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h:125-129`, `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardware.h:633-634` |
| A process object says whether it is running output or input right now | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardware.h:1977-1978` |
| From macOS 26.0 a tap can name processes by bundle id, and can restore a tapped process by bundle id when it exits and starts again | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h:131-136`, `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h:162-167` |
| A tap can be private to the process that created it. Its mute behaviour defaults to unmuted: the tapped process keeps playing to the user | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h:20-34`, `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h:156-173` |
| A tap is read as an input of a HAL aggregate device: the tap's UID is put into the aggregate device's tap list. A sub-tap has drift-compensation keys of its own | Apple's article, sections "Create a tap and an aggregate device" and "Add a tap to an aggregate device"; `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardware.h:1627`, `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardware.h:1887-1895` |
| An aggregate device can wait to start until a tapped process produces its first audio, and must then be private | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardware.h:1628-1640` |
| The app bundle needs `NSAudioCaptureUsageDescription` in its Info.plist. The system asks for permission the first time recording starts from an aggregate device that contains a tap. The sample asks for macOS 14.2 or later | Apple's article, section "Configure the sample code project" |
| ScreenCaptureKit captures audio from macOS 13.0 (`capturesAudio`, `excludesCurrentProcessAudio`) and the microphone from macOS 15.0 (`captureMicrophone`) | `$SDKROOT/System/Library/Frameworks/ScreenCaptureKit.framework/Headers/SCStream.h:315-385` |

**Consequence 1 — the floor is 14.2 by the header.** The brief's lead L1 gave "14.2, another source
says 14.4". The declaration says 14.2 and nothing that was read says 14.4. The owner's default
("whatever RQ1 needs, no lower than 14.4") therefore stands as a choice, not as a requirement of
the API.

**Consequence 2 — the source list of `Recording_Setup` has an API.** "Applications that are playing
sound now" is the list of process objects whose running-output property is true. The companion's
`list sources` message is that list, and a source's identity on the wire is a process object, so it
dies with the process.

**Consequence 3 — the browser helper is the first thing RQ1 measures.** A tap holds process objects.
If a browser plays a call from a helper process, a tap on the process the user sees is silent
*with permission granted*, which is exactly RQ1's red outcome. Two ways out exist on paper: tap by
bundle id (macOS 26.0 and later only), or enumerate the process objects and include every one that
belongs to the browser. *Hypothesis:* at least one of them captures Meet in Chrome and in Safari.
Checked in [B-03](../backlog/B-03-rq1-capture.md).

**Consequence 4 — one clock for both channels is plausible.** *Hypothesis:* an aggregate device
holding the tap and the microphone as a sub-device, with drift compensation on, delivers both
channels on one clock, which is what RQ1's 100 ms drift threshold needs. The keys exist; whether a
microphone and a tap can share an aggregate device is not stated in anything read. Checked in
[B-03](../backlog/B-03-rq1-capture.md).

**Consequence 5 — the fallback changes more than the capture code.** ScreenCaptureKit audio exists
from 13.0 and its microphone from 15.0. *Hypothesis:* it asks for the screen-recording permission,
not for audio capture, so `Onboarding_SystemAudio`, `Onboarding_Denied` and
`Settings_PermissionMissing` would describe a different system dialog. If RQ1 falls back to it, the
design is told before any screen is built.

**Not verified here.** That a denied permission yields silent buffers and no error, and that the
grant is attributed to the launching app (lead L3). Both are behaviour, not declarations:
[B-03](../backlog/B-03-rq1-capture.md) and [B-04](../backlog/B-04-rq2-packaging-and-permissions.md).

### 1.2 The native runtime and the models

Verified against `k2-fsa/sherpa-onnx` at tag `v2.0.1` (commit `af2d8d8`, released 2026-10-26), the
assets of that release, and three model cards at a commit.

| Fact | Where verified |
|---|---|
| The release publishes a JVM jar of 192,880 bytes and 241 classes, and a separate jar of native libraries per platform; `osx-aarch64` is 9.4 MB | assets `sherpa-onnx-jvm-2.0.1.jar` and `sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar` of [release v2.0.1](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.1) |
| The jar holds offline recognition with transducer and Whisper model configurations, voice activity detection, offline speaker diarization, a speaker embedding extractor and a speaker embedding manager | `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/OfflineRecognizer.class`, `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/OfflineTransducerModelConfig.class`, `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/OfflineWhisperModelConfig.class`, `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/Vad.class`, `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/OfflineSpeakerDiarization.class`, `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/SpeakerEmbeddingExtractor.class`, `sherpa-onnx-jvm-2.0.1.jar!/com/k2fsa/sherpa/onnx/SpeakerEmbeddingManager.class` |
| The jar holds no Kotlin class. The Kotlin API is 23 source files in the repository and is not a published artefact | listing of the jar; `k2-fsa/sherpa-onnx@v2.0.1!/sherpa-onnx/kotlin-api/` |
| The repository's licence is Apache-2.0 | GitHub's licence field for `k2-fsa/sherpa-onnx`, read 2026-11-12 |
| Converted packages exist for all three transcription candidates: Parakeet TDT 0.6B v3 as `int8` only (487 MB), GigaAM v3 as transducer and CTC, each with and without punctuation (163–170 MB), Whisper turbo (564 MB) | assets of release tag [`asr-models`](https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models): `sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2`, `sherpa-onnx-nemo-transducer-giga-am-v3-russian-2025-12-16.tar.bz2`, `sherpa-onnx-nemo-ctc-giga-am-v3-russian-2025-12-16.tar.bz2`, `sherpa-onnx-whisper-turbo.tar.bz2` |
| Diarization and speaker-embedding models are published the same way: a pyannote segmentation package of 7 MB, and embedding models of 26–220 MB | assets of release tags [`speaker-segmentation-models`](https://github.com/k2-fsa/sherpa-onnx/releases/tag/speaker-segmentation-models) and [`speaker-recongition-models`](https://github.com/k2-fsa/sherpa-onnx/releases/tag/speaker-recongition-models) (the tag is spelled that way) |
| Parakeet TDT 0.6B v3 has 600 million parameters, lists 25 languages including Russian, is licensed CC BY 4.0, and transcribes "up to 24 minutes" with full attention or up to 3 hours with local attention, both stated for an A100 | [model card at `541d1f9`](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v3/blob/541d1f99c6b0c3cd0b11a95167540bb8edefd82b/README.md) |
| GigaAM v3 has 220–240 million parameters, is pretrained on Russian speech, lists `ru` and `en`, and is licensed MIT. Its card reports an average WER of 9.2 % (CTC) and 8.4 % (RNN-T) against 25.1 % in a column headed "Whisper" | [model card at `ec1dc1f`](https://huggingface.co/ai-sage/GigaAM-v3/blob/ec1dc1f01d0d627ab2c0d3acc1e235702300d95e/README.md) |
| Whisper large-v3-turbo is multilingual and licensed MIT | [model card at `41f01f3`](https://huggingface.co/openai/whisper-large-v3-turbo/blob/41f01f3fe87f28c78e2fbf8b568835947dd65ed9/README.md) |

**Consequence 1 — one native dependency covers the whole pipeline.** Voice activity detection, all
three transcription candidates, diarization and voice matching are in one jar plus one native
library. `pipeline` wraps the Java API of that jar. The Kotlin API is not vendored: it is source
that nobody publishes, and a copy would be ours to keep in step.

**Consequence 2 — RQ3 measures the converted model, not the card's.** Parakeet is available to this
runtime only quantized to `int8`. A WER from the card says nothing about that file, so RQ3's numbers
are the only ones that count, as the brief already says for GigaAM (lead L6).

**Consequence 3 — "a model per language" is the likely shape, and it needs a router.** GigaAM is a
Russian model, Parakeet covers 25 languages. If RQ3 ends with one model per language, something has
to choose the language per meeting or per segment, and mixed Russian–English speech is the case
that decides which. RQ3's write-up says how the choice is made, not only which models passed.

**Consequence 4 — a long call is cut before it is transcribed.** The 24-minute figure is for a
GPU with 80 GB. A 60-minute call goes through voice activity detection and is transcribed in
segments; peak memory is one of RQ3's three measured figures for this reason.

**Consequence 5 — model downloads are the only network traffic (D5), and they are large.** Between
163 MB and 564 MB per transcription model, plus diarization models. The downloads need a manifest
with a size and a checksum per file, and `Onboarding_ModelDownload` and `Settings_ModelDownloading`
show real progress over minutes. Parakeet's CC BY 4.0 asks for attribution, so the app has a place
that names its models.

**Not verified here.** Whether the runtime is published under a Maven coordinate (a search of
Maven Central for the name returned nothing, which proves little); what the native jar contains;
how long any model takes on the owner's Mac. The Mac this document was written on is a
MacBookAir10,1, Apple M1, 16 GB: RQ3's stand is pinned in its own item.

### 1.3 MCP inside the JVM process

Verified against the artefacts of `io.modelcontextprotocol:kotlin-sdk` 0.16.0 on Maven Central
(metadata last updated 2026-10-27).

| Fact | Where verified |
|---|---|
| The SDK is published as `kotlin-sdk-core`, `-client`, `-server` and `-testing`, each for the JVM, JS, wasm and native targets | listing of [the group directory on repo1](https://repo1.maven.org/maven2/io/modelcontextprotocol/) |
| The server module ships four transports: streamable HTTP, SSE, stdio and WebSocket | `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/server/StreamableHttpServerTransport.class`, `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/server/SseServerTransport.class`, `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/server/StdioServerTransport.class`, `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/server/WebSocketMcpServerTransport.class` |
| It mounts on a Ktor application: `mcp`, `mcpStreamableHttp` and `mcpStatelessStreamableHttp`, each taking lists of allowed hosts and allowed origins | `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/server/KtorServerKt.class`, `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/server/DnsRebindingProtectionConfig.class` |
| It depends on Ktor server 3.5.2 (core, SSE, WebSockets, content negotiation) and on kotlin-stdlib 2.4.21 | `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/kotlin-sdk-server-jvm-0.16.0.pom` |
| The core module names four protocol revisions: 2024-11-05, 2025-03-26, 2025-06-18 and 2025-11-25 | `io.modelcontextprotocol:kotlin-sdk-core-jvm:0.16.0!/io/modelcontextprotocol/kotlin/sdk/types/CommonKt.class` |

**Consequence 1 — RQ5's red outcome is excluded at the level of the artefact.** The transport D4
needs is in the pinned version. What RQ5 still has to show is behaviour: two real clients calling
tools, and the three refusals.

**Consequence 2 — two of the three refusals have machinery, the third is ours.** Host and origin
validation are parameters of the mount. A bearer token is not part of anything in that listing, so
it is a Ktor concern, and it is checked on the route that mounts MCP — before the SDK sees the
request — not inside a tool handler, where a new tool can forget it. Refusing a non-loopback peer
is the bind address: the connector listens on 127.0.0.1 and nowhere else.

**Consequence 3 — the SDK sets a floor for the build.** kotlin-stdlib 2.4.21 and Ktor 3.5.2 arrive
transitively. The repository skeleton ([B-02](../backlog/B-02-repository-skeleton.md)) checks that
the compiler the build conventions bring is not older than the standard library the SDK pulls.

### 1.4 The UI kit, the window shell and the design

Verified against `youndie/toon-ui` at `e61604e`, `youndie/appframe` at `4a305ac` (both the heads of
`main` on 2026-11-12) and the design project's *README.md*.

| Fact | Where verified |
|---|---|
| toon-ui has built all 27 components of its design and four of its own, has three themes, has no Material dependency, targets the desktop JVM, Android, iOS and wasm, and publishes `io.github.youndie:toon-core:0.1.0.<build>` with no release | `youndie/toon-ui@e61604e!/README.md:5-110` |
| The newest published build is `0.1.0.13`, of 2026-11-09 | [maven-metadata.xml](https://reposilite.kotlin.website/snapshots/io/github/youndie/toon-core/maven-metadata.xml), read 2026-11-12 |
| The kit is mobile-first: one 1280 × 800 desktop reference layout, no hover states | `youndie/toon-ui@e61604e!/reference/design-system/README.md:56` |
| None of the nine desktop components the design adds exists in the kit: title bar, sidebar, split handle, scrollbar, transcript turn, speaker sticker, level meter, record button, search field | listing of `youndie/toon-ui@e61604e!/toon-core/src/commonMain/` |
| appframe exposes Material 3 as an API dependency. Its title bar takes its colours as parameters whose defaults come from `MaterialTheme`, and sets its title in a Material typography style | `youndie/appframe@4a305ac!/appframe/build.gradle.kts:37-44`, `youndie/appframe@4a305ac!/appframe/src/desktopMain/kotlin/io/github/youndie/appframe/TitleBar.kt:59-60`, `youndie/appframe@4a305ac!/appframe/src/desktopMain/kotlin/io/github/youndie/appframe/TitleBar.kt:176` |
| `AppFrame` has an `actions` slot in the title bar, a `style`, and `resizeBorder`, 8 dp by default, which is the thickness of the resize strip Compose lays over every edge of the undecorated window | `youndie/appframe@4a305ac!/appframe/src/desktopMain/kotlin/io/github/youndie/appframe/AppFrame.kt:89-118` |
| appframe 0.3.0 is on Maven Central and asks for Java 21 and Compose Multiplatform 1.12 | `youndie/appframe@4a305ac!/README.md:44-53` |
| The design holds 41 states of seven screens in three themes; Library, Recording and Meeting are also drawn at 960 × 600; 189 artboards, named by the scheme of the brief | design project *README.md*, "Таблица покрытия" |
| The design adds the nine components, a hover and focus rule, twelve icons and its own Cyrillic font pairs, and leaves three things undone: the state sheets of the nine components, the frames of the eight events, the icon page | design project *README.md*, "Что добавлено", "Отступления от брифа и допущения" |

**Consequence 1 — the state vocabulary is the addendum's, not the first brief's.** The owner's brief
says the screens carry "the states the design brief lists". That list changed on the same day: 34
states became 41, and `Recording_Ready` became `Recording_Setup`. Screen documents take their states
from the addendum and the design's coverage table. The brief's own scenario uses
`Recording_Silent`, which both lists have.

**Consequence 2 — stage 5 is more than screens.** *(An addition to the brief's stage table.)* The
brief's stage 5 is "the screens per the design". The screens are assembled from nine components and
a hover rule that the kit does not have. They are work of their own, and where they are built is
the owner's call: [B-29](../backlog/B-29-desktop-components-home.md).

**Consequence 3 — RQ8 has two separable halves.** Material is on the classpath as soon as appframe
is; the question is whether it reaches the screen. The title bar's colours are parameters, so the
first half of RQ8 is whether those parameters and the `actions` slot are enough for the design's
title bar with no `MaterialTheme` in the tree. The second half, scrolling 1,500 turns, does not
depend on appframe at all.

**Consequence 4 — the fonts are a parity risk before any screen is drawn.** The designer had no
access to the kit's repository and chose Cyrillic pairs alone. If the kit's pairs differ, every
reference PNG with Russian text differs from the app by its typeface. The pairs are compared before
references are exported: [B-28](../backlog/B-28-freeze-design-and-references.md).

**Consequence 5 — the 8 dp rule is already in the design.** The design brief forbids content closer
than 8 dp to the window edge, which is the resize strip's default thickness. A scrollbar flush with
the edge is a defect of a screen, not of the shell.

### 1.5 Storage and search

Verified against [the SQLite FTS5 documentation](https://www.sqlite.org/fts5.html) as served on
2026-11-12 (last modified 2026-11-11; the site's current release is 3.54.1).

| Fact | Where verified |
|---|---|
| FTS5 has four built-in tokenizers: `unicode61` (the default), `ascii`, `porter` and `trigram` | the FTS5 documentation, section 4.3 "Tokenizers" |
| `porter` wraps another tokenizer and stems; the algorithm "is designed for use with English language terms only" | section 4.3.3 "Porter Tokenizer" |
| `trigram` indexes every sequence of three characters, for substring matching | section 4.3.4 "The Trigram Tokenizer" |
| A custom tokenizer can be written against the FTS5 API | section 4.3, last paragraph |

**Consequence — lead L11 holds, and RQ9 has a short list.** Nothing built in stems Russian, so
"перенос релиза" does not find "переносим релиз" by default. That query is the first acceptance
scenario of the product. The candidates for RQ9, cheapest first: `unicode61` with prefix queries
built from a stemmed query; `trigram`; a second indexed column holding text stemmed in Kotlin at
write time. A custom tokenizer is last, because it is native code loaded into the database driver.

**Not verified here.** Which JDBC driver, and whether its SQLite is built with FTS5:
[B-11](../backlog/B-11-rq9-storage-and-search.md).

### 1.6 What became of the twelve leads

| Lead | Now | Where |
|---|---|---|
| L1 process taps capture another process's output | Fact; the version is 14.2 | §1.1 |
| L2 a tap is read through an aggregate device | Fact | §1.1 |
| L3 denied permission is silent; usage description; grant goes to the launcher | The usage-description key is a fact. Silence and attribution are hypotheses | §1.1; [B-03](../backlog/B-03-rq1-capture.md), [B-04](../backlog/B-04-rq2-packaging-and-permissions.md) |
| L4 sherpa-onnx has Java and Kotlin APIs and covers the pipeline | Fact, with a correction: only the Java API is published | §1.2 |
| L5 Parakeet TDT 0.6B v3: 600M parameters, 25 languages, Russian | Fact | §1.2 |
| L6 GigaAM v3's card: 8.4 % against 25.1 % | Fact about the card. The Habr measurement was not re-read; RQ3 measures | §1.2; [B-05](../backlog/B-05-rq3-transcription-quality.md) |
| L7 the MCP Kotlin SDK is multiplatform with Ktor transports | Fact | §1.3 |
| L8 what akou, Daisy, Mnemos, Meetily and Transcripted do | Hypothesis; no repository was read | [B-09](../backlog/B-09-rq7-existing-tools.md) |
| L9 appframe: Material 3, Java 21, Compose 1.12, the 8 dp strip | Fact | §1.4 |
| L10 toon-ui: 27 components, three themes, no hover, no release | Fact | §1.4 |
| L11 FTS5 does not stem Russian | Fact | §1.5 |
| L12 other systems capture through WASAPI and PipeWire | Not looked at; out of scope until a second OS is planned | — |

---

## 2. Decisions

D1–D9 are the owner's, from the brief. Research that contradicts one records a labelled *deviation
from the brief*; none does so far.

### D1. Capture from the local machine; never join the call

Why: no bot in front of the participants, and it works for any call app.
Rejected: a meeting bot; the Zoom and Meet APIs.

### D2. A Kotlin/JVM app plus a Swift companion process for capture

Why: the tap API is Objective-C and Swift (§1.1), and everything else stays portable.
Rejected: an all-Swift app; a Kotlin/Native companion, whose bindings to the tap API nobody has
verified; JNI or FFM into Core Audio.
The price: two processes and a protocol between them, and a permission prompt that has to name the
app and not the JVM. RQ2 red stops this architecture and reopens the decision.

### D3. The pipeline is transcription and diarization only; no summary, no LLM in the app

Why: the MCP client is the reasoning model. A local LLM costs memory and attributes speakers poorly.
Rejected: a local LLM summary; a cloud summary.
The price: the transcript alone has to be enough to answer "who decided what". RQ6 tests exactly
that.

### D4. The MCP server speaks HTTP inside the JVM process, on loopback only

Why: one process owns the database, and no JVM starts per client.
Rejected: a separate stdio binary.
Supported by §1.3: the transport is in the SDK.

### D5. All data stays local

No account, no telemetry, no network except model downloads. Why: the recordings are other people's
speech. Rejected: cloud transcription. RQ3 red therefore stops the project instead of moving
transcription to a service.

### D6. The UI is Compose Desktop with toon-ui; appframe is the window shell candidate

Why: the owner's kit and shell. Rejected: Material.
The price, from §1.4: nine components and a hover rule to build, and Material on the classpath
through the shell.

### D7. macOS first; capture sits behind an interface

Why: the capture layer is the only OS-specific part, so another OS is a new companion.
Rejected: cross-platform capture in the first version.

### D8. Existing open-source tools are donors of parts, not a base to fork

Why: the stack and the UI differ from all of them. Rejected: forking one. RQ7 may reopen this: a
tool that meets every must-have pauses the work before any code.

### D9. Speaker names come from three sources

The microphone channel is the owner; enrolled voice profiles; manual naming. Why: diarization alone
yields "Speaker 2". Rejected: reading the call app's UI through Accessibility, kept as RQ4's
fallback.

### D10. Documentation: `docs/` in the product repository, in English, research first

The owner's answers to the layout questions, recorded so they are not asked again: one repository;
greenfield; a client exists, so `screens/` does; the permanent form of research; one file per
backlog item; English for documents, code, comments and commits; first coverage is research, the
backlog, then `feature-capture-call` across every layer.

### D11. `main` carries research and the backlog; an unbuilt layer document is a draft in a pull request

Why: `main` describes what exists. A feature, screen or endpoint with no code behind it is
`status: draft` and lives in an open pull request, where it is the assignment for the items that
build it. Rejected: `status: active` with every line marked *target*, which is how a project
without code can keep its layer documents on `main`; the brief chose the pull request.

### D12. The thresholds are frozen before the first measurement

Every research question has its green and red outcome in the brief. They are proposals until the
owner confirms them in [B-01](../backlog/B-01-confirm-thresholds-and-defaults.md); after that they
do not move, and a result between green and red is amber and the owner's to decide. Each measurement
is committed under `docs/research/<rq>/` with its method and raw logs.

---

## 3. Risks and open questions

**Risk 1. The call's audio comes from a process the user did not pick.** A tap on the visible
browser process records silence while everything looks granted. Mitigation: the companion resolves
a chosen source to every process object of that application, by bundle id where the system allows
it; the setup sheet keeps "all system sound" as an explicit choice; and silence is detected rather
than assumed away (risk 2). Open: which of the two resolutions works, per browser — RQ1.

**Risk 2. A denied capture permission is silence, not an error.** The app would store an empty
meeting and report success. Mitigation: the companion watches the level of the call channel and
sends `silent` after 10 s of a flat level; the app moves to `Recording_Silent`, which leads to the
permission check, and a recording that never left silence stores no meeting. Onboarding ends with
`Onboarding_TestCapture`, where the user sees both levels move before the first real call.

**Risk 3. The permission prompt names `java`.** A JVM launched by jpackage's launcher starts a
Swift helper; which of the three the system holds responsible decides the name in the prompt and
whether a grant survives an update. Mitigation: RQ2 is measured on a signed and notarized bundle
before any pipeline code is written, and its red outcome reopens D2 instead of being worked around.

**Risk 4. Without headphones the microphone hears the call.** Remote voices then appear in both
channels, the owner's channel attributes them to the owner, and the transcript says the owner said
everything. Mitigation: RQ4 runs once with loudspeakers; its red outcome includes "no working
suppression". Candidates for the suppression, none verified: echo cancellation on the microphone
path in the companion; dropping microphone segments that coincide in time with call segments and
match them by voice.

**Risk 5. The two channels drift, or lose buffers, and nothing shows it.** Diarization and "me
versus them" both depend on the channels lining up. Mitigation: every audio frame on the companion
protocol carries a sample counter and a host timestamp per channel, so the app sees a gap as a gap
and records it with the meeting, instead of writing a file that is quietly short.

**Risk 6. The MCP port is reachable by anything on the machine.** A web page in a browser can
address 127.0.0.1. Mitigation: the connector binds to loopback only; the mount validates `Host` and
`Origin`; a bearer token is checked on the route (§1.3). The tools are read-only in the first
version, so the worst case is disclosure, which for recordings of other people is still the whole
risk.

**Risk 7. The kit's fonts and the design's fonts differ.** Mitigation: §1.4, consequence 4 — the
pairs are compared before a single reference is exported.

**Risk 8. Stage 0 has no end.** Nine questions, four of them needing real calls and hand-labelled
recordings. Mitigation: the brief's time box of two working days per question for RQ1–RQ4; an
overrun is reported with what is known, not continued silently, and each item closes by amending
this document.

**Open questions for the owner.** The brief runs on defaults until these are answered; they are
collected in [B-01](../backlog/B-01-confirm-thresholds-and-defaults.md).

| Question | Default taken | Affects |
|---|---|---|
| The product's name | `pisar`, a placeholder | repository, package, bundle id |
| Minimum macOS version | whatever RQ1 needs, no lower than 14.4 (the API's own floor is 14.2, §1.1) | RQ1, packaging |
| Apple Silicon only | yes | RQ3 timings, the native runtime |
| Languages RQ3 must pass | Russian and English | model choice |
| Keep the raw audio | yes, deletable per meeting | storage size, playback, re-running the pipeline |
| Live transcript during a call | no | pipeline shape, the `Recording` screen |
| MCP auth | a bearer token on loopback | the MCP contract, client setup |
| Offer to record when a call starts | no, manual start only | the companion's events, the menu bar |
| Thresholds in RQ1–RQ9 | as proposed | confirmed before the first measurement |
| Licence, and whether the repository is public | not decided; nothing is published | the repository, what may be cited in it |
| Where the nine desktop components are built | not decided | [B-29](../backlog/B-29-desktop-components-home.md) |

**Open question, not in the brief.** The people on the call are not told they are being recorded;
that is what "no bot" means. Whether the app says anything about consent, at onboarding or at the
start of a recording, is not in the design and not in the brief. Not researched; raised here so
that it is a decision and not an omission.

---

## 4. What happens next

The order of work and the acceptance criteria live in [the backlog](../../backlog.md). Stage 0
closes before stage 1 opens, the repository skeleton excepted.

The first three steps, because everything else waits on them:

1. [B-01](../backlog/B-01-confirm-thresholds-and-defaults.md) — the owner confirms the thresholds
   and the defaults. No measurement starts before it.
2. [B-09](../backlog/B-09-rq7-existing-tools.md) — read the existing tools. It needs no stand and no
   threshold, and it is the one result that can pause the project before any code.
3. [B-03](../backlog/B-03-rq1-capture.md) — capture. Without it there is no product, and RQ2, RQ3
   and RQ4 all record through its path.

The first feature documented end to end is `feature-capture-call`: a draft in a pull request (D11),
with its screen, the companion protocol and the two modules it touches.
