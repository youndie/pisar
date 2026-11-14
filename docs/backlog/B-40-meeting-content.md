---
id: B-40
title: "Meeting_Content: a meeting's transcript opens beside the sidebar"
status: done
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

## Done, 2026-11-14

- **The view** (`app/.../ui/MeetingView.kt`), from `PisarMeetingView` and `PISAR.layout`: the title,
  the facts (day, hours, length, app, «N голосов»), the people as the kit's 24 dp stickers — «Я», named
  voices, «Голос N», an expected participant who never spoke dashed — the transcript as the kit's
  `ToonTranscriptTurn`s with `ToonScrollbar`, the two ink rules, and the player (`ToonIconButton`,
  the time, `ToonSlider`). On the kit's panel with the design's wobble for a meeting (`seed 2`).
- **Opened from the sidebar**: the chosen row, the newest meeting when none is chosen, read from the store
  on the IO dispatcher. `MeetingViewTest` holds the turns, the people and the facts against a stored
  meeting.
- **toon-core 0.1.0.39** (toon-ui's B-91: a public type step): the facts at 14/600 and the names at
  14/700, as the design sets them; `Library_Empty`'s note back to 15/500 — its parity moved to 1.07 % in
  Bright Cel.
- **The fixtures draw the design's sample** (`scripts/design-sample.mjs` exports
  `pisar-sample.js` to `app/src/test/resources/design/pisar-sample.json`), timing turns by their words
  as the design does: the Russian meeting at 1280 × 800, the English one at 960 × 600.

**Parity, `Meeting_Content`**, viddik's defaults:

| | Ink & Gouache light | Ink & Gouache night | Bright Cel |
|---|---|---|---|
| 1280 × 800 | 4.71 % `MATCH` | 4.27 % `MATCH` | 7.03 % |
| 960 × 600 | 5.22 % | 4.64 % `MATCH` | 7.46 % |

The residual, named as the AC allows:

- **The «Голоса» row** is not in the sidebar (B-46 builds it), so the list there runs one group longer.
- **Bright Cel's text** sits lower and wraps elsewhere: the facts and the people stand 5 dp under the
  design's, and the turns' paragraphs break at other words — the kit's turn sets its column and the
  theme's face; the light themes do not show it.
- **«+»** is the kit's 48 dp icon button where the design draws 32 dp; the kit has no smaller one, and the
  control is inert until B-45.
- **The player** does not play (B-44), and a person in the header does not filter yet (B-45).
