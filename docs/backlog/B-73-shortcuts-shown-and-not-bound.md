---
id: B-73
title: "Two shortcuts the screens show do nothing: ⌘K for the search and ⌘⇧R for stop"
status: done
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

## Iteration 1, 2026-12-01

- **The owner chose to bind them** (2026-12-01). The design draws both hints, so binding departs from
  nothing.
- **⌘⇧R / Ctrl+Shift+R stops a recording.** The window's keys go through `windowShortcut`
  (`WindowShortcut.kt`): ⌘F finds as before, and ⌘⇧R stops a recording or a silent one, nothing
  otherwise. `WindowShortcutTest` holds the mapping. Mutation: with the shift check inverted, both tests
  fail.
- **⌘K waits for the kit.** It should focus the sidebar's search field, but `ToonSidebar` (toon-core
  0.1.0.41) gives the app no way to focus it. The owner agreed to fix it in toon-ui: an optional focus
  requester for the field. The same change makes the hint chip fit «Ctrl+K», for B-72. Next: take that
  toon-core, add `WindowShortcut.Search` and bind it, then open the pull request.

## Done, 2026-12-01

- **⌘K / Ctrl+K** focuses the library's search field. toon-core 0.1.0.52 (toon-ui#79, B-100) lets the
  app hand `ToonSidebar` a `searchFocus`. `LibrarySidebar` passes it through, and the window requests it
  on `WindowShortcut.Search`.
- **⌘⇧R / Ctrl+Shift+R** stops a recording, as in iteration 1.
- **Held by:**
  - `WindowShortcutTest`: the three shortcuts, and what is none of them.
  - `LibrarySidebarTest.the search field takes the focus the window asks for on command K`.
- **Mutation:**
  - with the shift check inverted, `WindowShortcutTest` fails;
  - without the pass-through of `searchFocus`, `LibrarySidebarTest` fails.
- **Not exercised end to end:** a real key press in the running window. The window's `onPreviewKeyEvent`
  routes through `windowShortcut` like ⌘F, which this item did not change. No golden moves.

