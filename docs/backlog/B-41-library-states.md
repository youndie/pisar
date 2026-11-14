---
id: B-41
title: "Library: Content, Recording, SearchResults and NoResults"
status: done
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

## Done, 2026-11-14

- **Content**: the meeting chosen in the list opens beside it (B-40), the row on its plate.
- **Recording**: while something records, the sidebar pins it above the list — title, the running time,
  the app — and the content shows the recording panel; choosing a meeting reads it with the recording
  still pinned, and the pinned row brings the panel back.
- **SearchResults**: the field searches the store (`MeetingStore.search`) as it is typed; one group,
  «Найдено в N созвонах», a row per meeting with «Сегодня · 14 совпадений» and the first match's snippet,
  the count beside the field. The open meeting shows the query in its own field, «1 из 25», every
  occurrence marked and the first in `primary` (`MeetingFind` — the drawing `Meeting_Find` needs; ⌘F and
  stepping are B-43's).
- **NoResults**: «Ничего не нашлось» and where the search looked; the open meeting stays.
- `LibrarySearchTest` holds the rows, days, counts and snippets; the fixtures draw the design's sample.
- The meeting's title row is now held to the design's 36 dp (40 with the find field) instead of a 3 dp
  lift, which the find field's row did not survive.

**Parity**, viddik's defaults, light / night / Bright Cel:

| | 1280 × 800 | 960 × 600 |
|---|---|---|
| Content | 6.13 / 5.71 / 7.02 | 6.69 / 6.13 / 7.32 |
| Recording | 6.00 / 5.61 / 6.63 | 7.58 / 7.07 / 8.05 |
| SearchResults | 6.50 / 5.85 / 7.60 | 7.80 / 7.36 / 8.70 |
| NoResults | 4.78 `MATCH` / 4.47 `MATCH` / 5.16 | 5.42 / 4.94 `MATCH` / 5.42 |

`Meeting_Content` reads 5.05 / 4.61 / 6.41 at 1280 and 5.59 / 5.00 / 6.64 at 960 after the title-row
change. Stopped after three rounds; what is left, named as the AC allows:

- **The «Голоса» row** (B-46): the list runs one group longer and the foot's rows sit one row lower.
- **The header's people** drift right by a few dp per name — the kit's text measures a little wider than
  the browser's — so at 960 the last name is clipped where the design fits it; and **«+»** is the kit's
  48 dp button where the design draws 32 dp.
- **The find field's focus ring** is not in the fixtures: the field is focused through its outer box,
  which the kit's `ToonSearchField` does not pass to its text field.
- **Bright Cel's text** sits lower and wraps elsewhere, as in B-40.
- **`Library_Content` reads a point worse than `Meeting_Content`** for the same window; the two
  references were not compared, so the cause is not read.
