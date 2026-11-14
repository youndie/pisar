---
id: B-51
title: "Meeting: AutoNamed and UnnamedSpeakers — the banners over the transcript"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-45]
---

# B-51 — Meeting: AutoNamed and UnnamedSpeakers — the banners over the transcript

The banner `PisarMeetingView` lays under the header: «Узнаны по голосу:» with each voice a profile named,
its sticker and «Отменить» (`MeetingStore.undoAutoName`); or «N голосов без имени.» and «Дать имена»,
which opens the naming sheet (B-52). The banner is the design's `sheet` filled with `chipSelected` and a
3 dp shadow; toon-core's `ToonPanel` is paper only, so the kit needs a fill (and shadow) for it first.


Split from [B-45](B-45-meeting-speakers.md) on 2026-11-14.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_AutoNamed`, `Meeting_UnnamedSpeakers` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/features/feature-speakers.md`; `PisarMeetingView` and `PisarNamingSheet` in
  `reference/design/project/`.
- Anchors: `app/`.
