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
the API. *Amended 2026-11-12: the owner set the floor at 26.0 (D13), which also brings taps by bundle
id.*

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
*Amended 2026-11-12 by RQ7 (§1.6):* there is a third way, the one five existing tools use — tap every
process except one's own — and per-source capture is the harder path, not the default one.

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
*Amended 2026-11-14 by B-03: the call is now captured through ScreenCaptureKit.* On this owner's Mac
(macOS 27.0.1) a process tap's aggregate never ran: created, `AudioDeviceStart` noErr, not running, no
IO callback — with the audio-capture grant given and attributed to pisar.app (the prompt named it,
TCC's preflight answered 0), in every variant tried (AudioCap's public tap with its own UUID, a private
one, with and without the output device, per process, with the microphone stopped, the main run loop
running), and after `coreaudiod` was restarted. A process with no grant behaves identically, so a
refused tap on this macOS does not deliver zeros (which §1.6 consequence 3 has from Daisy and L3); why
pisar's granted tap is refused is not known. ScreenCaptureKit, from a process with the screen-recording
grant on the same Mac, heard a system sound at once (92 frames in 3 s, 48 kHz, stereo, peak 0.054;
`companion-macos/Tests/CompanionTests/LiveCallCaptureTests.swift`). The hypothesis above is therefore
confirmed in its first half: the permission asked is screen recording, and the onboarding and
permission screens describe that dialog. The tap code is gone from `CoreAudioCapture.swift`; it can
come back if a later macOS runs it.
*Amended 2026-12-16 by B-49:* that permission has a status the public API answers,
`CGPreflightScreenCaptureAccess`, though only granted or not (`$SDKROOT/System/Library/Frameworks/CoreGraphics.framework/Headers/CGWindow.h`).
Daisy's tone probe is therefore not needed for onboarding. The request the companion makes is the one a
recording makes first, `SCShareableContent`: that call showed the prompt on 2026-12-16 (B-31). The
companion's log line `screen recording preflight 0` on runs that captured is TCC's private preflight,
where 0 is granted (`companion-macos/Sources/Companion/Capture/CoreAudioCapture.swift`), so it is no trap.

**Not verified here.** That a denied permission yields silent buffers and no error, and that the
grant is attributed to the launching app (lead L3).

**RQ1's harness, 2026-11-12** ([B-03](../backlog/B-03-rq1-capture.md)): `spikes/rq1-capture/`, with
its method in `docs/research/rq1/README.md`. One fact from it so far: the HAL lists process objects
and their running output with no permission asked, and a process playing sound may carry no bundle
id at all (`afplay` does not), which a tap by bundle id cannot name. Both are behaviour, not declarations:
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
segments; peak memory is one of RQ3's three measured figures for this reason. *Amended 2026-11-13
([B-17](../backlog/B-17-transcription-pipeline.md)): the cut is by level, not by a voice detector —
each channel's frames above about +12 dB over its own floor, joined across pauses under 0.6 s, at most
25 s a piece. It needs no model, and the call channel's silence is digital. What it cannot tell, a
cough from a word, the recognizer answers with no text. The runtime's Silero VAD (`Vad`,
`silero_vad.onnx` of 644 KB in the `asr-models` release) is the alternative if RQ3 (B-05) finds the
level cut splitting words or the microphone's room transcribed.*

**Consequence 5 — model downloads are the only network traffic (D5), and they are large.** Between
163 MB and 564 MB per transcription model, plus diarization models. The downloads need a manifest
with a size and a checksum per file, and `Onboarding_ModelDownload` and `Settings_ModelDownloading`
show real progress over minutes. Parakeet's CC BY 4.0 asks for attribution, so the app has a place
that names its models.

**Pre-run on public corpora, 2026-11-12/13** ([B-34](../backlog/B-34-pre-run-on-public-corpora.md);
`docs/research/rq3/pre-run/`, `docs/research/rq4/pre-run/`). Not RQ3's or RQ4's verdict — read speech
and English meetings, not the owner's calls — but the first numbers from this runtime on this Mac:

| Fact | Where verified |
|---|---|
| FLEURS Russian: Parakeet 6.9 %, GigaAM 7.0 %, Whisper turbo 4.8 % WER; English: Parakeet 8.8 %, Whisper 5.5 % | `docs/research/rq3/pre-run/README.md` |
| On the M1, Parakeet transcribes 60 minutes in about 4–5, GigaAM in about 2, Whisper turbo in 38–48 | the same |
| Part of Whisper's lead is spelling: it writes digits and Latin names as FLEURS does; GigaAM spells every number out | the same |
| Diarization with the WeSpeaker ResNet34-LM embedding: DER 16–25 % on three AMI meetings with the number of speakers given, 24–32 % with it found by a threshold; with the 3D-Speaker CAM++ embedding, 54 % | `docs/research/rq4/pre-run/README.md` |
| A clustering threshold tuned on one meeting splits another into 15 speakers and merges a third into 2 | the same |
| WeSpeaker diarization runs at RTF 0.30–0.43 — 18–26 minutes for an hour | the same |
| *Podlodka, 2026-11-14 ([B-54](../backlog/B-54-pre-run-on-podlodka.md)):* on 33 minutes of podcast conversation in Russian with English terms, GigaAM 7.9 %, Parakeet 13.0 %, Whisper turbo 21.4 % WER — 7.5 % against 11.9 % for the first two with Latin and digit words taken out; GigaAM writes every English term in Cyrillic | `docs/research/rq3/pre-run/podlodka/README.md` |
| Whisper turbo through this runtime decodes one 30-second window: on longer clips it returns about half the words | the same |

**Measured 2026-11-13 by B-17** (`docs/research/rq3/b17/README.md`), the pipeline as built on two AMI
meetings shaped as the recorder writes them, 48 kHz, the microphone carrying the whole call:

| Fact | Where verified |
|---|---|
| Both channels transcribed at RTF 0.150 and 0.106 — an hour in 9.0 and 6.4 minutes — with a peak of 1.60 and 1.39 GB | `docs/research/rq3/b17/runs/2026-11-13/` |
| The runtime resamples any rate to 16 kHz inside `acceptWaveform`, with a windowed-sinc filter, logging once per stream | `k2-fsa/sherpa-onnx@v2.0.1!/sherpa-onnx/csrc/offline-stream.cc:136-160` |
| The model package's own English sample, at 24 kHz, comes back word for word | `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/ParakeetTest.kt` |

**Consequence 6 — B-17 starts with Parakeet v3 for both languages**: one model, no language router,
inside the speed bar with room; GigaAM stays RQ3's Russian alternative, Whisper turbo is out on speed
unless a faster path is found. Before RQ3 is scored, the owner fixes how the reference writes numbers
and English terms, or the comparison measures spelling.

