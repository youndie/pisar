---
id: B-47
title: "Recording drawn to the design: the setup sheet over the window and the panel"
status: open
priority: P2
size: L
stage: stage-5-ui
blocked_by: []
---

# B-47 — Recording drawn to the design: the setup sheet over the window and the panel

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The seven states the app has with plain controls, drawn as the design draws them: the setup sheet as a two-column sheet over the window under a scrim (`PisarRecordSetup`), its participants field (`PisarParticipantsField`), and the recording panel with the kit's level meters (`PisarRecordingView`). The goldens B-27 holds move to the design's drawing; parity is measured at both sizes.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Recording_Setup`, `Recording_SetupNoSource`, `Recording_Starting`, `Recording_StartFailed`, `Recording_Recording`, `Recording_Silent`, `Recording_Stopping` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/screens/screen-recording.md`.
- Anchors: `app/`.
