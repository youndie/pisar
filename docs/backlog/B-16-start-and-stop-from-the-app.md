---
id: B-16
title: "Start and stop a recording from the window and from the menu bar"
status: done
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

## Done, 2026-11-13

- **The states** are `RecordingState` in `RecordingController.kt`; the screen, in `RecordingScreen.kt`,
  tags each state's root with its design name, `Recording_<State>`, and the tests find it by that name.
  `RecordingScreenTest` clicks through every state on the real content with a fake companion behind
  the controller — the sheet, Enter, start, the busy states, a refusal and its retry, silence, stop —
  and draws each one once more on its own. `RecordingControllerTest` covers every transition. 11
  mutants of the new rules, and 3 of the participants, each killed by a named test.
- **The three entries:** appframe's `actions` slot holds the title bar's button, which shows the timer
  while recording; Compose Desktop's `Tray` is the menu bar item, a ring or a red dot, with «Записать»,
  «Остановить запись», «Открыть окно», «Выйти»; the empty screen has its button.
- **Decided on the way**, each in the screen document: the sheet asks a companion launched for the
  question (0.16 s with the launch, on the stand); a source list that cannot be had is `StartFailed`;
  the quick start with no recording before it opens the sheet rather than recording all system sound
  unasked; closing the window while recording hides it; «Выйти» stops the recording first, so its WAV
  headers are patched. A companion binary that is not there is now a `CompanionException`
  (`no_companion`) instead of an `IOException` escaping the controller's thread, and it leaves no empty
  directory.
- **The participants field** is in, without suggestions: names separated by commas, into `meta.json`
  as the expected others, which B-18 counts.
- **Moved out:** the live levels, the microphone's choice and editing the title and participants in
  the panel are [B-35](B-35-the-panel-shows-and-edits.md).
- **Not seen with eyes:** the real window. It launched without an exception (`./gradlew :app:run` with
  the real companion), but access to look at it was declined, so the states were verified on the real
  content in tests, not in the window. `Recording`, `Silent` and `Stopping` on a real call need the
  permissions (B-03).
- **A document corrected:** the companion protocol said `start` for a source that is gone answers
  `error`; the companion does not check that an application plays and taps it by bundle id, so what
  the system does then is not observed (B-03).