*Amended 2026-11-14 by [B-54](../backlog/B-54-pre-run-on-podlodka.md):* on conversation rather than
reading, GigaAM's Russian is about five points of WER better than Parakeet's, and the gap is not spelling.
Parakeet stays the pipeline's model until RQ3 is scored on the owner's calls; if their Russian behaves as
the podcast's, a language router that sends Russian to GigaAM is worth its cost — which then includes
English terms written in Cyrillic.
*The owner's answer, 2026-11-14:* Parakeet stays, as the decision rather than a default. Neither a model
switch nor a second model run beside it is built now; the models are looked at again only if the
transcripts of real calls show trouble while the app is debugged in use.

**Consequence 7 — B-18 diarizes with WeSpeaker ResNet34-LM, and with the expected participants' count
as the number of clusters when it is known.** A threshold alone is the worst arm measured. The cost is
time: diarization, not transcription, is the slow stage. *Amended 2026-11-13, the owner's reading:*
RQ3's 10-minute bar is transcription's alone, so diarization's minutes are reported beside it and
are under no bar of RQ3's.

**Measured 2026-11-13 by B-18** (`docs/research/rq4/b18/README.md`), the pipeline as built on the same
two AMI meetings, four participants expected:

| Fact | Where verified |
|---|---|
| On the corpus's own 16 kHz file the product's diarizer scores TS3003a at 16.0 % DER, the pre-run's figure | `docs/research/rq4/b18/runs/2026-11-13/TS3003a.diarizer-16k.der.json` |
| On recordings shaped as the app writes them: DER 16.4 % and 15.0 %; 81 % and 94 % of the call segments' time given to the right speaker | `docs/research/rq4/b18/runs/2026-11-13/` |
| Two resampling filters 1 dB of SNR apart moved TS3003a's DER from 19.4 % to 15.0 % | the same, `TS3003a.pipeline-first-filter.der.json` |
| The whole pipeline runs at RTF 0.44–0.50, an hour in 26–30 minutes; diarization is three quarters of it | the same, `*.pipeline.json` |
| The text rule dropped every microphone piece that was the call's own audio: 172 of 172, 316 of 316 | the same |

*Measured 2026-11-13 by B-19* (`docs/research/rq4/b19/README.md`): a speaker's two halves of an AMI
meeting meet at cosine 0.63–0.92, different speakers at most at 0.53; at 0.6 near and 0.1 clear of the
next profile, 7 of 8 later voices are named right and none wrong — the eighth speaks little and stays
unnamed. RQ4's 9 of 10 is the owner's meetings.

**Consequence 8 — RQ4 is measured on audio recorded through the app, and on nothing else.** The
clustering moved four points of DER for one decibel of difference in its input. A corpus, or the
owner's audio resampled some other way, measures the resampling as much as the diarizer. *Amended
2026-11-13: B-18 built consequence 7 as written — the expected participants' count when the setup sheet
has any, the threshold of 0.9 otherwise.* *Amended 2026-11-14 by B-06, the first real two-hour call
(`docs/research/rq4/b06/README.md`): neither part of consequence 7 held. The threshold of 0.9, tuned on
AMI, put a podcast's host and guest in one voice; told the count of two, the clusterer gave one of the
two places to a two-second crumb. The pipeline no longer passes the count, and its embedding is TitaNet small (the
owner's choice: it separated the two as WeSpeaker did, in less than half the time). It clusters at 0.6,
which separates the two on a hand-marked excerpt and over-splits each of them on the whole call, folds
clusters under 10 s into the nearest voice, and merges the rest by their own embeddings (complete
linkage at a cosine distance of 0.5, between the call's 0.37 within a person and 0.75 across two). One
call: the margin is a hypothesis for the owner's meetings to test, and so is B-19's profile threshold,
measured on WeSpeaker embeddings. The hand-marked excerpt is the reference this
document did not have; DER on it is not computed.*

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

**Measured 2026-11-12 by RQ5's spike** ([B-07](../backlog/B-07-rq5-mcp-in-process.md), logs in
`docs/research/rq5/runs/2026-11-12/`), with `kore-mcp-jvm` 0.1.17 over `kotlin-sdk-server` 0.15.0:

| Fact | Where verified |
|---|---|
| Claude Code 2.1.317 opens with a "server/discover" request under revision 2026-07-28; the SDK refuses it with 400 and the client falls back to `initialize` 2025-11-25 | `docs/research/rq5/runs/2026-11-12/claude-code-2.1.317-requests.txt` |
| Claude Code sends no `Origin` header | the same |
| The bearer token is checked on the transport's own route: no token is 401 on `/mcp` and on `//mcp` and `/%6Dcp`, which routing resolves to it | `docs/research/rq5/runs/2026-11-12/probe-with-origin-guard.txt` |
| Bound to `127.0.0.1`, a connection to the Mac's LAN address is refused before HTTP | the same |
| **With custom allowed hosts and no allowed origins — what kore-mcp passes — the SDK checks no `Origin` at all: a valid token with `Origin: http://evil.example` is answered 200** | `docs/research/rq5/runs/2026-11-12/probe-without-origin-guard.txt` |
| The SDK's own Origin check compares hostnames only, scheme and port ignored, so a page of another local web app at `http://localhost:3000` would pass it | `io.modelcontextprotocol:kotlin-sdk-server-jvm:0.16.0!/commonMain/io/modelcontextprotocol/kotlin/sdk/server/KtorServer.kt:50-60` |

**Consequence 4 — pisar refuses any request that carries an `Origin`.** MCP clients send none;
browsers always do. A second route-scoped plugin on the transport's node does it, and turns all three
`Origin` cases into 403 without touching the clients. It belongs in kore-mcp rather than in every
consumer of it; until it is there, pisar's `mcp` module carries it.

**RQ5 is green, 2026-11-13** ([B-07](../backlog/B-07-rq5-mcp-in-process.md)): Claude Code 2.1.322 and
the MCP Inspector 2.13.0 both called the tools over streamable HTTP at 2025-11-25; the three refusals
hold with pisar's `Origin` guard (consequence 4). A client that receives 401 starts OAuth discovery, as
the Inspector showed; the settings screen has to say a token is what the server wants.

**Consequence 5 — the next protocol revision is already being asked for.** Today the fallback makes
it harmless. A client that speaks only 2026-07-28 will not connect until the SDK knows that revision,
so the SDK's version is watched, not pinned and forgotten.

*Amended 2026-11-13 by B-23, the shipped tools from a real client* (`docs/research/rq5/runs/2026-11-13-b23/`):

| Fact | Where verified |
|---|---|
| Claude Code 2.1.322 called all five tools against two AMI meetings and answered from them: the selling price with its meeting, voice and time; the meetings, a meeting, its speakers, its first segments | `claude-code-2.1.322-price.txt`, `claude-code-2.1.322-four-tools.txt`, `server-calls-1.txt` |
| A 319-segment transcript was too large for Claude Code's tool result: it read a copy it saved to disk | `claude-code-2.1.322-four-tools.txt` |
| Paged, Claude Code read `total`, asked from the right offset and returned the last two segments | `claude-code-2.1.322-paged.txt`, `server-calls-2.txt` |

*Amended 2026-11-13 by B-24: RQ5's refusals hold against the server pisar ships, the probe's cases
rewritten as a test on raw HTTP (`mcp/src/test/kotlin/io/github/youndie/pisar/mcp/RefusalsTest.kt`). Ktor
reports a port another program holds as its start's coroutine cancelled, the bind failure deep in the
causes; the server turns it into an error that names the port.*

**Consequence 6 — a tool's result is bounded by the client, not by the server.** A transcript is paged
(`get_transcript` takes `offset` and `limit`, and says `next_offset`); any tool added later that can
return a meeting's worth of text is paged the same way.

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

**Measured 2026-11-12 by RQ8's spike** ([B-10](../backlog/B-10-rq8-toon-ui-and-appframe.md),
`docs/research/rq8/`):

