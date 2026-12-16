---
id: feature-transcribe
title: Transcribe a recorded call
type: feature
status: active
owner: unassigned
involved_services:
  - pipeline
  - app
client_entries: []
api: []
tags: [pipeline]
---

# Transcribe a recorded call

**What exists** ([B-17](../backlog/B-17-transcription-pipeline.md)): the `pipeline` module turns a
recording directory into `transcript.json`, with Parakeet TDT 0.6B v3 on this Mac, inside the speed bar
on two public meetings; the models install from a manifest. The segments carry speakers since B-18
([feature-speakers](feature-speakers.md)). The app runs it on every recording it stores, installs the
models when the owner agrees, shows the stages and imports the result into the store
([B-36](../backlog/B-36-the-app-transcribes-what-it-records.md)). Known voices are named on import (B-19), `Meeting_Processing` is drawn (B-42), and once imported the recording is
kept as Ogg Opus (B-55). **Not yet observed:** the owner's calls — RQ3's
word error rate and the mixed Russian–English case are B-05.

## 1. Overview

After a call is recorded, pisar turns it into text on the Mac, without sending anything anywhere. The
result is a list of segments: who spoke on which channel, when, and what was said. The owner's
microphone is one channel and the call is the other, so the owner's words are told apart from
everyone else's before any speaker is recognized.

## 2. Business rules

* Transcription runs locally; the only network traffic is downloading a model, from its manifest
  entry, checked by size and SHA-256 before it is used (D5).
* One model for Russian and English: Parakeet v3. No language is chosen per meeting (research §1.2,
  consequence 6).
* Each channel is transcribed on its own; a segment carries its channel.
* A segment's times are seconds on the call channel's clock: the microphone's are shifted by the
  difference of the channels' first host times, which the recorder writes.
* Silence is not transcribed. A piece the model hears nothing in is no segment.
* An hour of call is transcribed in at most 10 minutes on the owner's Mac (the brief's bar, RQ3).
* A model is installed whole or not at all.

## 3. Flow

1. The recording ends and is stored (feature-capture-call).
2. The app queues it; if a model is missing it says which and how big, and downloads on the owner's word.
3. Each channel's levels are read in blocks; the pieces with speech are cut out.
4. Each piece is recognized; its text, if any, is a segment.
5. The segments, sorted by start, are written to `transcript.json`; progress is reported per stage of
   `Meeting_Processing`, which a panel above the open screen shows.
6. The recording is imported into the store, and is a meeting.

## 4. Code anchors

| Service | Code |
|---|---|
| pipeline | `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/` — the pipeline, the cut, the recognizer, the models |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Recorder.kt` — the first host times in `end.json` |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/processing/Processor.kt` — the queue, the models' download, the pipeline, the import |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/ProcessingPanel.kt` — `Meeting_Processing`, `Settings_ModelDownloading`, with plain controls |

## 5. Scenarios (BDD / test cases)

### Scenario: A recorded call becomes a transcript
* **Given:** a recording with speech on the call channel and on the microphone, at different rates
* **When:** it is transcribed
* **Then:** each stretch of speech is a segment with its channel, a start and an end on the call's clock
* **And:** `transcript.json` holds the same transcript, and progress ran from 0 to 1
* **Automated:** `TranscriptionPipelineTest`, `ParakeetTest`

### Scenario: The microphone's clock is lined up with the call's
* **Given:** the microphone's first sample came half a second after the call's
* **When:** the recording is transcribed
* **Then:** the microphone's segments are half a second later than their place in `mic.wav`
* **Automated:** `TranscriptionPipelineTest.each channel's speech becomes segments on the call's clock, and the transcript is written beside the audio`, `RecorderTest`

### Scenario: Silence is not transcribed
* **Given:** a recording whose channel is silent
* **When:** it is transcribed
* **Then:** the model is never asked, and the transcript has no segments
* **Automated:** `TranscriptionPipelineTest.a silent recording is an empty transcript`

### Scenario: An hour is transcribed in ten minutes
* **Given:** a recording of 17–25 minutes at 48 kHz with speech on both channels
* **When:** it is transcribed on the owner's Mac
* **Then:** it takes at most a sixth of its length
* *Checked by hand*, not by a test — it needs the model and the audio: RTF 0.106 and 0.150 on two AMI
  meetings (`docs/research/rq3/b17/README.md`)

### Scenario: A stored recording becomes a meeting by itself
* **Given:** the models are installed
* **When:** a recording is stopped and stored
* **Then:** it is transcribed and diarized, one recording at a time, and is a meeting in the store
* **And:** the models are let go after each recording
* **Automated:** `ProcessorTest.recordings are processed one after another, each loading the models and letting them go`, `RealEnginesTest`

### Scenario: Missing models are asked for, not fetched
* **Given:** a model processing needs is not installed
* **When:** a recording is stored
* **Then:** it waits, and the owner is told which models and how many megabytes
* **And:** when they agree, the models come down with their progress shown, and the recording goes on
* **Automated:** `ProcessorTest.with its models missing a recording waits for the owner, who is told which and how big`, `ProcessorTest.agreed to, the models come down and the recording becomes a meeting`

### Scenario: A model is installed whole or not at all
* **Given:** a package whose size, digest or contents are not what the manifest states
* **When:** it is installed
* **Then:** it is refused with the reason, and nothing of it counts as installed
* **Automated:** `ModelStoreTest`

## 6. Out of scope

* Who said what: [feature-speakers](feature-speakers.md).
* Summaries, or any language model (D3).
* The text during the call is a separate layer behind a setting, off by default (research D18; B-78), and
  what it recognized is reused here when its piece matches.

## 7. Quirks

* **Without headphones the call is transcribed twice**, once from each channel, since the microphone
  hears the speakers; the microphone's copy is dropped afterwards by the echo rule of
  [feature-speakers](feature-speakers.md), so the time is spent either way.
* **The level cut keeps a noisy room as speech** and spends time on it; the recognizer returns nothing
  for it. On the noisier of the two meetings 77 % of each channel was kept.
* **Numbers and English terms are spelled as the model spells them.** Whether that matches how the
  owner writes them is RQ3's question to settle first (research §1.2, consequence 6).
