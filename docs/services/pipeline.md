---
id: pipeline
title: pipeline
type: service
module: pipeline
tech_stack: [Kotlin/JVM, sherpa-onnx, ONNX Runtime]
owner: unassigned
depends_on: []
publishes: []
---

# pipeline

## 1. Responsibility

Turns a recording directory into a transcript with speakers: speech cut out of each channel, each
piece recognized, the microphone's echo of the call dropped, the call diarized into voices, segments
with their speaker and their times on the call's clock (research §1.2). It also owns the models: the manifest of
what may be downloaded, and the store that installs a package whole or not at all — the app's only
network traffic (D5).

It deliberately does **not**: record (that is `app` and the companion); name voices or recognise them
across meetings (B-19);
store meetings (`store`, B-20); decide when a recording is transcribed or show progress — the app does,
`Processor` (B-36);
download anything unasked — `ModelStore.install` is called by whoever asks the user.

**What exists:** transcription with Parakeet TDT 0.6B v3, the level cut, `transcript.json`, the
manifest and the store, and a command that times one recording
([B-17](../backlog/B-17-transcription-pipeline.md)); diarization of the call with pyannote and
TitaNet small (WeSpeaker until B-06), the clusters one person was split into merged back by their own
embeddings, the echo rule, speakers on segments and an embedding per voice
([B-18](../backlog/B-18-diarization-and-voice-matching.md)). Voice matching (B-19) is
the store's, on import: the pipeline never reports `PipelineStage.VoiceMatching`; the app's processor
reports it while the store imports the meeting (B-56). The live layer ([B-78](../backlog/B-78-live-recognition-while-recording.md)):
`LiveTranscription` reads the channels while the recorder writes them, cuts each by `LiveRegions`
(the level cut's rules, its threshold over the channel so far), recognizes each region as it closes
and appends it to `live.jsonl`; after stop, `TranscriptionPipeline` keeps every live region whose frames
and model match its own cut and recognizes the rest. **Not yet observed:** a recording made by the app on a real call (B-03).

## 2. API contracts

* **Reads:** a recording directory as the [app](app.md) writes it — `call.wav`, `mic.wav`, `end.json`
  (section 3a there).
* **Writes too:** `call.opus`, `mic.opus` — a processed recording's channels as Ogg Opus at 96 kbit/s,
  encoded and decoded in the JVM by Concentus, vendored under `org.concentus` (B-55).
* **Reads too:** `meta.json`'s `participants`, whose number is the call's number of voices.
* **Reads and writes, while recording (B-78):** `live.jsonl`, one `LivePiece` per line: channel, the
  region's first and end frame, start and end on the call's clock, text, tokens with their times, the
  model. `live-log.jsonl`, one line per piece with no text: when it closed and when its text was
  ready (ms from the layer's start), its wait and decode time, the queue, the process's CPU load
  (research D18). `live-done.json`, rewritten whole as the layer reads and recognizes: per channel, the
  seconds on the call's clock before which no piece can still be written, `LiveProgress` (B-82).
* **Writes:** `transcript.json` beside them, the `Transcript` class: the models, the call's length, the
  speech cut out, the wall time per stage; the segments, each with its channel (`call` or `microphone`),
  start, end, text and speaker (`me`, `voice-<n>`, or none); the voices with their seconds and
  embedding; the diarizer's turns; how many microphone pieces were dropped as echo; and how many
  regions were kept from `live.jsonl` (`liveReused`).
* **Auth tiers:** none; a library inside the app's process.

## 2a. Code anchors

| File | What is there |
|---|---|
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/TranscriptionPipeline.kt` | a recording to a transcript: channels, offsets, pieces, progress |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/SpeechRegions.kt` | the level cut: threshold, joins, pads, the split of a long piece |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/LiveRegions.kt` | the same cut one frame at a time, each region out as soon as it is closed |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/LiveLines.kt` | which live pieces may be handed out, settled against the echo window, and which are echoes by the words rule (B-79) |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/LiveTranscription.kt` | the live layer: the growing WAVs read, cut and recognized; `live.jsonl`, `live-log.jsonl` |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/LiveRegionsTest.kt` | the live cut equal to the after-stop cut on a fixed floor, and how soon a region goes out |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/LiveTranscriptionTest.kt` | live pieces kept after stop with the transcript unchanged; a piece cut differently, another model's, a cut line |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Recognizer.kt` | the recognizer's interface, its words, and Parakeet behind sherpa-onnx's Java API |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Diarizer.kt` | the diarizer's interface, and pyannote segmentation with a speaker embedding, TitaNet small by default |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Attribution.kt` | the echo rule, a piece split by voice, crumbs folded and one person's clusters merged, the voices' numbering |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Resampler.kt` | any rate to the diarizer's 16 kHz, block by block |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Transcript.kt` | what `transcript.json` holds |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/PcmWav.kt` | 16-bit WAV read in pieces, any chunk layout, a crashed header |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/OggOpus.kt` | Ogg Opus written from a WAV, and read from any second by its pages |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/RecordingCompression.kt` | a processed recording's WAV to Ogg Opus, checked whole before the WAV goes |
| `pipeline/src/main/java/org/concentus/` | Concentus, the pure-Java port of libopus, at lostromb/concentus@3885c4e (BSD-3, its LICENSE in `META-INF/concentus/`) |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Models.kt` | the manifest, and the store that installs a package |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Transcribe.kt` | `transcribe <recording>`: one recording timed |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/PipelineStage.kt` | the three stages `Meeting_Processing` shows |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/TranscriptionPipelineTest.kt` | two channels at two rates through a fake recognizer and diarizer: times, offsets, speakers, echo, progress, the file |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/AttributionTest.kt` | the echo rule, the split by voice, the nearest turn, the numbering |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/WeSpeakerTest.kt` | the real diarizer on a public meeting, when its models are installed |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/ModelStoreTest.kt` | a package served on loopback behind a redirect: installed, or refused on size, digest, contents, status |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/ParakeetTest.kt` | the real model on its own sample, when it is installed |

## 3. How it is built

`./gradlew :pipeline:check`; `make build` runs it with the rest. sherpa-onnx is not on Maven (research
§1.2): the build fetches its two release jars once into Gradle's home, by URL, and checks each against
the digest the release states (`PinnedJar` in `pipeline/build.gradle.kts`); a machine that has them builds
offline.

| Setting | Default | What for |
|---|---|---|
| `PISAR_MODELS` | the research cache, for `ParakeetTest` only | where the installed models are |
| `-Precording`, `-Pmodels` | — | `./gradlew :pipeline:transcribe`: the recording to time and the models to use |

**Speed** on the stand, both channels of a 48 kHz recording, the microphone carrying the whole call:
transcription at RTF 0.106–0.150, an hour in 6–9 minutes (`docs/research/rq3/b17/README.md`); with the
call diarized, RTF 0.44–0.50, an hour in 26–30 minutes, 1.9 GB at peak
(`docs/research/rq4/b18/README.md`). **Live**, beside a recording at real time on the stand: text 0.65 s
after a piece closes at p95, 0.2 of a core on average (`docs/research/rq10/README.md`).

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Library | `sherpa-onnx-jvm-2.0.1.jar`, and the native jar of the OS the build runs on: `sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar`, or `…-win-x64-2.0.1.jar` on Windows ([B-67](../backlog/B-67-pipeline-on-windows.md)) | the runtime: recognition, later diarization (research §1.2, consequence 1) |
| Library | Concentus, vendored source at lostromb/concentus@3885c4e, BSD-3 | Ogg Opus encoding and decoding of a processed recording (B-55): no native code, so it runs wherever the JVM does |
| Model | Parakeet TDT 0.6B v3 int8, 487 MB, CC BY 4.0 | transcription, Russian and English (research §1.2, consequence 6) |
| Model | pyannote segmentation 3.0 int8, a 7 MB package, MIT | where speech is and where it overlaps (diarization) |
| Model | NVIDIA TitaNet small, 40 MB, Apache-2.0 (the NeMo toolkit's) | the voice embedding: clustering, and each voice's embedding (B-06; research §1.2, consequence 7) |
| System | `tar`: `/usr/bin/tar` on macOS, `%SystemRoot%\System32\tar.exe` (bsdtar) on Windows ([B-61](../backlog/B-61-model-packages-unpack-on-windows.md)) | unpacking a `.tar.bz2` package |

## 8. Quirks

* **Each channel is transcribed on its own.** The microphone is the owner by construction (research D9);
  a mix would lose that. The cost: without headphones the call is transcribed twice, once from each
  channel, and the two copies are B-18's to fold.
* **The level cut is not a voice detector** (research §1.2, consequence 4, amended). A room, a fan or
  typing above the microphone's floor becomes a piece; the recognizer answers it with no text and no
  segment is made.
* **The runtime logs to stderr once per piece** ("Creating a resampler") when the audio is not 16 kHz,
  which the recorder's never is. Harmless, and loud.
* **A package is whole or absent.** It is unpacked beside its place and moved in one step; a failed
  download, digest or unpack leaves nothing that `isInstalled` would count.
* **Two of the three packages have no digest of their own.** GitHub states none for release assets older
  than its digests; the manifest holds the SHA-256 of every file inside instead, read from the packages
  B-34 downloaded from the same URLs, and the store checks those after unpacking.
* **The diarizer takes the whole call at 16 kHz in memory**: 230 MB an hour, beside the models. Peak was
  1.9 GB on the stand with all three models loaded.
* **The resampling filter moves the diarization.** Two filters 1 dB of SNR apart gave one meeting 19.4 %
  and 15.0 % DER (research §1.2, consequence 8). `Resampler`'s cutoff and width are measured choices; a
  change to them is re-measured on the AMI recordings before it merges.
* **The echo rule works on text**, Daisy's rule (research §1.6, consequence 7): no signal processing, and
  a one-word reply the call also said within 2 s before it is dropped with the echo. The window ends 0.5 s
  after the piece (`Attribution.ECHO_AFTER_SECONDS`, B-83).