| Fact | Where verified |
|---|---|
| `toon-core-desktop` 0.1.0.13 is published for JVM 25; appframe for 21. The app therefore runs on JVM 25 | `io.github.youndie:toon-core-desktop:0.1.0.13!/toon-core-desktop-0.1.0.13.module` |
| `AppFrame` passes no colours to its `TitleBar`; the bar takes them, and its title's type, from `MaterialTheme`. A `MaterialTheme` built from toon-ui's tokens is enough for the bar to carry no Material look in any of the three themes | `youndie/appframe@4a305ac!/appframe/src/desktopMain/kotlin/io/github/youndie/appframe/AppFrame.kt:180-195`, `docs/research/rq8/runs/2026-11-12/TitleBar_light.png` |
| The macOS title bar style is 28 dp tall and clips the kit's 48 dp icon buttons; 52 dp, the design's height, holds them | `youndie/appframe@4a305ac!/appframe/src/desktopMain/kotlin/io/github/youndie/appframe/TitleBarStyle.kt:122-126`, the same images |
| 1,500 turns scroll at 60 frames a second in all three themes with a drawn ink sticker on every turn; the frame's work is 0.9–1.2 ms at p95, 1.4–1.9 ms with a full list row per turn; a 25 ms control reads 25.6 ms and 38 FPS | `docs/research/rq8/runs/2026-11-12/` |
| *Re-run 2026-11-14 on the kit's own turn ([B-38](../backlog/B-38-rq8-on-the-kits-transcript-turn.md)):* 1,500 `ToonTranscriptTurn`s (toon-core 0.1.0.37) scroll at 60 frames a second in all three themes; the frame's work is 2.2–3.3 ms at p95, two to three times the ink-sticker stand-in, a fifth of the 16.7 ms threshold — measured on a loaded Mac, so an upper bound; the control read 25.6 ms again | `docs/research/rq8/runs/2026-11-14/` |

**Consequence 6 — appframe stays, with a bridge.** RQ8 is green on both halves: the title bar is
toon-ui's at the price of one `MaterialTheme` mapping and one height, and the reading area has two
orders of magnitude of headroom at 60 Hz. D6's "candidate" becomes the decision (D6). Material stays
on the classpath, unseen. A colour parameter on `AppFrame` would remove the bridge; that is appframe's
change to make, not a blocker.

*Amended 2026-11-14 by [B-26](../backlog/B-26-window-shell.md).* The design lays the bar on the window's
textured stage with no title, which a bar coloured through the bridge could not draw: appframe's bar was
a `Surface` the content could not lie under. appframe 0.3.1.47 (`youndie/appframe#74`, in reposilite
`/releases`, not on Central) takes a `background` drawn under the whole frame — the bar then draws no
colour — and `showTitle`. The bridge shrinks to one colour, the controls' glyphs (`onSurfaceVariant`).

**Consequence 7 — JVM 25 reaches packaging.** RQ2 packages a JDK 25 runtime. *Hypothesis:* some JDK
25 builds ship without `jmods`, and jpackage then links from the run-time image instead; RQ2 finds out
on the JDK it uses.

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
[B-11](../backlog/B-11-rq9-storage-and-search.md). *Amended 2026-11-13: B-20 took the driver under
research D17 —*

| Fact | Where verified |
|---|---|
| `org.xerial:sqlite-jdbc` 3.54.1.0 is the latest release on Maven Central, published 2026-10-29, and bundles its own SQLite | `org.xerial:sqlite-jdbc` maven-metadata.xml on repo1, read 2026-11-13 |
| Its SQLite creates an FTS5 table and matches a word in Russian text | `store/src/test/kotlin/io/github/youndie/pisar/store/MeetingStoreTest.kt` |

*— so B-11 keeps only the tokenizer's question.*

*Amended 2026-11-13 by B-21, which built the setup B-11's answer named — a second column of text stemmed
in Kotlin, Snowball's Russian and English stemmers from `org.apache.lucene:lucene-analysis-common`
10.6.0, a query stem of four letters or more matched as a prefix:*

| Fact | Where verified |
|---|---|
| Snowball Russian stems "переносим", "переноса", "переносится" and "перенос" alike to "перенос", and "релиза", "релизы", "релизом" to "релиз" | the stemmer run on those words, 2026-11-13; `store/src/test/kotlin/io/github/youndie/pisar/store/SearchTest.kt` holds the brief's case |
| It does not reduce vowel alternation: "перенесем" is "перенес", "перенесли" "перенесл" | the same run |
| It cuts some pairs differently: "деплой" is "депл", "деплоя" "депло" | the same run |
| FTS5's `unicode61` with `remove_diacritics 2` matches "еще" to "ещё" by itself | `SearchTest`, and a mutant without the code's own ё → е that still passed |

*The brief's search passes; whether the alternation loses the owner's queries is RQ9's measurement.*

### 1.6 Existing tools: what to take, and one that already does all of it

Read for [B-09](../backlog/B-09-rq7-existing-tools.md) on 2026-11-12, each repository at its head
commit that day. Only AudioCap had an address in the brief; the other six were found by name, and
Daisy through its site, which links `ca33u/daisy-app`. None was built or run: what is below is what
the code and its comments say, not observed behaviour.

