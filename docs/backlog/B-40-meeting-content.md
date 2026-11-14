---
id: B-40
title: "Meeting_Content: a meeting's transcript opens beside the sidebar"
status: open
priority: P2
size: L
stage: stage-5-ui
blocked_by: []
---

# B-40 — Meeting_Content: a meeting's transcript opens beside the sidebar

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The meeting view the sidebar's rows open (`PisarMeetingView`): the header with the title, the date, the participants as stickers that filter the turns, and the player bar; under it the transcript as the kit's `ToonTranscriptTurn`s from the store's segments and speakers, 640 dp at most, with the kit's scrollbar. Selecting a row in the sidebar opens it; the selected row lies on its plate.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_Content` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: a new `docs/screens/screen-meeting.md`; the store's `segments`, `speakers`, `meeting`.
- Anchors: `app/`.
