---
id: B-52
title: "Speakers_Naming: the sheet that names a voice"
status: open
priority: P2
size: L
stage: stage-5-ui
blocked_by: [B-45]
---

# B-52 — Speakers_Naming: the sheet that names a voice

«Кто это?» over the meeting under a scrim (`PisarNamingSheet`): the voice's sticker, its count of turns and
time, a fragment to hear with its own player, three of its lines; the candidates — the expected who never
spoke, the known people with the likeliest voice marked, a new name — and «Тот же голос, что и…»,
«Пропустить», «Это …». Choosing names every turn of the voice and its profile (`MeetingStore.nameSpeaker`);
merging two voices of one meeting has no store operation yet.


Split from [B-45](B-45-meeting-speakers.md) on 2026-11-14.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Speakers_Naming` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/features/feature-speakers.md`; `PisarMeetingView` and `PisarNamingSheet` in
  `reference/design/project/`.
- Anchors: `app/`.