| Tool | Read at | Licence | Capture | Speakers | MCP |
|---|---|---|---|---|---|
| Daisy | `ca33u/daisy-app@f62361b` | Apache-2.0 | Swift. A process tap of every process but its own, mono, private, unmuted, on by default; ScreenCaptureKit as the fallback | Diarization on-device (FluidAudio, pyannote); named voices kept as 256-d embeddings and matched in later meetings | In the app, `127.0.0.1:54321`, Streamable HTTP and SSE, `Host` and `Origin` checked, bearer token |
| akou | `GeiserX/akou@a426ef5` | GPL-3.0 | Rust helper. A global tap excluding its own processes, or per app with the app's helper processes | Diarization on-device; names per call only — voices across calls is a stated non-goal | stdio, as a client of a loopback HTTP API with its own guards |
| Transcripted | `r3dbars/transcripted@8a38235` | MIT | Swift. A global tap excluding itself, ScreenCaptureKit beside it; macOS 26 or later | Names suggested in later meetings from voice profiles; call-app tiles read through Accessibility | stdio, through a helper the app installs |
| Mnemos | `pushkarrmandot/mnemos@fcb23b1` | AGPL-3.0 | Swift helper. A global tap excluding itself | None yet: diarization and voices across meetings are on its roadmap | stdio, a standalone binary |
| Meetily | `Zackriya-Solutions/meetily@07c4dfd` | MIT | Rust (`cidre`). A global tap | Speaker identification and MCP are in a paid edition, not in this repository | none in the repository |
| Anarlog | `fastrepl/anarlog@0a97fcd` | MIT | Rust | pyannote crates, local and cloud; not traced further | stdio, from a CLI |
| AudioCap | `insidegui/AudioCap@6f609e8` | BSD-2-Clause | Swift sample. A tap of one process | — | — |

Where each row was read:

| Tool | Addresses |
|---|---|
| Daisy | `ca33u/daisy-app@f62361b!/Daisy/ProcessTapAudioCapture.swift:71-97`, `ca33u/daisy-app@f62361b!/Daisy/ProcessTapAudioCapture.swift:328-375`, `ca33u/daisy-app@f62361b!/Daisy/SpeakerProfileStore.swift:1-40`, `ca33u/daisy-app@f62361b!/Daisy/MCPServer.swift:1-50` |
| akou | `GeiserX/akou@a426ef5!/native/akou-capture/src/macos/tap.rs:41-51`, `GeiserX/akou@a426ef5!/docs/ux/COMPETITOR-MATRIX.md:322`, `GeiserX/akou@a426ef5!/src/main/mcp/server.ts:1-14` |
| Transcripted | `r3dbars/transcripted@8a38235!/Sources/TranscriptedCore/Audio/CoreAudioSystemAudioCapture.swift:202`, `r3dbars/transcripted@8a38235!/README.md:48-56`, `r3dbars/transcripted@8a38235!/Sources/Meeting/CallSpeaker/CallSpeakerAXTreeReader.swift:1-30`, `r3dbars/transcripted@8a38235!/Tools/TranscriptedMCP/Sources/TranscriptedMCP/BlockingStdioTransport.swift` |
| Mnemos | `pushkarrmandot/mnemos@fcb23b1!/swift/mnemos-audio/Sources/mnemos-audio/SystemAudioCapture.swift:195-200`, `pushkarrmandot/mnemos@fcb23b1!/README.md:200-215`, `pushkarrmandot/mnemos@fcb23b1!/README.md:85-90` |
| Meetily | `Zackriya-Solutions/meetily@07c4dfd!/frontend/src-tauri/src/audio/capture/core_audio.rs:91`, `Zackriya-Solutions/meetily@07c4dfd!/README.md:225-234` |
| Anarlog | `fastrepl/anarlog@0a97fcd!/apps/cli/src/mcp.rs:501` |
| AudioCap | `insidegui/AudioCap@6f609e8!/AudioCap/ProcessTap/ProcessTap.swift:92` |

**The flag of RQ7 is raised: Daisy meets every must-have.** The four must-haves of the brief, against
`ca33u/daisy-app@f62361b`:

| Must-have | Daisy | Where read |
|---|---|---|
| No bot | Captures the call from the machine through a process tap | `ca33u/daisy-app@f62361b!/Daisy/ProcessTapAudioCapture.swift:1-40` |
| Local transcription and diarization, including Russian | WhisperKit or Parakeet v3 on-device ("multilingual incl. RU"); pyannote diarization on-device; the interface is localized in Russian | `ca33u/daisy-app@f62361b!/Daisy/AppSettings.swift:315-330`, `ca33u/daisy-app@f62361b!/README.md:15`, `ca33u/daisy-app@f62361b!/README.md:66` |
| Names across meetings | A named voice is saved as a profile and named automatically in later meetings above a cosine similarity of 0.65 | `ca33u/daisy-app@f62361b!/Daisy/SpeakerProfileStore.swift:1-40` |
| MCP over HTTP | Streamable HTTP at `http://127.0.0.1:54321/mcp`, a bearer token, loopback `Host` and `Origin` only; ten tools | `ca33u/daisy-app@f62361b!/README.md:20-52`, `ca33u/daisy-app@f62361b!/Daisy/MCPServer.swift:480-520` |

None of this was run. "Meets" means the code and its README say so; how well — Russian WER, DER, the
rate at which a voice is recognised — is exactly what RQ3 and RQ4 would measure, and nobody has.

What Daisy is that pisar's decisions are not, so the owner can weigh it: an all-Swift app (D2 rejected
that); summaries by a local or a cloud model, opt-in (D3); opt-in daily anonymous usage counts, an
update check, and a crash report sent on request (D5 allows only model downloads); its own SwiftUI
interface (D6); two MCP tools that edit and three that act — re-summarise, send to Notion, Linear,
Slack — the acting ones off by default (write tools are a non-goal of the brief). None of these is a
must-have. Whether they make adopting, forking or building the right answer is the owner's, per the
kill criteria: [B-32](../backlog/B-32-adopt-or-build.md).

**Consequence 1 — every tool that records meetings taps globally, not per app.** Daisy, akou,
Transcripted, Mnemos and Meetily all default to a tap of every process except their own. Daisy's
reason, in its own comment: browser calls have no process of their own to name, and "a per-app tap
goes deaf the moment the app respawns a helper". This amends §1.1, consequence 3 and risk 1: the
per-source tap that the design's setup sheet implies is the harder path, and the global tap is the one
five implementations converged on. The price is that music and notification sounds are recorded too.
RQ1 still measures both, because the design offers a choice of source.

**Consequence 2 — excluding one's own process takes more than one pid.** akou found that a WebKit app
plays from a separate GPU helper process (bundle `com.apple.WebKit.GPU`), and that a process playing
nothing has no audio process object at all. It resolves its own processes, and an app's, through the
process macOS holds *responsible* for each, and for Zoom names `us.zoom.xos.ZoomAudioHelper`
(`GeiserX/akou@a426ef5!/native/akou-capture/src/macos/exclude.rs:1-30`). pisar's JVM app and its
companion are two processes, so a global tap excludes both.

**Consequence 3 — the silent denial now has two independent sources, and a cheap test.** Daisy and
the dev.to post of lead L3 agree: a denied tap returns `noErr` everywhere and delivers zeros. Daisy
learns the answer before any call by playing an 18 kHz tone at −50 dBFS on the built-in output and
tapping its own process: tone heard is granted, zeros are denied
(`ca33u/daisy-app@f62361b!/Daisy/ProcessTapPermission.swift:1-34`). That gives `Onboarding_TestCapture`
a check that needs no sound from the user, and RQ1 a positive control. Still a hypothesis for pisar
until RQ1 runs it.

