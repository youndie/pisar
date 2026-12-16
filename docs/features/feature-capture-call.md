---
id: feature-capture-call
title: Capture a call
type: feature
status: active
owner: unassigned
involved_services:
  - companion-macos
  - companion-windows
  - app
client_entries:
  - screen-recording
  - screen-menubar
  - screen-onboarding
api:
  - endpoint-companion-protocol
tags: [capture]
---

# Capture a call

**What exists:** the capture companion and its protocol (B-12, B-13), the recorder that writes a call
to a directory (B-14), silence reported and an unheard call not stored (B-15), the `Recording`
screen with its three entries (B-16), and the microphone's choice, both live levels and a recording
named while it runs ([B-35](../backlog/B-35-the-panel-shows-and-edits.md)), all exercised through a companion over pipes and the real
companion's source list. **Not yet observed:** a Zoom or Google Meet call recorded end to end; a 116-minute podcast played on this
Mac went through the app end to end on 2026-11-14 ([B-06](../backlog/B-06-rq4-diarization-and-names.md)). Capture asks for the
audio-capture and microphone permissions, which only the owner grants, and is measured in use as RQ1
([B-03](../backlog/B-03-rq1-capture.md), research D17). The panel and the setup sheet are drawn to the design
(B-47, B-53), the recording is pinned in the library (`Library_Recording`, B-41), and what it records is
processed (`Meeting_Processing`, B-36, B-42). With «Текст во время звонка» on, the panel shows the text
recognized so far ([B-80](../backlog/B-80-recording-screen-shows-live-text.md); the layer, B-78). **Target:** suggestions from known participants on the setup sheet.

## 1. Overview

The user is on a call in Zoom or in Google Meet in a browser. They start a recording in pisar, and
pisar records what the call app plays and what the user's microphone hears, as two channels, without
joining the call and without the other participants' software knowing. When the user stops, the
recording is a meeting waiting to be transcribed.

Why two channels: the microphone channel is the owner, by construction, and everything on the call
channel is somebody else. That is the first of the three sources of speaker names (research D9), and
it costs nothing to get right at capture and cannot be recovered afterwards.

## 2. Business rules

* pisar never joins a call and adds nothing to it (D1). It captures from the local machine.
* A recording starts only when the user starts it: the owner's answer is a manual start only
  (research §3). Nothing offers to record when a call begins.
* A recording has two channels, the chosen source and the microphone — the system's default input, or
  the one chosen on the sheet, where its level shows before anything is recorded. Each frame carries its sample
  index and host time, so the channels line up by host time though the microphone runs on a clock of
  its own (companion-macos, section 3).
* The source is one application that is playing sound now, or all system sound. All system sound is
  preselected, unless the last recording chose a source that is listed again. The first real call
  (2026-11-14, Meet in Chrome) recorded through Chrome's helper by bundle id came back silent, so one
  application is a choice the user makes, not the default ([B-03](../backlog/B-03-rq1-capture.md)).
* The user keeps hearing the call: capture does not mute the source.
* While a recording runs its panel shows both channels' levels, a few times a second.
* A recording's title and its expected participants can be changed while it runs; what the panel says
  when it ends is what the meeting is called.
* A running recording is visible outside its panel: the title bar's button shows its timer, and the
  menu bar's glyph turns into a filled ring whose popover shows the time. Closing the window does not
  stop it.
* The companion stores nothing. Audio is written by the app, under the app's data directory.
* Silence is reported, not recorded: after 10 s of a flat level on the call channel the user is told,
  and a recording whose call never had a level stores no meeting.
* A recording that loses its companion ends with what was captured, and says why.
* A recording never stops by itself. When every other application that held a microphone during it has
  let go of it, the window comes forward and asks «Созвон закончен?»: «Остановить» stops it, «Отмена» —
  or no answer — keeps it, and an application taking the microphone again withdraws the question
  ([B-76](../backlog/B-76-ask-when-the-call-ends.md)).
* A gap in capture is kept with the meeting as a gap, never closed up.
* A meeting gets a title, by default «Созвон 12 ноя, 18:10» — the word for a call, the date and the
  time — and an optional list of the expected others. The owner is always there and is not listed:
  they are the microphone channel. *Target:* suggestions from known participants (they need the store).
* The app says nothing about consent to being recorded (D15).
* Nothing recorded leaves the machine (D5).

## 3. Flow

