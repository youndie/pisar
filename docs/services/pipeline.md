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

Turns a recording directory into a transcript: speech cut out of each channel, each piece recognized,
segments with their times on the call's clock (research §1.2). It also owns the models: the manifest of
what may be downloaded, and the store that installs a package whole or not at all — the app's only
network traffic (D5).

It deliberately does **not**: record (that is `app` and the companion); name speakers (B-18, B-19);
store meetings (`store`, B-20); decide when a recording is transcribed or show progress (the app, B-36);
download anything unasked — `ModelStore.install` is called by whoever asks the user.

**What exists** ([B-17](../backlog/B-17-transcription-pipeline.md)): transcription with Parakeet TDT
0.6B v3, the level cut, `transcript.json`, the manifest and the store, and a command that times one
recording. **What is target:** diarization and voice matching, the other two stages of `PipelineStage`
(B-18, B-19). **Not yet observed:** a recording made by the app on a real call (B-03).

## 2. API contracts

* **Reads:** a recording directory as the [app](app.md) writes it — `call.wav`, `mic.wav`, `end.json`
  (section 3a there).
* **Writes:** `transcript.json` beside them, the `Transcript` class: the model, the call's length, the
  speech cut out, the wall time, and the segments, each with its channel (`call` or `microphone`), start,
  end and text.
* **Auth tiers:** none; a library inside the app's process.

## 2a. Code anchors

| File | What is there |
|---|---|
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/TranscriptionPipeline.kt` | a recording to a transcript: channels, offsets, pieces, progress |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/SpeechRegions.kt` | the level cut: threshold, joins, pads, the split of a long piece |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Recognizer.kt` | the recognizer's interface and Parakeet behind sherpa-onnx's Java API |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/PcmWav.kt` | 16-bit WAV read in pieces, any chunk layout, a crashed header |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Models.kt` | the manifest, and the store that installs a package |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Transcribe.kt` | `transcribe <recording>`: one recording timed |
| `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/PipelineStage.kt` | the three stages `Meeting_Processing` shows |
| `pipeline/src/test/kotlin/io/github/youndie/pisar/pipeline/TranscriptionPipelineTest.kt` | two channels at two rates through a fake recognizer: times, offsets, progress, the file |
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

**Speed** on the stand, both channels of a 48 kHz recording, the microphone carrying the whole call: RTF
0.106–0.150, an hour in 6–9 minutes, 1.4–1.6 GB at peak (`docs/research/rq3/b17/README.md`).

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Library | `sherpa-onnx-jvm-2.0.1.jar`, `sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar` | the runtime: recognition, later diarization (research §1.2, consequence 1) |
| Model | Parakeet TDT 0.6B v3 int8, 487 MB, CC BY 4.0 | transcription, Russian and English (research §1.2, consequence 6) |
| System | `/usr/bin/tar` | unpacking a `.tar.bz2` package |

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