**Consequence 4 — ScreenCaptureKit is a weaker fallback than the brief assumes.** Daisy moved to taps
because with a Bluetooth output ScreenCaptureKit reports itself capturing while zero buffers arrive;
it also asks for the larger screen-and-audio permission. RQ1 measures the fallback with a Bluetooth
headset, or its green outcome says nothing about the most common headset.
*Amended 2026-11-14:* ScreenCaptureKit is now the only capture, not the fallback (§1.1, consequence 5),
so the Bluetooth run is no longer a check of a fallback but of the product: B-03 runs it.

**Consequence 5 — 14.2 against 14.4.** The header says 14.2 (§1.1). AudioCap's README and Daisy's code
both require 14.4, and neither says why. The owner's default of 14.4 is the floor practice uses; the
reason is not known.

**Consequence 6 — two traps, recorded before anyone falls in.** Setting `isExclusive` after a
`…GlobalTapButExclude…` initialiser inverts the tap into "only these", which records perfect silence;
and an aggregate device without the tap-auto-start key holds a tap that never starts, which looks
exactly like a denied permission (`ca33u/daisy-app@f62361b!/Daisy/ProcessTapAudioCapture.swift:376-449`).

**Consequence 7 — the loudspeaker case has a text-level suppression that works for somebody.** Daisy
drops a microphone segment whose text matches a call segment within ±2 s
(`ca33u/daisy-app@f62361b!/Daisy/AcousticEchoDedup.swift:1-25`). A candidate for risk 4 and RQ4 that
needs no signal processing.

**Consequence 8 — a newer MCP revision exists than the Kotlin SDK names.** akou's server comment
describes clients of a "2026-07-28" revision that open with a "server/discover" request, beside 2025 clients
that open with `initialize`. The Kotlin SDK 0.16.0 names revisions up to 2025-11-25 (§1.3). RQ5 asks
which revision the clients it tests send.

What to take, under the brief's rule (a permissive licence, and a part that separates cleanly):

| Part | Donor | Licence | Verdict |
|---|---|---|---|
| A global tap excluding the app's own processes; a private, unmuted, auto-started, drift-compensated aggregate | Daisy | Apache-2.0 | **reference** — an API recipe, written again in the companion; the comments are the value |
| The permission probe by an inaudible tone | Daisy | Apache-2.0 | **reference**, for RQ1 and onboarding |
| Resolving an app's helper processes through the responsible process | akou | GPL-3.0 | **reference** only: the idea, not the code |
| Echo suppression by text match | Daisy | Apache-2.0 | **reference**, for RQ4 |
| Voice profiles: embedding size, threshold | Daisy | Apache-2.0 | **reference**, for RQ4's enrolment test |
| The speaking tile read through Accessibility | Transcripted | MIT | **reference** for RQ4's fallback; its author marks the limits "unverified, not yet checked against live calls" |
| Loopback MCP guards: `Host`, `Origin`, bearer | Daisy, akou | Apache-2.0, GPL-3.0 | **reference**; pisar's are the Kotlin SDK's and a Ktor route (§1.3) |
| MCP tool lists | Daisy, Transcripted, akou | Apache-2.0, MIT, GPL-3.0 | **reference**, for RQ6: Transcripted's `who_is` and `list_decisions` are the "who decided" question as a tool |
| Diarization and speaker embedding runtime | FluidAudio, in Daisy and Transcripted | Apache-2.0 | **skip**: Core ML in Swift, and pisar's pipeline is on the JVM (§1.2) |
| Permission check through private TCC API | AudioCap | BSD-2-Clause | **skip**: private API |

Nothing is taken as code. Every part pisar would want is either a recipe for an Apple API — cheaper to
write again in the companion than to separate — or lives in a Swift or Rust process that pisar's
architecture does not have.

### 1.7 The build

Read for [B-02](../backlog/B-02-repository-skeleton.md) on 2026-11-12: `youndie/sborka@65ecba2`, the
owner's Gradle conventions, and `youndie/appframe@4a305ac` as a consumer of them.

| Fact | Where verified |
|---|---|
| The conventions are a settings plugin and project plugins at one version, 0.5.0.135, published to the owner's snapshot repository only; `pluginManagement` has to name that repository by hand | `youndie/sborka@65ecba2!/README.md:60-90`, [maven-metadata.xml](https://reposilite.kotlin.website/snapshots/io/github/youndie/sborka/settings/maven-metadata.xml) |
| The settings plugin publishes the `wip` catalog: Kotlin 2.4.20, Compose Multiplatform 1.12.1, Ktor 3.6.0, coroutines 1.11.0, serialization 1.11.0 | `io.github.youndie.sborka:catalog:0.5.0.135!/catalog-0.5.0.135.toml` |
| `sborka.jvm` brings explicit API, `-Werror` and the JVM target from `sborka.jvmFloor`; the toolchain defaults to 25 | `youndie/sborka@65ecba2!/README.md:24-44` |
| Project plugins are declared once at the root with their version, `apply false`, as appframe does | `youndie/appframe@4a305ac!/build.gradle.kts` |
| A build without the shared `.editorconfig` fails `checkEditorconfig`; `updateEditorconfig` writes it | observed in this repository's first build |

**Consequence 1 — the floor is 25.** `sborka.jvmFloor=25` in this repository, not the portfolio's 21:
toon-core asks for 25 (§1.4), and nothing outside the app consumes these modules.

**Consequence 2 — two builds, one command.** The four Kotlin modules are one Gradle build; the
companion is a Swift package built by SwiftPM. `make build` runs both, and CI runs it on a macOS
runner, beside the documentation gate. The spikes under `spikes/` are builds of their own and stay out
of it.

**Consequence 3 — the stack's compiler and the MCP SDK's standard library meet.** §1.3 asked whether
the conventions' compiler is older than the kotlin-stdlib 2.4.21 that `kotlin-sdk-server` 0.16.0
pulls. It is: 2.4.20. kore-mcp 0.1.17, which pisar mounts MCP with, pins SDK 0.15.0 and stdlib 2.4.20,
so the question does not arise until the SDK is moved.

### 1.8 What became of the twelve leads

