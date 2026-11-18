---
id: B-58
title: "«Кто это?» holds a long line on screen and plays the voice's fragment"
status: done
priority: P1
size: S
stage: stage-5-ui
blocked_by: [B-52]
---

# B-58 — «Кто это?» holds a long line on screen and plays the voice's fragment

The owner's live test, 2026-11-18, naming a voice from a processed meeting:

1. **A long line pushes the sheet off the window.** `NamingSheet` drew each of the voice's three lines in
   full and had neither a height limit nor a scroll, so one long turn grew the sheet past the window's
   foot. «Пропустить» and «Это …» went with it, and nothing else closes the sheet: no Escape, no scrim
   click. The window could not be left.
2. **«Послушать» does nothing.** B-52 left it unwired ("the fragment's play is not wired"). The slider
   was a fixed 0.3, and the clock read «0:00 / 0:00».

- **The decision and its reason.** A line in the sheet is a sample to recognise a voice by, not the
  transcript. Each one is held to three lines with an ellipsis. The sheet is held to the window, and its
  body scrolls between the fixed head and the buttons, because a long list of known people overflows the
  same way. Escape skips, as on the setup sheet (B-53), so a sheet that misbehaves can always be left.
- **The fragment** is the voice's longest turn, its first 15 s, played by the meeting's own player through
  a new end second (`MeetingPlayer.play(…, until)`). The longest turn is used because a short turn rarely
  carries a voice. The player bar's position moves with it, the same audio from the same player. The
  slider moves within the fragment, and dragging it seeks there, as the player bar does. Closing the sheet
  stops the fragment.
- Not covered: «Тот же голос, что и…» stays inert (B-52).

- AC: a voice whose line runs to a page shows three lines of it, and «Пропустить» and «Это …» stay in the
  window at 1280 × 800 and at the smallest window. A fixture holds it.
- AC: Escape closes the sheet.
- AC: «Послушать» plays the fragment and stops at its end. The button turns to pause while it plays, and
  the clock and slider follow it. `MeetingPlayerTest` holds the end second.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/NamingSheet.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/playback/MeetingPlayer.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/ui/NamingTest.kt`.

## Done, 2026-11-18

- **The window.** `NamingOver` leaves 24 dp under a sheet. The sheet's body (the voice, its lines, the
  candidates) takes what is left between the head and the buttons, and scrolls. Each line is cut at three
  with an ellipsis. Escape skips, from anywhere in the sheet.
- **The fragment.** `namingPage` picks the voice's longest turn, its first 15 s (`NAMING_CLIP_SECONDS`).
  The sheet plays it on the meeting's player with `MeetingPlayer.play(…, until)`, which stops at that
  second. The button turns to pause, and the clock («0:04 / 0:12») and the slider follow the player
  while it is inside the fragment. A paused fragment goes on where it stopped, and a finished one starts
  again. Closing the sheet, by a name, «Пропустить» or Escape, stops it.
- **Held by:**
  - `NamingTest`:
    - the fragment's choice;
    - the buttons' foot and height at 960 × 600 with a page-long line and twelve people;
    - Escape;
    - play and pause.
  - `MeetingPlayerTest.a fragment plays from its second to its end and stops there`.
  - The fixture `Speakers_Naming_LongLine_InkGouacheLight` at 960 × 600.

  The goldens of `Speakers_Naming` were recorded again, because the slider now reads 4 of 12 seconds
  where it was a fixed 0.3.
- **Mutation.**
  - Without the end second, the player writes past it: `[22, 33, 44, 55]` for `[22, 33]`.
  - Without the body's weight, the scroll takes the whole sheet and squeezes the buttons to height 0.
  - Without weight or scroll, the same.

  The first check, the buttons' foot alone, missed this. The height assertion was added for it.
- **Not checked live:** the fragment through the speakers on a real meeting, which needs the owner.
