---
id: B-78
title: "The app recognizes each piece while the recording runs, and keeps that text for after stop"
status: done
priority: P1
size: L
stage: stage-8-live
blocked_by: [B-77]
---

# B-78 — The app recognizes each piece while the recording runs, and keeps that text for after stop

The recorder writes `call.wav` and `mic.wav`, and nothing reads them until stop
(`Processor`, B-36). Research D18 (the owner, 2026-12-16): the app recognizes pieces as they close when a setting
is on, and the setting is off by default.

- **The decision and its reason.** The live layer reuses the pipeline's level cut and recognizer, and
  adds no model. The channel says who spoke: the microphone is «Я», the call is «Собеседник». Separate
  voices on the call channel stay with the after-stop diarization, which needs the whole call
  (`docs/services/pipeline.md` §8). Live lines go through the echo rule's text check (2 s) so that a
  call heard by the microphone is not written twice.
- **The setting.** «Live transcript» in Settings, off by default. Off, the recorder behaves as today,
  and no model is loaded during the call.
- **The measurement (D18).** Per recording, the live layer appends one line per piece to a log beside
  the recording: channel, start, length, close time, text-ready time, queue length. It holds no text.
  Every call recorded with the setting on is an RQ10 run, read against B-77's thresholds.
- **After stop.** B-77 found live and after-stop text equal on the stand. So the processor reuses the live pieces
  and runs only diarization, the echo rule and import. When the setting is off, or the live
  layer did not finish a channel, the after-stop pipeline runs as today.
- The live text is written beside the recording (a `live.jsonl` appended per piece, or similar), so a
  crash keeps it and MCP can read it (B-79).
- Rejected: naming call voices live by matching each piece's embedding against the known profiles.
  It needs TitaNet loaded during the call, and the match on one short piece is unreliable. It is a
  candidate for later, measured on its own.
- Not covered: the screen (B-80), MCP (B-79).

- AC: with the setting off (the default), a recording loads no model during the call and processes
  exactly as before.
- AC: with it on, each closed piece's lag and the queue are logged beside the recording, without text.
- AC: during a recording, each closed piece's text reaches the app within B-77's measured lag, with
  its channel and its time on the call's clock.
- AC: a crash mid-call leaves the text recognized so far on disk.
- AC: after stop, the meeting's transcript is what the after-stop pipeline would produce, held by a
  test over a recorded fixture.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/processing/Processor.kt`,
  `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/TranscriptionPipeline.kt`,
  `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/SpeechRegions.kt`.

## Findings, 2026-12-16

- **Built.** `LiveRegions` is the level cut one frame at a time. Its threshold is taken over the channel so
  far, recomputed every second. `LiveTranscription` reads the growing WAVs through `PcmWav`, which now
  follows a file whose header claims no data. So a live piece is the same samples the after-stop pipeline
  reads. `TranscriptionPipeline` keeps a region from `live.jsonl` when its channel, frames and model match
  its own cut, and recognizes the rest. `Transcript.liveReused` counts what it kept.
- **In the app.** «Текст во время звонка» is under «Звук» in Settings, kept in `live-transcript` in the data
  root, off when absent. On, `LiveRecordingStarter` starts the layer beside each recording if Parakeet is
  installed. The recording is reported ended only after the layer has recognized what was left and
  released its model, so processing never holds two copies of it.
- **The switch is drawn only in the app.** `SettingsScreen` leaves it out when `live` is null, as every
  design fixture does. The design has no artboard for it, so the goldens are unchanged. Its artboard
  belongs with B-80's.
- **Held by tests:**
  - `LiveRegionsTest`: on a fixed floor the live cut equals `SpeechRegions`, including a monologue cut
    twice. A region goes out within a pause of its last loud frame.
  - `LiveTranscriptionTest`: pieces are recognized during a growing recording at two rates. The
    microphone's are on the call's clock. The log has no text. After stop every region is kept, the
    recognizer is not called, and the segments equal a run without the live file. A piece one frame off,
    another model's piece, and a line cut short by a crash are recognized again or skipped.
  - `LiveRecordingTest`: with the switch off, the recorder's own handle and no model. With it on, the
    last piece is on disk and the model is released before `stop` returns.
  - `SettingsScreenTest`: the switch is off at first and turning it on is kept.
  - Mutants killed: reuse disabled; the cut point at the loudest frame; the short-region filter dropped;
    no final flush; `stop` not waiting for the layer. One survived: splitting a long region 40 frames
    later changes only when the piece goes out, not the cut. That is latency, which the stand runs measure.
- **Not observed yet:** a call recorded by the app with the switch on. That is the first RQ10 run in the
  product (D18): `live-log.jsonl` against B-77's thresholds, and `liveReused` against the number of
  regions, which tells whether the live floor cuts real calls the way the whole-call floor does.
- **Memory, to watch.** With the switch on, Parakeet is held for the whole call (the spike's process peaked
  at 1.45 GB). If the previous recording is still being processed, its 1.9 GB peak runs beside it. Nothing
  stops that today.
