---
id: B-76
title: "When the call ends, pisar asks whether to stop the recording"
status: done
priority: P2
size: M
stage: stage-1-capture
---

# B-76 — When the call ends, pisar asks whether to stop the recording

A recording runs until the owner stops it. The window is hidden while a call runs, so a recording
forgotten after the call goes on through whatever comes next, and the meeting's end is wherever the owner
remembered it. The owner asked on 2026-12-15 for a question at the call's end: «Созвон закончен?», with
«Остановить» and «Отмена».

- **The decision and its reason.** The call's end is read from the microphone, not from the sound. A
  call application holds the microphone for the whole call, muted or not, and lets go of it when the call
  ends. Zoom does, and so does a browser's Meet tab. A pause in a conversation is often longer than the 10 s
  after which `silent` is sent, so silence would ask in the middle of a call. Both systems say which
  process is capturing without any permission: Core Audio's `kAudioProcessPropertyIsRunningInput` on
  each process object (the same list `Sources.swift` reads for the sources), and on Windows the state of
  each audio session on the capture endpoints (the same enumeration `Wasapi.cpp` does on the render ones).
- **What counts.** Every other process that holds a microphone for at least 10 s during the recording is
  watched; pisar's own processes are not. Once none of them has held it for 5 s, the companion sends
  `micReleased` (protocol 0.3); when one takes it again, `micTaken`. Recording first and joining the call
  after is covered, since a process counts from whenever it starts holding.
- **What the app does.** On `micReleased` it brings its window forward and asks «Созвон закончен?»:
  «Остановить» stops the recording, «Отмена» closes the question. `micTaken` closes it too.
  Without an answer the recording goes on.
- **Rejected:** asking on `silent`; stopping on its own after a timeout; a system notification
  instead of the window, which the JVM cannot post with actions.
- Not covered: a recording during which no other process held a microphone (a webinar listened to). Nothing
  is asked then.

- AC: with a fake process list, the companions send `micReleased` once every process that held the
  microphone for 10 s has let go for 5 s, and `micTaken` when one takes it again; pisar's processes never
  count; both companions, with tests.
- AC: the app shows the question on `micReleased` while recording, closes it on `micTaken`, and stops or
  keeps recording by the answer.
- Not observed: leaving a real Zoom or Meet call. As with capture itself (B-03, research D17), it is
  observed in use, on the owner's next call; the feature's quirk says what would go wrong.
- Anchors: `companion-macos/Sources/Companion/Session/CompanionSession.swift`,
  `companion-windows/src/session/Session.cpp`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/recording/RecordingController.kt`,
  `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt`.

## Findings

- 2026-12-15. Both companions, the app and the docs are done. `swift test` passes on the Mac (with
  `MicWatcherTests`, two session tests and a `micHolders` exclusion test); `companion-tests.exe` passes
  46 of 46 on the Windows host, with the recorded fixtures byte for byte. The app's
  `RecordingControllerTest` covers the question, «Отмена» and stop; `Recording_CallEnded_*` hold the
  dialog in three themes. A probe of `kAudioProcessPropertyIsRunningInput` on this Mac read the output
  side right (`say` → `runningOutput`); nothing held a microphone during it, so the input side is
  read from the SDK header (`AudioHardware.h`, `kAudioProcessPropertyIsRunningInput = 'piri'`) and not
  yet seen to change.
- The window comes forward through `Desktop.requestForeground` where the system has it (macOS) and a
  moment of always-on-top elsewhere: Windows refuses the foreground to a background process.
- 2026-12-16, the question never came. A probe of the process list on this Mac, once a second, showed
  why. A Meet call in Chrome held the microphone through `com.google.Chrome.helper` and let go of it
  when the owner left, so the input side does change as the item expected. But while pisar records,
  `com.apple.replayd` (ScreenCaptureKit's daemon, parent launchd) also reads as capturing input, for
  the whole recording: it serves the companion's own stream of the call's sound. The holders were never
  empty, and `micReleased` was never sent. The companion now leaves that daemon out (`notCallHolders`,
  `SourcesTests.screenCapturesDaemonDoesNotHoldTheMicrophoneForTheWatch`, whose mutant fails). Then,
  on the installed app, `ffmpeg` held the microphone for 15 s during a recording and let go. The window
  came forward with «Созвон закончен?» about 5 s later. «Остановить» was not clicked through the dialog
  in that run; `RecordingControllerTest` holds it.
