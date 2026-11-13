---
id: B-39
title: "The app's own Russian is set in the kit's faces, not the platform's fallback"
status: done
priority: P2
size: S
stage: stage-5-ui
blocked_by: []
---

# B-39 — The app's own Russian is set in the kit's faces, not the platform's fallback

Found by [B-26](B-26-window-shell.md) on 2026-11-13: the empty library's note, set with `BasicText` and
the kit's `ToonTypeScale.Body.textStyle`, drew its Cyrillic heavier than its Latin — "записывает" bold,
"Zoom" regular. toon-core's own documentation says why: a type step's `textStyle` names only the design
face, which holds no Cyrillic, so Russian falls to the platform's font; `ToonText(text, spec)` and
`spec.backed(text)` put it in the face that backs it, as the kit's components do
(`youndie/toon-ui@dc18955!/docs/services/toon-core.md`, B-82 there; toon-core 0.1.0.37 has both).

Every screen of the app sets its own lines that way — `Line` in `RecordingScreen.kt`, and `BasicText`
with a `textStyle` in `RecordingScreen.kt`, `SettingsScreen.kt` and `ProcessingPanel.kt` — so their
Russian is in neither the design's faces nor the kit's (research D16).

- **The decision and its reason.** The app's own text goes through `ToonText` or `backed`, so a Russian
  line reads in the face the references are drawn with.
- AC: no `BasicText` of the app's own text in `app/src/main` takes a toon-core `textStyle` without
  `backed`; the goldens it moves are re-recorded and looked at; the parity of the screens it touches is
  reported before and after.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/`.

## Done, 2026-11-14

- **The text.** The three helpers that set the app's own lines — `Line` in `RecordingScreen.kt`,
  `SettingsScreen.kt` and `ProcessingPanel.kt`, the only `BasicText` in `app/src/main` — set them with
  toon-core's `ToonText`, so each run of Cyrillic is in the kit's backing face. `git grep` finds no
  `BasicText` and no `textStyle` in `app/src/main` but the title bar's typography for appframe, whose
  one line is the Latin «pisar».
- **The goldens.** All nine designed states moved: `viddikVerify` refused each against its old golden.
  Re-recorded and looked at — Russian and Latin now stand in one weight, as the components' do.
- **A flake found on the way, and fixed because the item could not be verified without it.** The
  `Recording` and `Silent` fixtures started their capture 727.5 s before `System.nanoTime()` and the
  timer read the machine's clock, so a fixture that took over half a second to render turned 12:07
  into 12:08 and failed the golden. The timer now reads `LocalNanoClock`, which a fixture stops; two
  `viddikVerify --rerun` in a row pass.
- **Parity, before → after**, against the references at viddik's defaults: Setup 99.64 → 99.64,
  SetupNoSource 99.22 → 99.27, Starting 99.97 → 99.97, StartFailed 99.998 → 99.999, Recording 97.18 →
  97.19, Silent 97.67 → 97.60, Stopping 99.98 → 99.97, McpOff 99.84 → 99.84, McpOn 99.19 → 99.21. The
  face is a small part of screens that are still plain controls on white beside a designed window; the
  number moves when stage 5 draws them.
