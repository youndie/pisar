---
id: B-14
title: "The app launches the companion and records a call to a file"
status: done
priority: P1
size: M
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-13]
---

# B-14 — The app launches the companion and records a call to a file

The app owns the lifecycle: it starts the companion, speaks the protocol, writes both channels with
their timestamps, and survives the companion dying.

- **The decision and its reason.** One recording is one meeting in the making: audio on disk under
  the app's data directory, with the gaps the protocol reported kept beside it. The file format is
  whatever the pipeline candidates of RQ3 read without conversion.
- A companion that exits or stops answering ends the recording with what was captured and says so;
  it is never restarted silently into the same file.
- Rejected: holding the recording in memory until stop. A two-hour call and a crash is a lost call.
- Not covered: transcription (B-17); the store's schema (B-20) — until it exists a recording is a
  directory.

- AC: stage 1's exit — a real call recorded end to end from the app, both channels playable.
- AC: killing the companion mid-call leaves a playable file and a recorded reason.
- Anchors: `app/`, `companion-macos/`.

## Result, 2026-11-13

- `Recorder` launches the companion (`OsCompanionProcess`), shakes hands, asks it to start, and writes
  the recording to a directory of its own as frames arrive: `call.wav` and `mic.wav` in 16-bit PCM,
  the file format the pipeline reads without conversion (research §1.2); gaps as silence of their
  length, listed in `gaps.jsonl`; events in `events.jsonl`; and `end.json` with the reason. Layout in
  [app](../services/app.md), "A recording on disk".
- A companion that exits ends the recording with what it has, reason `companion_exited`, and is not
  restarted into the same files; a refused start or a companion of another major leaves no directory.
- 16 app tests: a fake companion over pipes for stop, a gap, a crash, a refusal, a version and an
  event; the WAV header byte by byte; and the real companion binary over its pipes. Six mutants die.
- **"A real call recorded end to end from the app" moves to B-03 (research D17):** it needs the
  system's permissions, which only the owner grants, and is the first thing done in use.
