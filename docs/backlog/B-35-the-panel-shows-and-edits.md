---
id: B-35
title: "The panel shows two live levels, and the sheet picks the microphone"
status: done
priority: P2
size: M
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-16]
---

# B-35 — The panel shows two live levels, and the sheet picks the microphone

B-16 built the `Recording` screen's states with plain controls and left out what the design puts inside
them beyond the states: the panel draws "microphone" and "call" as two live levels, the sheet shows the
microphone's device and its live level, and the panel lets the title and the participants be edited
after a quick start, which starts with neither. Today the panel shows a timer and stop, the sheet says
«Микрофон: по умолчанию», and the title and participants are written to `meta.json` once, at the start.

- **The decision and its reason.** The levels come from the frames the recorder already receives — the
  peak per channel, at most a few times a second — not from a second stream: the companion already
  sends every buffer. The sheet's microphone level is the exception, since nothing streams before
  `start`; it needs a protocol message (a minor version) for the input devices and a level-only
  monitor. Editing after the start rewrites `meta.json` in place, so a quick start can be named in the
  panel, as the design's scenario 1 says.
- Rejected: computing levels in the UI from the WAV files — they are written as frames arrive, and
  reading them back races the writer.
- Not covered: the drawing of the levels (stage 5); suggestions from known participants, which need the
  store (B-20).

- AC: during a recording both levels move with the sound on their channel and fall when it stops; on
  the sheet the microphone can be chosen from the input devices and its level moves; a title edited in
  the panel is the title in `meta.json` when the recording ends.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/recording/`, `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt`, `docs/api/endpoint-companion-protocol.md`.

## Done, 2026-11-13

- **The panel's levels** come from the frames the recorder writes: each channel's highest peak of
  every 100 ms of host time (`LevelMeter`), shown as a bar in decibels from −60 to full scale. A
  channel that goes quiet reads quiet within the next 100 ms; the levels empty when the recording ends.
- **The sheet's microphone** takes protocol 0.2 (`listInputs`, `monitor`, `level`): a companion of its
  own lists the inputs, another holds the chosen microphone while the sheet is open and reports only its
  level. Choosing an input moves the monitor to it; the monitor is closed before the recording's
  companion starts, on Enter and on the menu bar's quick start alike; the recording takes the chosen
  UID. A 0.1 companion, or inputs that cannot be listed, leave the default microphone alone.
- **The panel edits** the title and the participants; each edit rewrites `meta.json` whole (a
  temporary file moved over it), and an edit after the end is ignored, so a discarded call's directory
  is not brought back.
- **Found on the way:** with the microphones listed the sheet is taller than a small window, so the
  sheet and the panel scroll. And a monitor opens the microphone, so the system's microphone prompt is
  expected on the first sheet rather than at the first start (not observed, B-03).
- **Verified:** the acceptance criteria through the screen (`RecordingScreenTest`, two new tests), the
  controller (`RecordingLevelsTest`), the recorder on a companion over pipes (`RecorderTest`), the
  monitor and the inputs through the client (`MicrophonesTest`), the companion's session and meter
  (`CompanionSessionTests`, `LevelMeterTests`), both fixtures rewritten for 0.2 and read by the other
  side, and `listInputs` from the real binary on both ends (`BinarySmokeTests`, `RealCompanionTest`).
  Not observed: a monitor or a recording on a real microphone, which asks for the permission (B-03).
- **Mutants:** 18, each killed — 14 in the app (the levels never reported, the meter keeping the
  latest peak or reading half the decibels, an edit after the end, an edit dropping the participants,
  the monitor ignoring the chosen microphone or left open at the start, the recording not taking the
  sheet's microphone, an unlisted microphone taken, no monitor on the sheet, levels kept after a stop,
  a panel title not told, the call's bar showing the microphone, the radio group always picking the
  default) and 4 in the companion (its meter keeping the latest peak, a monitor streaming audio, a
  start over a monitor, a stop leaving the monitor).

