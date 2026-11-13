---
id: B-17
title: "A recorded call becomes a transcript"
status: done
priority: P1
size: L
stage: stage-2-pipeline
epic: feature-transcribe
---

# B-17 — A recorded call becomes a transcript

Seed. Its shape is RQ3's result: which model or models, how a language is chosen, how a long call is
cut.

- **The decision and its reason.** `pipeline` wraps the Java API of the runtime jar (research §1.2,
  consequence 1) and reports progress in the three stages the design draws in `Meeting_Processing`.
- Models are downloaded from a manifest with a size and a checksum per file; that is the app's only
  network traffic (D5).
- Not covered: speakers (B-18).

- AC: a recording of B-14 becomes segments with start and end times, within RQ3's speed threshold on
  the same Mac.
- Anchors: `pipeline/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Done, 2026-11-13

- **The pipeline** is `TranscriptionPipeline` in `pipeline/`: each channel's levels are read in blocks,
  the pieces with speech cut out (`SpeechRegions`), each piece recognized by Parakeet TDT 0.6B v3 through
  sherpa-onnx's Java API, and the segments — channel, start, end, text — written to `transcript.json`.
  Progress is reported per `PipelineStage`; transcription is the only stage that runs yet.
- **Within the bar:** RTF 0.150 and 0.106 on two AMI meetings shaped as the recorder writes them, both
  channels full of speech — an hour in 9.0 and 6.4 minutes, 1.4–1.6 GB at peak
  (`docs/research/rq3/b17/README.md`). The model's own English sample comes back word for word.
- **Decided on the way:** the cut is by level, not by Silero VAD (research §1.2, consequence 4,
  amended) — no model to download, and the call's silence is digital; Silero is the alternative if
  RQ3 sees words split. Each channel is transcribed on its own, so the owner's words stay the owner's.
  The runtime resamples, so the recorder's 48 kHz goes in as it is.
- **Changed outside the module:** the recorder writes each channel's first host time into `end.json`;
  without it the microphone's segments sat off by however far apart the two clocks started.
- **The models:** `ModelManifest` holds Parakeet's URL, size and SHA-256, read from the release through
  GitHub's API; `ModelStore` installs a package whole or not at all. Tested on loopback, behind a
  redirect as GitHub serves assets; no real download was made by this item.
- **The jars:** the build fetches sherpa-onnx's two release jars by URL into Gradle's home and checks
  their digests — the copies from B-34 matched GitHub's, so they were placed there and nothing was fetched.
- 16 mutants, each killed by a named test, after one that survived — the join of short pauses, which the
  test's padding hid — got a test of its own.
- **Moved out:** the app running the pipeline and installing the model is
  [B-36](B-36-the-app-transcribes-what-it-records.md).
