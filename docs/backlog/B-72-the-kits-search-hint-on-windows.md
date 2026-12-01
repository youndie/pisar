---
id: B-72
title: "The library's search hint is the kit's «⌘K», on Windows too"
status: done
priority: P3
size: S
stage: stage-7-windows
---

# B-72 — The library's search hint is the kit's «⌘K», on Windows too

Found by [B-69](B-69-words-and-shortcuts-on-windows.md) on 2026-12-01. The sidebar's search field shows
«⌘K» on Windows. The app passes no hint: the literal is inside toon-core's `ToonSidebar`
(`toon-core-desktop-0.1.0.41.jar!/io/github/youndie/toon/component/ToonSidebarKt.class`, the body of
`ToonSidebar`), and the sidebar takes no parameter for it. The app's other hints (`⌘F`, `⌘⇧R`) are
the app's own and read Ctrl on Windows since B-69.

- **The decision and its reason.** The kit owns it (research D14: the desktop components are
  toon-ui's). Either `ToonSidebar` takes the hint as a parameter, which pisar fills through its `Host`,
  or the kit writes it for the platform itself. Until then the Windows goldens record «⌘K».
- AC: on Windows the sidebar's search field reads «Ctrl+K», and on the Mac «⌘K» as the design draws it.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/LibrarySidebar.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/Host.kt`.

## Iteration 1, 2026-12-01

- **The premise was wrong in part.** `ToonSidebar` does take the hint: in toon-core 0.1.0.41 its four
  string parameters after `onNav` are `placeholder`, `keyHint`, `emptyTitle` and `emptyText`
  (`javap` on `ToonSidebarKt`). It has had the parameter since the sidebar was added (toon-ui
  `816fde5`). So the app now passes `LocalHost.current.keys("⌘K")` (commit on this branch). The Mac's
  goldens do not move: 152 of 152 green.
- **What stopped it: the kit's chip does not fit «Ctrl+K».** The hint is drawn in a chip of a fixed
  `KBD_W = 34f` (`ToonSearchField.kt`, toon-ui `26729f0`, the kit's head). «Ctrl+K» at 12 px bold is
  wider, and its letters sit on the chip's border. `viddikRecord` on Windows 11 re-recorded 104 goldens,
  and every change is inside the chip (258–293 × 79–89 at 1280, 206–241 at 960). They were looked at
  and **not committed**, because they would record the defect.
- **The fix is the kit's** (research D14): the chip grows to its text, with 34 dp as its least width, so
  «⌘K» stays as drawn. The same chip carries the find field's hint, «Ctrl+F» on Windows since B-69. The
  goldens cannot show whether that one overflows too: the find fixtures have a query typed, which hides
  the hint.
- **Next:** with the kit's chip fixed and its build taken, re-record the Windows set and open the pull
  request. Changing toon-ui needs the owner's word.

## Done, 2026-12-01

- **The kit**, as the owner chose, in toon-ui:
  - [toon-ui#79](https://github.com/youndie/toon-ui/pull/79) (B-100): the key-hint plate grows to its
    text, with 34 dp as its least width. `ToonSidebar` also takes `searchFocus`, which B-73 needs.
  - [toon-ui#80](https://github.com/youndie/toon-ui/pull/80) (B-101): a placeholder the plate leaves too
    little room ends in an ellipsis.
- **pisar** takes toon-core 0.1.0.52 and passes `LocalHost.current.keys("⌘K")` as the sidebar's
  `keyHint`. The Mac reads «⌘K» as the design draws it, and Windows reads «Ctrl+K» inside its plate.
- **Goldens, looked at:**
  - **Mac:** 97 move by the kit's texture fix in the Ink Gouache themes, at most a channel delta of 8.
    14 Bright Cel goldens at 960 × 600 move because their placeholder now ends in «…». It was already
    clipped mid-letter beside «⌘K».
  - **Windows 11:** 125 are re-recorded. Each differs only in the search fields' strip: «Ctrl+K», the
    placeholder «Поиск по созво…» at 960, and «Ctrl+F» in the speakers' search. Elsewhere the change is
    the texture, at most a delta of 8.
- **Held by** the goldens of both systems, which `viddikVerify` checks: the macOS build in CI on the
  Mac set, and the `windows` job on the Windows set. The hint is drawn, not text in the semantics tree,
  so no UI test can read it.

