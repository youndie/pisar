---
id: B-50
title: "The menu bar item drawn to the design: Idle, Recording, Processing"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: []
---

# B-50 — The menu bar item drawn to the design: Idle, Recording, Processing

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The menu bar item as the design draws it (`PisarMenuBarView`): the wave outline when idle, filled with the timer beside it while recording, a dashed ring while processing, and the popover under it. Today it is AWT's `Tray` with a drawn dot and a native menu; whether Compose can show the design's popover from the menu bar is read first, and if it cannot, the item says so as a question.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `MenuBar_Idle`, `MenuBar_Recording`, `MenuBar_Processing` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `app/.../Main.kt` (the `Tray`).
- Anchors: `app/`.
