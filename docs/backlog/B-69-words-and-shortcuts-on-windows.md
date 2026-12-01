---
id: B-69
title: "The app's words and shortcuts on Windows: no «этот Mac», Ctrl for ⌘, and the settings that exist"
status: done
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

## Done, 2026-12-01

- **`Host`** (`app/ui/Host.kt`), read once from `os.name` and provided as `LocalHost`, holds what
  depends on the system:
  - «на этом Mac» or «на этом компьютере» (the empty library, the recording panel, Settings' MCP line);
  - the hints in that system's keys (`⌘F` → `Ctrl+F`, `⌘⇧R` → `Ctrl+Shift+R`);
  - the refusal's words («Нет доступа к микрофону: Windows не дала разрешение на запись.»);
  - what to check when a call never had a level («Проверьте, что звонок звучит на этом компьютере.»,
    since loopback asks for no permission).

  On the Mac every word is the design's as before.
- **The refused start.** `isPermissionRefusal` also counts companion-windows' "access denied". It
  looked only for "permission", so on Windows a refused microphone would have shown the raw message.
- **The privacy action** opens `ms-settings:privacy-microphone` on Windows.
- **Tests.** `HostTest` covers the keys, the refusal check, and the screens under a Windows host (no
  "Mac", no "macOS") and under a Mac host (the design's words). Mutation: with the Windows words put
  back to «на этом Mac», `HostTest` fails.
- **Goldens.** On Windows 33 fixtures moved: Library_Empty, Recording_Recording/Silent/Stopping/
  StartFailed, Settings_McpOn and Speakers_Content, every theme and size that draws them. They were
  re-recorded into `snapshots-windows` and looked at. One defect showed: «Остановить ·
  Ctrl+Shift+R» did not fit the design's 210 dp stop button and was cut. On Windows the button is
  270 dp (9 goldens re-recorded again). No Mac golden changed; CI's macOS `build` verifies them.
- **Found, recorded:**
  - The sidebar's «⌘K» is toon-core's, with no parameter, so it reads ⌘K on Windows too
    ([B-72](B-72-the-kits-search-hint-on-windows.md)).
  - Neither ⌘K nor ⌘⇧R is bound to anything on any system; only ⌘F/Ctrl+F is
    ([B-73](B-73-shortcuts-shown-and-not-bound.md)).
- **Not checked by hand:** the privacy action opening Windows Settings in the running app.