1. The user opens the setup sheet: from the record button in the title bar, or from the button of the
   empty library.
2. The app launches a companion, asks it for the sources (`listSources`) and closes it.
3. The user confirms. The app launches the companion that records, sends `start` with the source; the
   companion creates the capture and begins streaming frames.
4. While it runs, the companion streams both channels and sends events; the app writes the audio and
   shows the timer.
5. The user stops. The app sends `stop`, closes the files, and the recording is a meeting.

From the menu bar the user can skip steps 1–2: «Записать» starts at once with the last source.

Both processes are local and one starts the other; there is no credential between them.

## 4. Code anchors

| Service | Code |
|---|---|
| companion-macos | `companion-macos/Sources/Companion/` — capture and the companion's end of the protocol |
| companion-windows | `companion-windows/src/` — the same on Windows, through WASAPI ([B-66](../backlog/B-66-companion-windows.md)) |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/` — the companion's lifecycle, the recorder, the screen's states |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt` — the `Recording` screen |
| app | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` — the window and the menu bar |
| app | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) — the contract both ends are written against |

What the capture is built on, as read for the research (§1.1):

| What | Where |
|---|---|
| Process taps | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/AudioHardwareTapping.h` |
| What a tap can name and how it mixes | `$SDKROOT/System/Library/Frameworks/CoreAudio.framework/Headers/CATapDescription.h` |

## 5. Scenarios (BDD / test cases)

The automated scenarios run against a companion over pipes, which sends what a real one would; none
has run on a real call (B-03).

### Scenario: A call is recorded from the setup sheet
* **Given:** an application is playing sound, and both permissions are granted
* **When:** the user opens the setup sheet and presses Enter
* **Then:** the screen passes through `Recording_Starting` to `Recording_Recording`, the event
  `recordStart` fires
* **And:** when the user stops, the screen passes through `Recording_Stopping`, the event `recordStop`
  fires, and a meeting with two channels of audio is stored
* **And:** while it runs, both levels move with the sound on their channel and fall when it stops
* **Automated:** `RecordingScreenTest`, `RecorderTest.a recording writes both channels and says it was stopped`, `RecorderTest.both levels follow their channel's frames and fall when the sound stops`, `RecordingScreenTest.the panel shows both levels move and fall, and names a quick start`
* **And:** once the ended panel is closed, the recording stands in the meeting's place as
  `Meeting_Processing` while it is transcribed ([B-42](../backlog/B-42-meeting-processing.md)); that step has no test

### Scenario: The microphone is chosen on the sheet
* **Given:** two microphones are connected
* **When:** the user opens the setup sheet and chooses the second
* **Then:** the sheet shows that microphone's level, and the recording takes it
* **And:** the sheet's own hold on the microphone is let go before the recording opens it
* **Automated:** `RecordingScreenTest.the sheet picks the microphone and shows its level, and the recording takes it`, `RecordingLevelsTest.a chosen microphone moves the level to it, and the recording takes it`, `companion-macos/Tests/CompanionTests/CompanionSessionTests.swift` — `aMonitorSendsTheMicrophonesLevelAFewTimesASecondAndNoAudio`, a free function of Swift Testing

### Scenario: A quick start is named while it runs
* **Given:** a recording started from the menu bar, with the default title and no participants
* **When:** the user types a title and names in its panel
* **Then:** the recording's `meta.json` carries them, and so does the meeting when it ends
* **Automated:** `RecordingLevelsTest.a quick start is named in the panel, and the recording is told each edit`, `RecorderTest.a title edited while recording is meta_json's title when it ends`

### Scenario: Capture reports silence instead of recording nothing
* **Given:** the audio-capture permission is denied
* **When:** a recording has run for 10 seconds
* **Then:** the app is in `Recording_Silent`, and the event `captureSilent` has fired
* **And:** no empty meeting is stored
* **Automated:** `RecordingControllerTest.capture reports silence instead of recording nothing`

### Scenario: The call ends and the app asks
* **Given:** a recording is running, and the call application has held the microphone for 10 s or more
* **When:** it lets go of every microphone for 5 s
* **Then:** the window comes forward with «Созвон закончен?» over the panel; «Остановить» stops the
  recording, «Отмена» keeps it, and the call taking the microphone again closes the question
