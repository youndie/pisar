---
id: B-80
title: "The recording screen shows the live text"
status: done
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

## Question for the owner, 2026-12-16

The item's first step cannot be taken as written. It asks the design project for new artboards, but
standalone claude.ai/design closed on 2026-12-14 (`reference/design/README.md`). The copy in
`reference/design/` is frozen, and the acceptance criterion «the new states are in the design, with
reference PNGs» rests on that project. The choices:

1. **As B-76 did, with no artboard.** «Созвон закончен?» was built without one: the screen document says
   the design has no artboard for it, and the `Recording_CallEnded_*` fixtures hold it. Here the live
   lines would be drawn from the kit's components in the panel's own style. The goldens, few lines and
   many in three themes, become the reference. This is the fastest way, but nothing outside the code says
   what the screen should look like.
2. **A departure artboard in the frozen copy.** A page under `reference/design/departures/` drawn with the
   kit's components, as `pisar-base.css` already departs. The references are rendered by
   `scripts/design-references.mjs`, and the screen is built to them with parity. The criterion stays as
   written, but the look is decided by whoever draws the page, not by a designer.
3. **Wait for a designer**, in whatever tool replaces claude.ai/design.

Until then the live text reaches agents over MCP (B-79). The screen keeps «Транскрипт появится после
остановки» even with the switch on.

## The owner's answer, 2026-12-16

«Сам сверстай» — the first choice: built as B-76 was, from the kit's components in the panel's style, with
no artboard; the fixtures, few lines and many in three themes, are the reference.

## Findings, 2026-12-16

- **Built** (`LiveTextPanel`): with the layer running for the recording, the panel lists the live lines
  under the participants. The lines are what `get_live_transcript` gives, read from `RecordingsInProgress`
  once a second, so the screen and an agent never disagree: settled microphone lines, no echoes, nothing
  empty. One side's lines run together under one sticker, «Я» or «Собеседник».
- **No artboard**, as the owner chose. The panel's own type and the kit's `ToonSpeakerSticker`; not the
  kit's `ToonTranscriptTurn`, whose play, copy and naming actions have nothing to act on during a call.
  Fixtures: `Recording_LiveFew_*` and `Recording_LiveMany_*` in the three themes,
  `Recording_LiveMany_InkGouacheLight_960x600`, `Recording_LiveEmpty_InkGouacheLight`. The panel with
  the setting off is unchanged: its goldens did not move.
- **The panel does not jump.** The text takes the room the column leaves (`weight`), so a line changes
  nothing above it; `LiveTextPanelTest` holds the participants' and the list's bounds across a new line.
  It follows the text while the turn that was last is in view. A first attempt decided by
  `isScrollInProgress`, and missed a scroll that began and ended within one frame: the test caught it.
  Mutants killed: always follow, never follow.
- **A window 600 dp high** has room for the text or the participants' field, not both: the field goes
  while the text is on. The participants can still be added on the meeting's page.
- **Corrected:** `feature-capture-call` and `feature-transcribe` still said a live transcript was out of
  scope by the owner's no; it is in since D18.
- **Not observed:** a real call with the panel on screen (as B-78 and B-79: no call recorded with the
  switch on yet).