| Lead | Now | Where |
|---|---|---|
| L1 process taps capture another process's output | Fact. The header says 14.2; the two tools that state a floor require 14.4 | §1.1, §1.6 |
| L2 a tap is read through an aggregate device | Fact | §1.1 |
| L3 denied permission is silent; usage description; grant goes to the launcher | The usage-description key is a fact. Silence is stated by a second, independent source (Daisy) but not observed here; attribution is a hypothesis | §1.1, §1.6; [B-03](../backlog/B-03-rq1-capture.md), [B-04](../backlog/B-04-rq2-packaging-and-permissions.md) |
| L4 sherpa-onnx has Java and Kotlin APIs and covers the pipeline | Fact, with a correction: only the Java API is published | §1.2 |
| L5 Parakeet TDT 0.6B v3: 600M parameters, 25 languages, Russian | Fact | §1.2 |
| L6 GigaAM v3's card: 8.4 % against 25.1 % | Fact about the card. The Habr measurement was not re-read; RQ3 measures | §1.2; [B-05](../backlog/B-05-rq3-transcription-quality.md) |
| L7 the MCP Kotlin SDK is multiplatform with Ktor transports | Fact | §1.3 |
| L8 what akou, Daisy, Mnemos, Meetily and Transcripted do | Read at a commit, and each claim holds: akou records separate channels; Daisy is Apache-2.0 and serves MCP on 127.0.0.1; Mnemos ships a standalone MCP binary; Meetily is MIT; Transcripted names speakers from profiles | §1.6 |
| L9 appframe: Material 3, Java 21, Compose 1.12, the 8 dp strip | Fact | §1.4 |
| L10 toon-ui: 27 components, three themes, no hover, no release | Fact | §1.4 |
| L11 FTS5 does not stem Russian | Fact | §1.5 |
| L12 other systems capture through WASAPI and PipeWire | Not looked at. Windows is planned since 2026-12-01 (D7), and its WASAPI capture is read in [B-66](../backlog/B-66-companion-windows.md); PipeWire stays out of scope | D7 |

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

### D6. The UI is Compose Desktop with toon-ui; appframe is the window shell

Why: the owner's kit and shell. Rejected: Material.

*Settled 2026-11-12 by RQ8* (§1.4, consequence 6): appframe is the shell, its title bar themed from
toon-ui's tokens through a `MaterialTheme` and 52 dp tall.
The price, from §1.4: nine components and a hover rule to build, and Material on the classpath
through the shell.

### D7. macOS first; capture sits behind an interface

Why: the capture layer is the only OS-specific part, so another OS is a new companion.
Rejected: cross-platform capture in the first version.

*Amended 2026-12-01 (the owner): Windows is the second OS.* Its companion is `companion-windows`,
over WASAPI loopback and process loopback, speaking the same protocol
([B-66](../backlog/B-66-companion-windows.md)). A check on Windows 11 the same day found more than
capture to be OS-specific: the native library of the runtime (§1.2 names one jar per platform), the
data directory, the system's `tar`, the token file's permissions, the glyph edges the screenshot
goldens hold, and the app's words about "this Mac". Stage 7 of the backlog lists each.

### D8. Existing open-source tools are donors of parts, not a base to fork

Why: the stack and the UI differ from all of them. Rejected: forking one. RQ7 may reopen this: a
tool that meets every must-have pauses the work before any code.

**Reopened 2026-11-12 by RQ7, and closed the same day by the owner: build.** Daisy meets every
must-have (§1.6), which paused the work; the owner chose to build pisar as planned
([B-32](../backlog/B-32-adopt-or-build.md)). The reasons stand where pisar and Daisy differ: Kotlin/JVM
and toon-ui (D2, D6), no LLM (D3), no network but model downloads (D5), read-only MCP. Daisy becomes a
reference arm: RQ3 and RQ4 run it on the same recordings, so pisar's numbers are read against a
shipping tool rather than only against a threshold. Forking stays rejected.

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

Every research question has its green and red outcome in the brief. The owner confirmed them on
2026-11-12 in [B-01](../backlog/B-01-confirm-thresholds-and-defaults.md), with one addition: RQ1 is
also run with a Bluetooth headset, because Daisy reports that ScreenCaptureKit delivers nothing over
a Bluetooth output (§1.6, consequence 4). One reading was added the same day: RQ1's "reports
silence within 10 s" is met by the design's `captureSilent`, which fires after 10 s of a flat level,
when the report comes within one IO cycle of the 10 s (B-03). From that date they do not move, and a result between green and red is amber and the owner's to decide. Each measurement
is committed under `docs/research/<rq>/` with its method and raw logs.


### D13. macOS 26.0 is the floor *(deviation from the brief's default)*

Brief: "whatever RQ1 needs, no lower than 14.4". The owner's answer: 26.0.

What it buys, from the header (§1.1): a tap can name processes by bundle id, and can restore a tapped
process by bundle id when it exits and starts again. That is the answer to the case Daisy's comment
gives against per-app taps — an app that "respawns a helper" — so per-source capture, which the setup
sheet offers, becomes a measured option rather than the harder path (§1.6, consequence 1). It also
gives ScreenCaptureKit's microphone capture (15.0) to the fallback.

The price: users on macOS 14 and 15 are out, and the Macs that cannot run 26 with them. Transcripted
made the same choice.

### D14. The nine desktop components and the hover rule are built in toon-ui

Asked in [B-29](../backlog/B-29-desktop-components-home.md). All nine — title bar, sidebar, split
handle, scrollbar, transcript turn, speaker sticker, level meter, record button, search field — and
the hover and focus rule go into the kit, by the kit's own recipe and parity, as kit components any
desktop app can use. pisar assembles screens from a published `toon-core` build.

Rejected: building them in pisar, and the split that kept the four transcript-specific ones here.
The price: stage 5 waits on another repository's backlog and release
([B-33](../backlog/B-33-toon-ui-desktop-components.md)), and the transcript turn has to be general
enough to be a kit component.

Paid on 2026-11-13: `toon-core` 0.1.0.37 (`youndie/toon-ui@dc18955`) carries all nine and the rule, and
the transcript turn went in under the kit's own names ([B-33](../backlog/B-33-toon-ui-desktop-components.md)).

### D15. The app says nothing about consent to being recorded

Asked in B-01. The owner's answer: nothing — whether to tell the other participants is the user's
responsibility, and the app neither reminds nor asks. Rejected: a line in onboarding; a reminder in
the setup sheet. Recorded because it was a question the brief did not ask, not because it changes a
screen: the design already has no such text.


### D16. The design's Cyrillic faces give way to the kit's *(departure from the design)*

Asked in [B-28](../backlog/B-28-freeze-design-and-references.md). The design chose Lobster, Golos Text,
Rubik 800 and Nunito without the kit's repository; toon-ui ships Rubik Italic 900, Onest and Nunito,
with x-height scales (§1.4, consequence 4). The owner's answer: the design moves. The frozen copy of
the design swaps `pisar-base.css`'s faces for the kit's before any reference is rendered, and says so.
Rejected: moving the kit, which would change every consumer of toon-ui.

*Done 2026-11-13 by B-28*, as `reference/design/README.md` describes. The snapshot itself is the
download, unchanged; the swap is made where the references are drawn, so the departure is one file,
`reference/design/departures/pisar-base.css`, and one table, `ROLES` in
`scripts/design-references.mjs`. Every face, Latin too, is the file toon-core 0.1.0.13 ships rather
than Google's: the same bytes the app draws with. The kit's Cyrillic weights carry over exactly —
Chrome honours `font-variation-settings` inside `@font-face`, checked on Nunito at 400 against 1000
(387 px against 440 px for the same four letters) — so Bright Cel's body draws its Cyrillic 200 heavier
than its Latin, as `ToonFontFamilies.kt` does.

