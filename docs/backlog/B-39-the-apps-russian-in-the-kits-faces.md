---
id: B-39
title: "The app's own Russian is set in the kit's faces, not the platform's fallback"
status: open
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
