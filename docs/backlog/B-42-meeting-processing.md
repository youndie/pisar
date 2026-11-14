---
id: B-42
title: "Meeting: Processing and Failed for a meeting not yet transcribed"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-40]
---

# B-42 — Meeting: Processing and Failed for a meeting not yet transcribed

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

A stored recording before its transcript: the stages the processor reports in the meeting's place (`Processing`), and a failed processing with its reason and a retry (`Failed`). Today `ProcessingPanel` shows them above whatever screen is open; the design puts them in the meeting.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_Processing`, `Meeting_Failed` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `app/.../processing/Processor.kt`, `ProcessingPanel.kt`.
- Anchors: `app/`.
