---
id: B-69
title: "The app's words and shortcuts on Windows: no «этот Mac», Ctrl for ⌘, and the settings that exist"
status: open
priority: P2
size: S
stage: stage-7-windows
---

# B-69 — The app's words and shortcuts on Windows: no «этот Mac», Ctrl for ⌘, and the settings that exist

Seen on Windows on 2026-12-01: the empty library says «Всё остаётся на этом Mac», and the search field
hints «⌘K». In the code:

- «на этом Mac» in `RecordingScreen.kt` (twice) and `SettingsScreen.kt`;
- «macOS не дала разрешение на запись» in `SetupSheet.kt`, and «в Системных настройках» in
  `RecordingScreen.kt`;
- the hints «⌘F» (`MeetingView.kt`, `SpeakersView.kt`) and «⌘⇧R» (`RecordingScreen.kt`). The handlers
  already take Ctrl as well as ⌘ (`Main.kt`);
- `openPrivacy()` runs `open x-apple.systempreferences:…` (`Main.kt`), which does not exist on
  Windows.

- **The decision and its reason.** On Windows the app says «на этом компьютере», shows the
  hints with «Ctrl+» (`Ctrl+F`, `Ctrl+Shift+R`), names «Параметры Windows», and opens
  `ms-settings:privacy-microphone`. The microphone is the one permission Windows asks for: loopback
  needs none. On macOS every word and every golden stays as it is, because the design draws the
  Mac's. The choice is made once, by the OS the app runs on, in one place the screens read.
  - **Rejected:** «на этом компьютере» on both systems. It is true on the Mac too, but it moves every
    Mac golden away from the design for a gain the Mac does not need.
- Not covered: the kit's own hint in `ToonSearchField` (`⌘K`), which is toon-ui's to make
  platform-aware (research D14). This item checks whether it already is and, if not, records it as an
  item for the kit.

- AC: on Windows, the empty library, the recording panel, Settings and the setup sheet say nothing of
  a Mac or macOS, and their key hints read Ctrl.
- AC: on Windows, the refused-start action opens the microphone privacy page of Windows Settings.
- AC: the Mac's goldens are unchanged; the Windows goldens ([B-64](B-64-screenshot-goldens-per-os.md))
  are re-recorded for the changed fixtures and looked at.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SettingsScreen.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SetupSheet.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MeetingView.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SpeakersView.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`.
