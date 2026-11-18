---
id: B-52
title: "Speakers_Naming: the sheet that names a voice"
status: done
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

## Done, 2026-11-14

- **The sheet** (`NamingSheet.kt`), over the window under the design's scrim where `PisarWindow` puts it:
  «Кто это?», the voice's 48 dp sticker, «23 реплики · 3 мин 10 с» (its lines, and its time — each of its
  turns to the next one), the fragment's player, three of its lines with their times; «ОЖИДАЛИСЬ, НО БЕЗ
  ГОЛОСА» — the expected who never spoke — and «ИЗВЕСТНЫЕ УЧАСТНИКИ», the profiles nearest the voice
  first, the first «похожий голос» when it is at least the store's own threshold (`VoiceMatching.NEAR`,
  0.6); «Новое имя»; «Пропустить» and «Это Оля».
- **Opened** from a turn's «Name this voice» or «Rename speaker»; «Это …» names the voice in the store
  (`nameSpeaker`, which makes or joins the profile) and reads the meeting again.
- **The store** gains `candidates` (every profile with its cosine to the voice) and `mergeVoices` (one
  voice's segments to another, the voice gone), with `EditTest`; `NamingTest` holds the page.
- **Not built:** «Тот же голос, что и…» is drawn inert — choosing the other voice needs a step the design
  does not draw, though the store can merge; the fragment's play is not wired (wired since
  [B-58](B-58-naming-sheet-long-lines-and-fragment.md)); the banner's «Дать имена» entry is B-51's.

**Parity**, `Speakers_Naming` at 1280 × 800: 7.39 / 7.13 / 8.24 (light / night / Bright Cel). What is left:
the banner under the scrim (B-51), the chosen candidate's plate is a rounded fill rather than the design's
drawn plate (the kit has none to lend), and the kit's text metrics.
