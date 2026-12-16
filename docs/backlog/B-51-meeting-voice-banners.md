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