*The app's half, 2026-11-14 by [B-39](../backlog/B-39-the-apps-russian-in-the-kits-faces.md).* The kit's
components drew their Russian in those faces; the app's own lines did not. A type step's `textStyle`
names only the design face, which holds no Cyrillic, so `BasicText` with it set Russian in the
platform's fallback. The app's text now goes through toon-core's `ToonText`, which backs each run of
Cyrillic with the kit's face (toon-core 0.1.0.37, B-82 in toon-ui).


### D17. Build to the end; the research questions are answered in use *(deviation from the brief)*

Brief: stage 0 closes before stage 1 opens; every research question is green, red or amber in writing
before product code. The owner's answer on 2026-11-12: develop the product to the end now, and verify
"in battle" — the questions are measured on the built app in real use, not on spikes first.

What changes:

- Implementation items are no longer blocked by research items. Where a research question would have
  chosen (a model, a tokenizer, a tap shape), the item takes the best-supported option from §1 and
  says which, so the measurement can overturn it later in one place.
- RQ1–RQ4, RQ6 and RQ9 stay open with their frozen thresholds (D12). They are measured when the
  owner's calls, recordings and questions exist, on the app itself; their items are `question` until
  then. RQ5's remaining client checks and a pre-run of RQ3 and RQ4 on public corpora (B-34) are the
  loop's work.
- The kill criteria still hold. A red measurement in use stops or re-scopes the project as the brief
  says; what changes is how much is built before it can.

The price: if RQ1 ends on ScreenCaptureKit, or RQ3 or RQ4 is red, code is rewritten or thrown away.
The owner took that price for time.

### D18. The live transcript is built on the stand's measurement; the calls measure it in the product *(deviation from B-77's method)*

B-77 asked whether Parakeet keeps up with a call while the call runs, on the research stand, and asked
for three real calls, a control call and the other side's word on stutter. The stand run came first
([docs/research/rq10/](rq10/README.md)): 36 minutes of synthetic Russian speech replayed at real time
into the files the recorder writes, cut and recognized as each piece closed. Text was ready 0.65 s after
a piece closed at p95. The queue never held more than 2 pieces. Mean CPU was 0.2 of a core. The
spike's RSS peaked at 1,454 MB, and `pmset` recorded no thermal warning. A 50× replay fell behind
(queue 175, a minute of lag), which shows that the harness can see a recognizer that does not keep up.
On the call channel the live text equalled the after-stop text word for word.

The owner's answer on 2026-12-16: the stand is enough. What follows from it:

- The live transcript is built (B-78…B-80), behind a setting that is **off by default**. A machine where
  it hurts the call loses nothing it had before.
- The calls are measured in the product, not in the spike. The live layer logs, per recording, each
  piece's lag and the queue, without text. A call recorded with the setting on is an RQ10 run.
- B-77's thresholds stay as written and are read against those logs. A red reading — the queue growing
  over a call, or stutter the other side notices — turns the setting off by default for good, or limits
  it to machines that pass.
- The after-stop pipeline may reuse the live text instead of recognizing again, because the texts
  matched. Whether they still match on real calls is the first thing to check in those logs.

Rejected: holding B-78 until the calls exist. The stand margin is wide (0.65 s against 3 s, 0.2 of a
core against 1), and the setting makes a wrong guess cheap.

### D19. Live, the echo window reaches 0.5 s past a microphone piece, not 2 s *(the owner, 2026-12-16)*

B-82 found that a live microphone line could not be given until the call channel was done past the echo
window, 2 s after the line. In a dialogue the reply starts within those 2 s, so the owner's line waited
for the whole reply to be spoken and recognized. On B-81's demo call the median was 6.7 s, against 0.8 s
for the other side's lines ([B-82](../backlog/B-82-live-microphone-lines-wait-for-the-next-speech.md)).

An echo is the call heard through the loudspeakers, so its source starts before the echo ends. While
recording, the channels are lined up by the recorder's offset (`LiveRecording.offset`). So live, a
microphone piece is checked against the call pieces from 2 s before it to 0.5 s after it
(`LiveLines.AFTER_SECONDS`), and it settles once the call is done 0.5 s past it. A call piece that starts
later and says the owner's words is the other side repeating them, which is not an echo.

After stop nothing changes: `Attribution` keeps 2 s both ways, and the level test. The after-stop
transcript is what is stored, so a line the two rules see differently is settled there.
*Amended 2026-12-16 by B-83: after stop too.* With 2 s after it, the after-stop rule dropped the owner's
answer on the demo call as an echo: the question before it and the reply after it held 6 of its 9 words.
`Attribution.ECHO_AFTER_SECONDS` is now 0.5 s, and the live rule uses the same constant. On the B-03
podcast, two hours played through the speakers with the owner silent, all 821 microphone pieces are
dropped with either window, and none are kept. That count is words and level together; the words rule
alone was not counted.

Rejected: keeping 2 s live and accepting a wait as long as the other side's reply.

---

## 3. Risks and open questions

**Risk 1. The call's audio comes from a process the user did not pick.** A tap on the visible
browser process records silence while everything looks granted. Mitigation: the companion resolves
a chosen source to every process object of that application, by bundle id where the system allows
it; the setup sheet keeps "all system sound" as an explicit choice; and silence is detected rather
than assumed away (risk 2). Open: which of the two resolutions works, per browser — RQ1. *Amended by RQ7:* five existing tools
avoid the question by tapping every process but their own (§1.6, consequence 1).

**Risk 2. A denied capture permission is silence, not an error.** The app would store an empty
meeting and report success. Mitigation: the companion watches the level of the call channel and
sends `silent` after 10 s of a flat level; the app moves to `Recording_Silent`, which leads to the
permission check, and a recording that never left silence stores no meeting. Onboarding ends with
`Onboarding_TestCapture`, where the user sees both levels move before the first real call.

**Risk 3. The permission prompt names `java`.** A JVM launched by jpackage's launcher starts a
Swift helper; which of the three the system holds responsible decides the name in the prompt and
whether a grant survives an update. Mitigation: RQ2 is measured on a signed and notarized bundle
before any pipeline code is written, and its red outcome reopens D2 instead of being worked around.
*Amended 2026-11-13:* the app is not given to anyone, so the owner's bundle is signed for this Mac
with an `Apple Development` identity and not notarized (B-30); a rebuild satisfies the previous
build's designated requirement, the thing a grant is kept against, which an ad-hoc bundle does not.
*Amended 2026-12-16 by B-31's run:* an update in place keeps the grant. `make install` swapped
`/Applications/pisar.app` for a build in which both the app's and the companion's CDHash had changed,
and the next recording asked for nothing and captured the call; the meetings were all there. The same
designated requirement at **another path** did not keep it: the screen-recording grant given to a build
in an old checkout's `app/build/` was asked for again by `/Applications/pisar.app`. So a grant is kept
for an update in place, not for any copy that satisfies the requirement. A stale build that LaunchServices
finds first is the one that runs, and gets asked.

