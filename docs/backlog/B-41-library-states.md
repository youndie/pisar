---
id: B-41
title: "Library: Content, Recording, SearchResults and NoResults"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-40]
---

# B-41 — Library: Content, Recording, SearchResults and NoResults

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The sidebar's other four states over the meeting view: a meeting selected (`Content`); a recording pinned above the list while another meeting is read, which returns to the recording panel on a click (`Recording`); a search across titles, participants and text with a snippet per row and the meeting opened with its matches (`SearchResults`, needs B-43's marks or draws them itself); nothing found, in one line (`NoResults`).

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Library_Content`, `Library_Recording`, `Library_SearchResults`, `Library_NoResults` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/screens/screen-library.md`; `MeetingStore.search`.
- Anchors: `app/`.
