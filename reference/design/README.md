# The design, frozen

The app's design is Claude Design project `fc2c88bc-3b5a-4dc2-a976-c589ef695d0b`, drawn on toon-ui. This
directory is its copy at one moment and the reference PNGs rendered from it
([B-28](../../docs/backlog/B-28-freeze-design-and-references.md)). The project can change, and standalone
claude.ai/design closes by 2026-12-14; the copy cannot, and the references are re-rendered from it, not
from the live project.

| Path | What | Where it came from |
|---|---|---|
| `project/` | the project, unchanged: 7 screen pages, 9 + 27 component files, 14 screen assemblies, the engines, the sample data, the textures, the brief in `uploads/` and the designer's README with the coverage table | the owner's download of 2026-11-13, *Meeting Content Stage 1 Review.zip*, 74 files, sha256 `edd2bc6824e77e6df4a2e382e3a49287b2c1128f486b028a6d6ea398c52a96b0` |
| `vendor/unpkg.com/` | the three scripts `project/support.js` loads: React and ReactDOM 18.3.1 (UMD), Babel standalone 7.29.0 | unpkg, 2026-11-13, with the owner's permission; each matches the SRI hash `support.js` gives for it |
| `fonts/` | the seven faces toon-core draws with, and their OFL licences | `toon-core-desktop-0.1.0.13.jar!/composeResources/io.github.youndie.toon.resources/`, the build the app pins |
| `LICENSE-toon-ui` | the licence of the toon-ui files in `project/`: the `Toon*.dc.html` components, `toon-engine.js`, `toon-kit.js` and `assets/textures/`. They are the kit's, MIT, from [youndie/toon-ui](https://github.com/youndie/toon-ui) | toon-ui's `LICENSE` |
| `vendor/unpkg.com/@babel/standalone@7.29.0/LICENSE` | Babel's MIT licence, which the minified `babel.min.js` does not carry | `https://unpkg.com/@babel/standalone@7.29.0/LICENSE`, 2026-12-01 |
| `departures/pisar-base.css` | the project's `pisar-base.css` without its Cyrillic faces — research D16 | written here |
| `references/` | one PNG per artboard, 189, named as the coverage table names them | `scripts/design-references.mjs` |
| `references.json` | each reference's size and sha256, the Chrome that drew them and the clock | the same |

## Rendering

```bash
make references          # draw all 189 into references/, about a minute
make references-check    # draw them again into a temporary directory; fails on any byte that differs
```

Both need Node 24 and a Chrome (`--chrome <binary>` or `CHROME_BIN` when it is not in the usual place).
`node scripts/design-references.mjs --screen Recording` draws one screen page,
`--only 'Meeting_Find_*'` one set of artboards.

The pages draw their artboards live, as the designer's README says: a screen page lists its states, and
each artboard mounts a window with React when it nears the viewport. The script opens each of the seven
screen pages in headless Chrome at device scale 1 — a CSS pixel is a dp, as viddik captures — and
captures each artboard's box at the size `project/pisar-pages.js` gives it. A run is the same every time
because of three things it does:

- **Nothing comes from the network.** The project is served from a loopback server; the scripts from
  unpkg are answered from `vendor/`, the Google Fonts stylesheet with the faces below, and any other
  request is refused and fails the run.
- **Every face is toon-core's file.** Latin faces under their families; behind each, its Cyrillic face
  at the kit's x-height scale (`size-adjust`) and weight (`font-variation-settings`), as
  `ToonFontFamilies.kt` sets them in toon-ui — Rubik Italic 900 behind Shrikhand, Onest behind Figtree,
  Nunito 1000 behind Titan One, Nunito 200 heavier behind Fredoka.
- **Nothing moves.** Motion is reduced, which the kit answers with its resting poses (a level meter
  stands at its level, a pulse at full). The kit's clock is stopped while the windows load, then set
  to 1 320 000 000 ms and every component redrawn: past every cross-fade the reduced motion starts,
  and a multiple of every period the scripts divide the clock by, so a spinner is drawn at its phase 0.

A reference is a rendering by one Chrome (`references.json` names it): text rasterises a little
differently in another version, and `references-check` then reports the files that moved.

## Quirks

- **A capture's pixels depended on the way the page had scrolled to it.** Drawn after a different
  sequence of captures, `Library_Content_InkGouacheNight` came out with 9 pixels changed (24 at
  960 × 600), all on the speaker stickers' outlines, by at most 20 levels — the same on every run of
  that sequence. Every capture now scrolls from the top of the page to its artboard, and a partial run
  (`--only`, `--screen`) draws the same bytes as the full one; checked on four screens.
- **The artboards are live, so a page left alone keeps changing.** The kit's clock drives the pulses,
  spinners and idle breathing at every frame, reduced motion or not; the script stops it before it
  waits for a quiet page, or the wait never ends.

## What the references are not

- **Not the designer's own pictures.** Rejected in B-28: screenshots taken by hand cannot be redrawn when
  the design moves.
- **Not hover, focus or motion.** The artboards are resting states; the pointer rule is a page of its own,
  `project/pisar Pointer & Keyboard.dc.html`, and the nine components' motion is toon-ui's (B-33).
- **Not finished**, by the designer's own list: the state sheets of the nine components, the frames of the
  eight app events and the icon page are not drawn.

## Departures from the project

| What | Why | Where |
|---|---|---|
| The Cyrillic faces are the kit's, not Golos Text, Lobster, Nunito and Rubik 800 | research D16: the app draws Cyrillic in the kit's faces, and a reference in other faces would differ on every Russian word | `departures/pisar-base.css`, `ROLES` in `scripts/design-references.mjs` |
| The Latin faces are toon-core's files, not Google's | the same families, from the bytes the app ships | `fonts/` |
