---
id: B-50
title: "The menu bar item drawn to the design: Idle, Recording, Processing"
status: open
priority: P2
size: M
stage: stage-5-ui
blocked_by: []
---

# B-50 — The menu bar item drawn to the design: Idle, Recording, Processing

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The menu bar item as the design draws it (`PisarMenuBarView`): the wave outline when idle, filled with the timer beside it while recording, a dashed ring while processing, and the popover under it. Today it is AWT's `Tray` with a drawn dot and a native menu; whether Compose can show the design's popover from the menu bar is read first, and if it cannot, the item says so as a question.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `MenuBar_Idle`, `MenuBar_Recording`, `MenuBar_Processing` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `app/.../Main.kt` (the `Tray`).
- Anchors: `app/`.

## The question, 2026-11-14

Read first, as the item asked. The design's `MenuBar_*` artboards are a presentation board, not a window:
a drawn macOS menu bar with the item's icon and «12:07» beside it, the popover under it, and the three
18 pt template icons as specimens. What the app would draw is the icon, the time beside it, and the
popover — and the app's menu bar item is AWT's `TrayIcon` through Compose's `Tray`
(`app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`), which:

- shows an image and a tooltip, and no text beside the image — the running «12:07» cannot be there;
- says nothing of where the icon stands, so a popover under it can only be placed by the pointer at the
  click, which is a guess on a second display or with the keyboard;
- on macOS opens its own menu on a click when one is attached, so the popover replaces the menu, not adds
  to it.

A parity number against the board would measure a drawn menu bar, not the app. What the owner decides:

1. **Keep AWT's tray, draw what it can**: the three template icons (idle wave, filled ring, dashed ring),
   and a Compose popover window placed by the pointer instead of the native menu; no time beside the icon.
   The popover is checked as a fixture of its own size, not against the board.
2. **Move the menu bar item into the Swift companion**: an `NSStatusItem` with a title can show the time,
   and an `NSPopover` stands where the system puts it — but drawn natively, not with toon-ui, and with a
   protocol between the companion and the app for every state and action.
3. **Leave the menu bar as it is** (a dot and a native menu) until RQ2 says how the app is packaged.

Recommended: 1 — it keeps the drawing in the kit and costs no protocol; the time beside the icon is the
one thing lost.

## Answer, 2026-12-16

**Option 1: keep AWT's tray and draw what it can.** The three template icons (idle wave, filled ring,
dashed ring), and a Compose popover window placed by the pointer instead of the native menu. There is no
running time beside the icon. The popover is checked as a fixture at its own size, not against the
board.
