---
id: B-28
title: "Freeze the design in the repository and export one reference PNG per artboard"
status: open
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
