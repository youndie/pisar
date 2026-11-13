---
id: B-28
title: "Freeze the design in the repository and export one reference PNG per artboard"
status: done
priority: P2
size: M
stage: stage-5-ui
---

# B-28 — Freeze the design in the repository and export one reference PNG per artboard

The design lives in a Claude Design project that can change under the code. The screen documents
point at a `references` directory that does not exist yet.

- **The decision and its reason.** A snapshot of the project under `reference/design/`, and 189
  PNGs rendered from it by the repository, named by the coverage table of the design's README.
- First, compare the design's Cyrillic font pairs with the kit's (research §1.4, consequence 4). If
  they differ, the owner chooses which side moves before anything is rendered.
- Note the designer's own list of what is not done: the state sheets of the nine components, the
  frames of the eight events, the icon page.
- Rejected: screenshots taken by hand from the design tool. They cannot be re-rendered when the
  design moves.
- AC: every row of the coverage table has its PNG, and re-running the export on an unchanged
  snapshot changes no file.
- Anchors: `reference/design/`, `app/`.

- Paused by [B-32](B-32-adopt-or-build.md) on 2026-11-12 and released the same day, when the owner
  chose to build.

## Iteration 1, 2026-11-12: the fonts differ

The item's first step is the comparison, and it stops here. Read in toon-ui at
`youndie/toon-ui@e61604e!/toon-core/src/commonMain/kotlin/io/github/youndie/toon/type/ToonFontFamilies.kt`
and in the design project's *README.md*, "Отступления от брифа и допущения":

| Role | Latin face, both | Cyrillic in toon-ui | Cyrillic in the design |
|---|---|---|---|
| Ink & Gouache display | Shrikhand | Rubik Italic 900 | Lobster |
| Ink & Gouache body | Figtree | Onest 400–800 | Golos Text |
| Bright Cel display | Titan One | Nunito 1000 | Rubik 800 |
| Bright Cel body | Fredoka | Nunito 600–1000 | Nunito |

Three of four roles differ. Every artboard with Russian text — the transcript, the speaker names, the
screen titles — would differ from the app by its typeface, which parity would report as a defect of
every screen. The designer chose alone because the kit's repository was not open to them, and says
so: if the code's pairs differ, only the design's `pisar-base.css` changes.

Nothing was frozen or rendered: a snapshot taken now is taken again after the answer.

## The question

Which side moves:

1. **The design takes the kit's pairs** — recommended. toon-ui's code is primary over its design since
   2026-11-03 (its D13), the pairs are already shipping with their x-height scales, and the designer
   named `pisar-base.css` as the only file to change. Either the designer changes it in the project,
   or the frozen copy here changes it and records a departure.
2. **The kit takes the design's pairs** — a toon-ui change across all its consumers, with its own
   parity work.

## Answer, 2026-11-12

**The design takes the kit's pairs.** The frozen copy uses toon-ui's Cyrillic faces — Rubik Italic
900 and Onest for Ink & Gouache, Nunito for Bright Cel — in place of `pisar-base.css`'s, and records
the change as a departure from the design (research D16). The references are rendered after that,
so every artboard with Russian text is drawn in the faces the app ships.

## Iteration 2, 2026-11-13: the project's files are not here

The fonts are settled (D16), so the item went on to the freeze, and stopped at its first step: nothing on
this Mac holds the project's files. The design lives in claude.ai/design, whose store the renderer
(`design-to-compose`'s `canvas-references.mjs`) cannot read; the files it needs are the artboards
(`*.dc.html`), `canvas.json`, `pisar-base.css` and the images. The one tool that reads the project from
here is reserved for the owner's `/design-sync` runs, which sync a component library — not this.

Standalone claude.ai/design closes by 2026-12-14, so the freeze is wanted before then whatever the
answer.

## The question

How the project's files reach the repository:

1. **The owner downloads the project** — recommended. claude.ai/design's project download gives a zip
   of every file; put it in `~/Downloads` (any name with "pisar" in it). The next iteration unpacks it
   under `reference/design/`, swaps the faces per D16, renders the 189 references and checks that a
   second run changes nothing — the shape pyatiletka's design took on 2026-11-11.
2. **The owner moves the project into Claude** and shares it, after which it is read as an artifact.

Until then the item waits; nothing of it is on the branch but this entry.

## Answer, 2026-11-13

The owner downloaded the project (*Meeting Content Stage 1 Review.zip* in `~/Downloads`), and allowed the
three scripts its `support.js` loads from unpkg to be vendored.

## Done, 2026-11-13

[reference/design/README.md](../../reference/design/README.md) says what is where and how it is drawn.

- **The freeze.** `reference/design/project/` is the download's 74 files, unchanged, with the zip's
  sha256 recorded. The design's Cyrillic faces give way to the kit's (research D16) where the references
  are drawn, not in the copy: `reference/design/departures/pisar-base.css` and `ROLES` in
  `scripts/design-references.mjs`.
- **The references.** `make references` draws all 189 artboards in about a minute, offline, from the seven
  screen pages, each at the size `pisar-pages.js` gives it, into `reference/design/references/` (30 MB),
  with `reference/design/references.json` naming each file's hash and the Chrome that drew it.
- **AC: every row of the coverage table has its PNG** — the 189 names the design README's table lists
  and the 189 files are the same set, compared by script; the renderer also refuses a full run of any
  other count.
- **AC: re-running the export on an unchanged snapshot changes no file** — `make references-check` drew
  all 189 again into a temporary directory, byte-identical; so did partial runs on four screens.
- **Checked by mutation** (each run with `--check`): Bright Cel's Cyrillic 100 heavier instead of 200
  changes exactly the Bright Cel artboards of the screen checked; serving the project's own
  `pisar-base.css` fails the run on the three font requests it makes to Google.
- **Looked at**: `Recording_Setup`, `Recording_Recording` and `Recording_Stopping` in the three themes and
  both sizes, `Meeting_Content`, `MenuBar_Recording`, `Onboarding_Welcome` — the kit's Cyrillic faces
  everywhere, the spinner at its phase 0, the meters at their resting level.
- **Found on the way**: a capture's pixels depended on the scroll path to it (a quirk in the README,
  fixed); the pages never settle unless the kit's clock is stopped; Chrome honours
  `font-variation-settings` inside `@font-face`, which lets the kit's weights carry over exactly.
- **What the designer has not drawn** stays undrawn: the nine components' state sheets, the eight events'
  frames, the icon page.
- The `Recording` and `Settings` screen documents carry a `design:` block naming each state's Ink &
  Gouache light reference at 1280 × 800; the other screens get theirs with their documents.

