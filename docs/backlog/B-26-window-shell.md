---
id: B-26
title: "The window: title bar, sidebar, split handle, two sizes"
status: done
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-10, B-33]
---

# B-26 — The window: title bar, sidebar, split handle, two sizes

Seed. The layout of the design's *pisar Window Layout* page at 1280 × 800 and 960 × 600, in the
shell RQ8 settled on.

- **The decision and its reason.** Content stays 8 dp in from the window's edges: the resize strip
  lies there (research §1.4, consequence 5).
- AC: both sizes match their references in the three themes.
- Anchors: `app/`.

## Iteration 1, 2026-11-13

**Built**, on the branch `feat/b-26-window-shell`, from toon-core 0.1.0.37 and the design's
`PISAR.layout` (`reference/design/project/pisar-engine.js`, drawn on its *Window Layout* page):

- `WindowLayout` and `WindowBody` (`app/.../ui/Window.kt`): the sidebar 14 dp from the left, 300 dp, 248
  below a 1200 dp window; the kit's `ToonSplitHandle` after it, a drag held to 240–360 dp; the content to
  20 dp from the right and the bottom. The window opens at 1280 × 800 and cannot be made smaller than
  960 × 600. `WindowTest` holds the panels' edges at both sizes, the drag and its clamp, against the
  design's numbers.
- `LibrarySidebar` (`app/.../ui/LibrarySidebar.kt`): the kit's `ToonSidebar` listing the store's meetings
  by day («Сегодня», «Вчера», «Пн, 9 ноября»; «10:30 · 22 мин · Zoom» under each title), re-read as
  processing moves, and «Настройки» at its foot, which replaces the title bar's settings button.
- The title bar's record button is the kit's `ToonRecordButton`: «Записать», «Стоп» with the time, a
  spinner while the companion starts or stops.
- `Library_Empty`'s content as the design's placeholder draws it: the empty title card, the note,
  «Записать созвон».
- `docs/screens/screen-library.md`, with `Empty` ticked; six fixtures, `Library_Empty` at both sizes in
  the three themes, goldens recorded on this Mac and looked at.

**Parity, against `Library_Empty`**: 57.1 % (light), 57.1 % (night), 56.8 % (Bright Cel) at 1280 × 800,
47.0–47.7 % at 960 × 600. The `_DIFF` reads as one region and four small ones. The title bar, the stage,
the sidebar's panel, field and empty text and the split handle are drawn as the design draws them.

- **The content's paper panel** — nearly all of the number. The design lays every content pane on its
  engine's `sheet`; toon-core draws that panel only inside `ToonSidebar` (`toonSidebarPanelScene`,
  internal), and has no public one. It is the kit's to add (research D14).
- **The title bar in the app** is appframe's: a Material `Surface` that the window's content cannot be
  drawn under, painted here in the stage's flat colour, with the window's title in it. The design lays
  the bar on the textured stage with no title. The fixtures draw the kit's `ToonTitleBar` with the
  controls' dashed places instead, so the number does not see this; the app does. It is appframe's to
  change (research §1.4, consequence 6 already names a colour parameter).
- **«Голоса»** is not in the sidebar: the speakers screen is not built, and a row that leads nowhere is
  worse than none. Its row and the line above it are red.
- **The sidebar's empty text** wraps one word later than the design's — the kit's `ToonSidebar`.
- **The note under the title card** is the kit's `Body`, 400; the design's is 500, and a consumer cannot
  make a step of the scale (`ToonTypeSpec`'s constructor is internal).

**What stops it.** The acceptance criterion — both sizes match their references in the three themes —
cannot be met while the content has no panel and the app's title bar cannot lie on the stage. Both are
the owner's libraries: a public panel in toon-ui, and a frame background under a transparent title bar
in appframe. The item resumes when builds with both are published: the panel goes under the content,
the bar onto the stage, the parity is measured again and the goldens re-recorded.

## Done, 2026-11-14

Both blockers were taken up by the owner's libraries and published:

- **toon-core 0.1.0.38** (`youndie/toon-ui#63`, toon-ui's B-89): `ToonPanel`, the design's paper panel.
  `WindowBody` lays the content on it, with the placeholder's wobble (`seed = 4`).
- **appframe 0.3.1.47** (`youndie/appframe#74`, appframe's B-08, in reposilite `/releases` — the app's
  settings add that repository, filtered to the owner's group): `AppFrame(background, showTitle)`. The
  window passes the kit's stage as the background and no title in the bar; the bridge keeps only the
  controls' glyph colour. Research §1.4, consequence 6 is amended.

**The acceptance criterion holds.** `viddikDesignParity` against `Library_Empty`, viddik's defaults (5 % of
pixels, ±16 per channel), every one `MATCH`:

| | Ink & Gouache light | Ink & Gouache night | Bright Cel |
|---|---|---|---|
| 1280 × 800 | 2.00 % | 1.95 % | 1.36 % |
| 960 × 600 | 3.42 % | 3.27 % | 2.28 % |

What is left in the `_DIFF`: glyph edges (the text residual), the «Голоса» row and the line above it (no
speakers screen yet), the sidebar's empty text wrapping a word later (toon-ui's B-90, filed there), the
note at weight 400 for the design's 500 (toon-ui's B-91, a public type-step constructor, in
`youndie/toon-ui#65`), and the title card standing a pixel or two lower.

**The app.** `make build` green; the built app launched on an empty data directory stayed up for 20 s
with no exception in its output and was stopped. Its window was not looked at: the fixtures draw the
kit's title bar where the app has appframe's, and appframe's own check of the background in a real
macOS window is still by hand.
