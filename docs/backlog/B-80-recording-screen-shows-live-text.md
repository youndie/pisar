---
id: B-80
title: "The recording screen shows the live text"
status: open
priority: P2
size: M
stage: stage-8-live
blocked_by: [B-78]
---

# B-80 — The recording screen shows the live text

`Recording_Recording` shows levels, the title and the participants, and says «Транскрипт появится
после остановки». With B-78 there is text to show while the call runs.

- **The design comes first.** The frozen design (reference/design/) has no artboard with live text, and
  every built state is held to a reference (`scripts/design-coverage.py`). New artboards are asked of
  the design project: the recording screen with live lines («Я» and «Собеседник»), with few lines and
  with many, in the three themes. Built without them, the screen would have nothing to be measured
  against.
- The line under the panel changes: the transcript is no longer only «после остановки».
- Not covered: naming voices live (B-78 rejected it for now).

- AC: the new states are in the design, with reference PNGs and fixtures, and the screen matches them
  within the project's parity tolerance.
- AC: the text follows the call without the panel jumping when a line arrives.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt`,
  `reference/design/`.
