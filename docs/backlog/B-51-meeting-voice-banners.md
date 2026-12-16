---
id: B-51
title: "Meeting: AutoNamed and UnnamedSpeakers — the banners over the transcript"
status: done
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

## The question, 2026-11-14

The banner is a `sheet` filled with `chipSelected` with a 3 dp shadow; toon-core's `ToonPanel` is paper
with its own shadow, and nothing in the kit fills it otherwise. The same gap holds `Recording_Silent`'s
banner (B-47, filled with `warn`) and the snippet card in `Settings_McpOn` (B-48, `surface2`). The fix is
the kit's — a fill and a shadow on `ToonPanel` — and a toon-ui session for it has been proposed to the
owner, not started. The item waits on that build; the owner decides whether to start it.

## Answer, 2026-12-16

**Fix it in the kit.** toon-ui's `ToonPanel` gets public parameters for fill and shadow, with defaults
that draw as today; the internal `toonPanelScene` already takes `fill`, `shadow` and `radii`. Checked
on toon-ui main at `0e39ba5`: the composable takes only `modifier`, `seed` and `content`. The toon-ui
session could not be started from this session over Remote Control; the owner starts it from the desktop
app in `~/Documents/GitHub/toon-ui`. This item stays `question` until that change is published, then
takes the snapshot and draws the three panels: the banners, `Recording_Silent`'s banner (B-47) and the
Settings snippet card (B-48).

## Answer, 2026-12-16

The kit's gap is closed. `ToonPanel` takes a fill, a shadow, radii and a rim since toon-ui B-102
(youndie/toon-ui#92), published as toon-core 0.1.1.65. pisar takes it since B-49, and its onboarding and
B-84's Settings banner draw with it. The owner: build it now.

## Done, 2026-12-16

- **The banner** is `VoiceBanner` in `MeetingView.kt`. It is the kit's `ToonPanel` filled with
  `chipSelected`, with a 3 dp shadow and the `banner` radii (10, 14, 9, 13), 52 dp tall, 6 dp under the
  people. The transcript and its scrollbar start 64 dp lower under it, as the design's `listTop`.
  - `Meeting_AutoNamed`: a check, «Узнаны по голосу:», then each voice a profile named, with its 24 dp
    sticker, its name and «Отменить». That calls `MeetingStore.undoAutoName`.
  - `Meeting_UnnamedSpeakers`: a warning, «N голосов без имени.», and «Дать имена». That opens the naming
    sheet (B-52) on the first unnamed voice.
- **The words that act are the kit's.** The kit had the design's wavy underline only inside
  `ToonTranscriptTurn`, privately, so it got a public `ToonLink` (toon-ui B-103, youndie/toon-ui#93)
  under research D14, published as toon-core 0.1.1.67.
- **The page carries the voices.** `MeetingPage.autoNamed` holds the voices a profile named that spoke;
  `MeetingPage.unnamed` holds the unnamed voices that spoke. An expected participant who never spoke is in
  neither.
- **Parity, % (Content's own baseline is 4.4–6.1):**

  | State | Light | Night | Bright Cel | Light 960 | Night 960 | Bright Cel 960 |
  |---|---|---|---|---|---|---|
  | AutoNamed | 5.88 | 5.62 | 6.87 | 6.51 | 6.13 | 7.30 |
  | UnnamedSpeakers | 4.76 | 4.47 | 6.15 | 5.10 | 4.70 | 6.19 |

  The banner itself hardly shows in the diffs. The residual is Content's: the text, and the title's pencil
  (B-59, not in the design). AutoNamed is about 1 point over Content, from the wave's phase under
  «Отменить» and the two stickers' wobble.
- **Tests:** `MeetingViewTest`, 2 new tests.
  - Which voices each banner lists or counts (who never spoke is in neither).
  - «Отменить» undoes that voice, «Дать имена» names the first unnamed one, and no banner shows without
    either.
- **Mutants:** five were killed. They were: the auto-named listed though silent, every voice counted as
  unnamed, undo by name instead of id, no banner, and the auto-named banner never chosen.
- **Goldens:** the twelve new ones (2 states × 3 themes × 2 sizes) recorded on macOS and on Windows. No
  other Meeting golden changed.

## Finding: the AutoNamed banner never leaves on its own

A voice stays auto-named until it is undone or named in the sheet. The design has no «keep», so a meeting
whose profile names were all right shows the banner for good, and it hides the unnamed count. This is
written in the screen's quirks. A way to keep the names (a «Верно» beside «Отменить», or dropping the
banner once the meeting has been opened) is the owner's to decide. It is not built here.

