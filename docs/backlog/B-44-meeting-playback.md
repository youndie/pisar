---
id: B-44
title: "Meeting: Playing and AudioDeleted"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-40]
---

# B-44 — Meeting: Playing and AudioDeleted

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The player: play from a turn, the turn being played marked with its wave, the bar's time; and a meeting whose audio has gone by retention or by hand (`AudioDeleted`), which keeps its transcript and cannot play. The delete buttons the retention feature names as target are here too.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_Playing`, `Meeting_AudioDeleted` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/features/feature-retention.md`; the store's `audio`.
- Anchors: `app/`.
