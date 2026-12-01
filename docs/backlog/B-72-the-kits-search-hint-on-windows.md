---
id: B-72
title: "The library's search hint is the kit's «⌘K», on Windows too"
status: open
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