* **And:** nothing is stopped without an answer
* **Automated:** `RecordingControllerTest.the call application letting go of the microphone asks, and taking it again withdraws the question`, `RecordingControllerTest.cancel keeps recording, and stopping closes the question`, `companion-macos/Tests/CompanionTests/MicWatcherTests.swift`, `companion-windows/tests/Tests.cpp` — `aCallApplicationLettingGoOfTheMicrophoneIsReportedWhileRecording`; leaving a real Zoom or Meet call is not observed

### Scenario: No application is playing sound
* **Given:** no application is playing sound
* **When:** the user opens the setup sheet
* **Then:** the screen is `Recording_SetupNoSource`: it says so and records all system sound
* **Automated:** `RecordingScreenTest.the title bar opens Recording_SetupNoSource, and Enter records all system sound`

### Scenario: The recording does not start
* **Given:** the companion refuses to start the capture
* **When:** the user confirms the setup sheet
* **Then:** the screen is `Recording_StartFailed` with the reason in one line
* **And:** no meeting is stored
* **Automated:** `RecordingScreenTest.a refused start is Recording_StartFailed, and its retry opens the sheet again`, `RecorderTest`
* *Target:* a way to `Settings_PermissionMissing`; until it is built, a line points at the system's settings

### Scenario: A quick start from the menu bar
* **Given:** a recording was made before, from some source
* **When:** the user chooses «Записать» in the menu bar
* **Then:** a recording starts with that source, the default title and no sheet
* **Automated:** `RecordingControllerTest.a quick start records the last source with the default title and no sheet`
* **And:** the menu bar shows `MenuBar_Recording` ([B-50](../backlog/B-50-menu-bar.md))

### Scenario: The owner reads the call while it is recorded
* **Given:** «Текст во время звонка» on, the model installed, a call being recorded
* **When:** someone speaks
* **Then:** the panel shows the line under the participants, «Я» or «Собеседник», without the call's echo; a
  new line scrolls into view while the reader is at the end, and nothing above the text moves
* **Automated:** `LiveTextPanelTest.a new line scrolls into view without moving the panel, unless the reader has scrolled up`, `RecordingsInProgressTest.the recording in progress is listed and read without the call's echo or empty pieces`

### Scenario: The user reads another meeting while recording
* **Given:** a recording is running
* **When:** the user opens another meeting in the library
* **Then:** the library is in `Library_Recording`: the running recording is its first row, with the
  timer, and a click on it returns to the recording panel
* **Automated:** `LibraryRecordingLight` — the pinned row drawn (`app/src/test/kotlin/io/github/youndie/pisar/app/ui/DesignFixtures.kt`); the click back to the panel has no test

### Scenario: The companion dies during a call
* **Given:** a recording is running
* **When:** the companion process exits
* **Then:** the recording ends, what was captured is kept as a meeting, and the screen says why it ended
* **And:** the app does not restart the companion into the same recording
* **Automated:** `RecorderTest`, `RecordingControllerTest.a companion that dies ends the recording by itself`

## 6. Out of scope

* Turning the recording into text and speakers: `feature-transcribe` and `feature-speakers`, not
  written yet.
* Naming the call's voices during the call: the live text tells only «Я» from «Собеседник» (research D18).
* Detecting that a call has started.
* Granting the permissions: `feature-onboarding-permissions`, not written yet.
* Video and screen capture; Linux. Windows records through companion-windows (B-66, B-68).

## 7. Quirks

None of these has been observed on a real call yet. They are what the research expects, each with the
item that will observe it.

* **A denied capture permission is expected to produce silence, not an error** (lead L3). The whole
  `Silent` path exists because of it. Observed in [B-03](../backlog/B-03-rq1-capture.md).
* **A browser may play a call from a helper process**, not from the process the user sees. A tap of
  the application by bundle id takes its helpers in (D13); if it did not, the tap would be silent with
  every permission granted — indistinguishable, from the app's side, from the quirk above. Observed in
  [B-03](../backlog/B-03-rq1-capture.md).
* **The end of a call is read off the microphone.** A call application that keeps it after the call
  never asks; one that lets go of it on mute asks mid-call, and «Отмена» answers that. Observed in
  [B-76](../backlog/B-76-ask-when-the-call-ends.md).
* **Without headphones the microphone channel also holds the remote voices.** Capture does nothing
  about it; whether anything can is [B-06](../backlog/B-06-rq4-diarization-and-names.md).
* **The capture path itself is not final.** If RQ1 falls back to ScreenCaptureKit, the permission is
  a different one and the states that mention it change their text (research §1.1, consequence 5).
