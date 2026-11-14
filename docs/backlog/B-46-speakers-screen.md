---
id: B-46
title: "Speakers: the people pisar knows by voice"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: []
---

# B-46 — Speakers: the people pisar knows by voice

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The «Голоса» row of the sidebar and its screen (`PisarSpeakersView`): nobody yet (`Empty`), the list with each person's sticker, name, voice profiles and meetings (`Content`), merging two voices (`Merge`) and deleting a profile (`DeleteProfile`) behind the kit's dialog.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Speakers_Empty`, `Speakers_Content`, `Speakers_Merge`, `Speakers_DeleteProfile` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: a new `docs/screens/screen-speakers.md`; the store's `profiles`.
- Anchors: `app/`.
