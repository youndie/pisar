---
id: screen-menubar
title: Menu bar item
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "the item in the menu bar (the tray on Windows), always there while pisar runs"
parent_feature: feature-capture-call
calls_api:
  - endpoint-companion-protocol
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/MenuBarPopover.kt
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Idle: MenuBarPopover_Idle_InkGouacheLight
    Recording: MenuBarPopover_Recording_InkGouacheLight
    Processing: MenuBarPopover_Processing_InkGouacheLight
---

# Screen: Menu bar item

The design's `PisarMenuBarView` ([B-50](../backlog/B-50-menu-bar.md)) has two parts:

- **The icon:** the item's 18 pt template glyph in the menu bar. There are three glyphs: a wave when idle,
  a filled ring while recording, and the wave inside a dashed ring while processing.
- **The popover:** what a click on the icon shows.

The owner chose AWT's tray icon over an `NSStatusItem` in the companion (B-50, answer of 2026-12-16).
With it, no running time sits beside the icon. The popover is a Compose window that opens at the click,
not a native menu.

The design draws the popover on a board, a drawn macOS menu bar with specimens. The popover's
references are cut from that board (`reference/design/CropPopover.java`): a 350 × 290 rectangle around
the popover. The app's popover is held against them, not against the board.

## 0a. Code anchors

| What | File |
|---|---|
| The popover: its three states, the words, which state the app is in | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MenuBarPopover.kt` |
| The icon, its glyphs as template images, the popover's window and where it opens | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MenuBarItem.kt` |
| Where it is wired, and the template images switched on | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| The states, the placement, the glyphs, the buttons | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/MenuBarTest.kt` |
| The fixtures, one per state and theme | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/MenuBarFixtures.kt` |
| The references cut from the design's boards | `reference/design/CropPopover.java` |

## 0. Entry point and visibility

- **Entry point:** a click on the item. A second click, Escape or a click elsewhere closes the popover.
- **Shown when:** always, while pisar runs. The window can be closed while a recording runs, and the item
  stays.

## 1. Screen states

- [x] **Idle:** «Записи нет»; what a quick start records, or that it opens the sheet; «Записать · ⌘⇧R», disabled while a recording is being set up, started or stopped
- [x] **Recording:** «Идёт запись», the red dot, the time since it began, its source and title; «Остановить · ⌘⇧R»
- [x] **Processing:** «Обрабатываю запись», the progress, the stage and its percentage, the meeting and its length

Every state ends with «Открыть окно» and «Выйти».

## 2. API integration

| Call | Contract | Endpoint document |
| :--- | :--- | :--- |
| none of its own: it shows the recorder's and the processor's state, and its buttons call theirs | — | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |

## 3. Initialisation

**Input parameters:** none. The idle line reads the last source when the recorder's state changes.

## 5. Navigation (summary)

- «Записать» ──▶ a recording of the last source, or the setup sheet in the window
- «Остановить» ──▶ the recording ends
- «Открыть окно» ──▶ the window
- «Выйти» ──▶ a running recording is stopped and closed, then the app quits

## 6. Quirks

- **No native menu.** On macOS, AWT shows a tray icon's `PopupMenu` from native code on the click itself
  (`CTrayIcon`: "the popupmenu is shown from the native code"). With a menu attached, the menu would
  replace the popover. So «Выйти», which the menu held, is in the popover, after «Открыть окно». The
  design has no «Выйти».
- **The glyphs are template images.** `apple.awt.enableTemplateImages` is set before the first tray
  icon, since `CTrayIcon` reads it once. macOS then tints them for a light or dark menu bar. Each glyph
  is drawn at 1× and 2× in a 24 pt box, because the processing ring reaches 1.5 pt past the 18 pt grid.
- **The popover is placed by the click.** AWT says nothing of where the icon stands. The popover is
  centred on the click and kept inside the screen. It sits under the menu bar when the click is in the
  upper half of its screen, and above the taskbar otherwise (Windows).
- **The design's words, changed where they would say what is not so:**
  - The idle line says a call is going on; the app does not know that. It names what a quick start
    records instead («Zoom · как в прошлый раз»).
  - The processing line promises a notification, which the app does not send. The line stops before it.
- **Not verified here:** the popover on a real menu bar — that the click lands it under the icon, and that
  the template glyphs are tinted. Both are for the installed app.
