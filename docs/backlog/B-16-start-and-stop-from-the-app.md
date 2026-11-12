---
id: B-16
title: "Start and stop a recording from the window and from the menu bar"
status: open
priority: P1
size: M
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-14]
---

# B-16 — Start and stop a recording from the window and from the menu bar

Three entries start a recording in the design: the record button in the title bar, the menu bar
popover, the button on the empty library. Stage 1 needs them to work, not to match the design.

- **The decision and its reason.** Build the state machine of the `Recording` screen — `Setup`,
  `SetupNoSource`, `Starting`, `StartFailed`, `Recording`, `Silent`, `Stopping` — with plain
  controls. The states and their names are the contract; the drawing is stage 5.
- The menu bar's quick start records with the last source and no sheet.
- Rejected: waiting for the nine desktop components. Stage 1's exit is a recorded call, and the
  state machine is what the screenshot tests of stage 5 will be hung on.
- Not covered: toon-ui drawing and parity; the participants field's suggestions, which need the
  store.

- AC: every state of the screen document is reachable by hand, and each has a test that names it.
- Anchors: `app/`, `docs/screens/screen-recording.md`.
