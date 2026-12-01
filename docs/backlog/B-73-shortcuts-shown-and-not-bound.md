---
id: B-73
title: "Two shortcuts the screens show do nothing: ⌘K for the search and ⌘⇧R for stop"
status: open
priority: P3
size: S
stage: stage-5-ui
---

# B-73 — Two shortcuts the screens show do nothing: ⌘K for the search and ⌘⇧R for stop

Found by [B-69](B-69-words-and-shortcuts-on-windows.md) on 2026-12-01, on every system. The window
handles one shortcut: ⌘F or Ctrl+F opens the find in a meeting (`Main.kt`, the `onKeyEvent` for
`Key.F`). The sidebar's search field shows «⌘K», and the recording panel's stop button «⌘⇧R»
(«Ctrl+Shift+R» on Windows). No key event in the app handles K or R, so both hints promise something
nothing does.

- **The decision and its reason.** Either the two are bound, ⌘K/Ctrl+K focusing the search and
  ⌘⇧R/Ctrl+Shift+R stopping a recording, the way ⌘F is, or the hints are taken away. A hint that does
  nothing is worse than none. Which one is the owner's call, since the design draws them.
- AC: pressing what each hint says does what it says, on macOS and on Windows; or the hint is gone,
  and the goldens it moves are re-recorded on both systems.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt`.