**Risk 4. Without headphones the microphone hears the call.** Remote voices then appear in both
channels, the owner's channel attributes them to the owner, and the transcript says the owner said
everything. Mitigation: RQ4 runs once with loudspeakers; its red outcome includes "no working
suppression". Candidates for the suppression, none verified: echo cancellation on the microphone
path in the companion; dropping microphone segments that coincide in time with call segments and
match them by voice. *Amended 2026-11-13: B-18 built Daisy's text rule (§1.6, consequence 7) — a
microphone piece is dropped when the call said 60 % of its words within 2 s of it (0.5 s after it since
B-83, D19). It dropped every
echo of the AMI recordings, whose microphone carries the call's own audio; a real room's echo, quieter
and recognized differently, is not observed (B-03, B-06), and the signal-level candidates stay open.*
*Amended 2026-11-14 by the first real recording (B-03): a real room's echo is recognized differently.*
A two-hour podcast played through the MacBook's speakers, the owner silent: the text rule dropped 750
microphone pieces and kept 82 as the owner's words — garbled echo («uh history как пользоваться»,
«njuans ili slažni is»), the microphone at a median −52 dBFS against the call's −25. Every one of the 82
has a microphone level that follows the call's 10 ms level within 300 ms, at a Pearson correlation of
0.83 or more (median 0.96). So a signal-level rule now runs beside the text rule: a piece whose level
follows the call's at 0.5 or more is echo (`LevelEcho.kt`). *Hypothesis:* the owner's own voice, alone
or over the call, stays below 0.5 — not yet measured, since the owner did not speak in this recording;
the first call they speak in checks it (B-03).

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

**The owner's answers, 2026-11-12.** Asked in [B-01](../backlog/B-01-confirm-thresholds-and-defaults.md),
[B-29](../backlog/B-29-desktop-components-home.md) and [B-32](../backlog/B-32-adopt-or-build.md);
nothing here is open any more.

| Question | Answer | Affects |
|---|---|---|
| The product's name | **`pisar`**, no longer a placeholder; the package is `io.github.youndie.pisar` | repository, package, bundle id |
| Minimum macOS version | **26.0** — a change from the brief's default of 14.4; see D13 | RQ1, packaging |
| Apple Silicon only | **yes** | RQ3 timings, the native runtime |
| Languages RQ3 must pass | **Russian and English** | model choice |
| Keep the raw audio | **yes, deletable per meeting** | storage size, playback, re-running the pipeline |
| Live transcript during a call | **no**. *2026-12-15:* the owner reopened it as stage 8: shown in the app and served over MCP for agents outside pisar, decided by RQ10, the cost during a call ([B-77](../backlog/B-77-rq10-live-recognition-load.md)). *2026-12-16:* **yes**, behind a setting that is off by default; see D18 | pipeline shape, the `Recording` screen, MCP |
| MCP auth | **a bearer token on loopback** | the MCP contract, client setup |
| Offer to record when a call starts | **no, manual start only** | the companion's events, the menu bar |
| Thresholds in RQ1–RQ9 | **as proposed, frozen**; RQ1 gains a run with a Bluetooth headset (D12) | every measurement |
| The stand for RQ3 and RQ8 | **MacBook Air M1 (MacBookAir10,1), 16 GB, macOS 27.0.1** | RQ3, RQ8 |
| Licence, and whether the repository is public | **private while stage 0 runs**; the licence is chosen when it closes. *2026-11-15:* still private until the testers' trial; what opening it takes is audited in [B-57](../backlog/B-57-open-the-repository.md). *2026-12-01:* the trial is over; the licence is MIT, and the repository opens when the owner says so (B-57) | the repository |
| Where the nine desktop components are built | **all nine, and the hover rule, in toon-ui**; see D14 | stage 5 |
| Adopt Daisy, fork it, or build | **build**, with Daisy as a reference arm in RQ3 and RQ4; see D8 | everything |
| What the app says about consent to being recorded | **nothing**; see D15 | onboarding, the setup sheet |
| Whose Cyrillic faces the references use | **the kit's**; see D16 | every reference with Russian text |
| Whether the app is notarized (2026-11-13) | **no**: it is signed for the owner's Mac with an `Apple Development` identity; notarization stays wired for the day it is given to someone ([B-30](../backlog/B-30-signed-notarized-build.md)) | packaging, RQ2 |
| Which model transcribes (2026-11-14) | **Parakeet v3**, for both languages, after the Podlodka pre-run put GigaAM five points ahead on conversational Russian ([B-54](../backlog/B-54-pre-run-on-podlodka.md)): no switch, no second run; revisited only if real calls show trouble | transcription, RQ3 |
| Whether RQ3's "a 60-minute call in at most 10 minutes" covers the whole pipeline (2026-11-13) | **no, transcription alone**; the pipeline's time is reported beside it (consequence 7 of §1.2) | RQ3's speed verdict |

---

## 4. What happens next

**Where it stands, 2026-11-15.** Stages 1 to 5 are built, and stage 6 as far as the owner scoped it (B-30) (D17): the companion and the recorder, transcription
with speakers and voice profiles, the store with search and retention, the MCP tools, every screen the
design draws but onboarding and the menu bar's popover, and a signed, not notarized, disk image for the
owner's testers (`make dmg`). The pipeline's models are Parakeet TDT 0.6B v3, pyannote segmentation 3.0 and
TitaNet small (§1.2, consequence 7, amended by B-06), and a processed recording is kept as Ogg Opus
(B-55). What is left is measured in use: RQ1, RQ3, RQ4, RQ6 and RQ9 need the owner's Zoom and Meet calls
(B-03, B-05, B-06, B-08, B-11, then B-25), and RQ2 and B-31 the permission prompts on a fresh user account
(B-04). The backlog's open items list who each waits for.

*What follows is the plan as written on 2026-11-12, kept as it was.*

The order of work and the acceptance criteria live in [the backlog](../../backlog.md). Stage 0
closes before stage 1 opens, the repository skeleton excepted.

The first three steps, because everything else waits on them:

1. [B-01](../backlog/B-01-confirm-thresholds-and-defaults.md) — the owner confirms the thresholds
   and the defaults. *Done 2026-11-12.*
2. [B-09](../backlog/B-09-rq7-existing-tools.md) — read the existing tools. *Done 2026-11-12, and it
   paused the project* (§1.6); the owner chose to build the same day
   ([B-32](../backlog/B-32-adopt-or-build.md)), and the pause is lifted.
3. [B-03](../backlog/B-03-rq1-capture.md) — capture. Without it there is no product, and RQ2, RQ3
   and RQ4 all record through its path.

The first feature documented end to end is `feature-capture-call`: a draft in a pull request (D11),
with its screen, the companion protocol and the two modules it touches.
