---
id: B-45
title: "Meeting: naming voices — AutoNamed, UnnamedSpeakers, AddParticipant, ReassignTurn, Speakers_Naming"
status: open
priority: P2
size: L
stage: stage-5-ui
blocked_by: [B-40]
---

# B-45 — Meeting: naming voices — AutoNamed, UnnamedSpeakers, AddParticipant, ReassignTurn, Speakers_Naming

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

What the design does with voices in a meeting: a voice named by its profile and marked so (`AutoNamed`); voices without a name with a way to name them (`UnnamedSpeakers`), the naming sheet with a fragment to hear, candidates and merge (`Speakers_Naming`); adding an expected participant from the header (`AddParticipant`); moving one turn to another speaker (`ReassignTurn`). Each change goes to the store and, for a name, to a voice profile.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_AutoNamed`, `Meeting_UnnamedSpeakers`, `Meeting_AddParticipant`, `Meeting_ReassignTurn`, `Speakers_Naming` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/features/feature-speakers.md`; the store's `profiles`.
- Anchors: `app/`.
