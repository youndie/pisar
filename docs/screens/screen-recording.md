---
id: screen-recording
title: Recording
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "the record button in the title bar; «Записать» in the menu bar; the button of the empty library"
parent_feature: feature-capture-call
calls_api:
  - endpoint-companion-protocol
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt
---

# Screen: Recording

The screen is two things under one name: a sheet that sets a recording up, and a panel that takes the
content area while it runs.

**What exists** ([B-16](../backlog/B-16-start-and-stop-from-the-app.md)): every state below, with plain
toon-ui controls — buttons, a radio group, text fields, lines of text — and all three entries. **What
is target:** the drawing, and what the panel does beyond stopping. The design's two-column sheet, the
participants' suggestions and chips, and the pinned row of `Library_Recording` are stage 5's; the live
levels, the microphone's choice and editing the title and participants in the panel are
[B-35](../backlog/B-35-the-panel-shows-and-edits.md). The drawing comes from the design (Claude Design project
`fc2c88bc-3b5a-4dc2-a976-c589ef695d0b`, `Recording.dc.html`) once its references exist
([B-28](../backlog/B-28-freeze-design-and-references.md)); the `design:` block comes with them. **Not
yet observed:** `Recording`, `Silent` and `Stopping` on a real call, which ask for the system's
permissions (B-03, research D17).

## 0a. Code anchors

| What | File |
|---|---|
| The screen, every state under its design name | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt` |
| The states and the transitions between them | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/RecordingController.kt` |
| The source list, the last source, the default title | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Sources.kt` |
| The three entries: the title bar's button, the menu bar, the window | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| Each state reached by clicks on the real content | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/RecordingScreenTest.kt` |
| Each state and transition of the controller | `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecordingControllerTest.kt` |

## 0. Entry point and visibility

- **Entry point:** the record button in the title bar (appframe's `actions` slot); «Записать» in the
  menu bar item's menu; the button of the empty library, which `Library_Empty` will draw.
- **Shown when:** always. While a recording runs the title bar's button shows its timer and the menu
  bar's mark is a red dot. Closing the window while recording only hides it: the recording keeps
  running and the menu bar reopens it.

## 1. Screen states

Each state's root carries a test tag that is its design name, `Recording_<State>`; the tests find a
state by that name.

- [x] **Setup:** the sheet, prefilled: the applications playing sound and all system sound, one
  application preselected, the title. Enter starts the recording
- [x] **SetupNoSource:** no application is playing sound; the sheet says so and records all system sound
- [x] **Starting:** the companion has been asked and has not answered; the button is busy
- [x] **StartFailed:** the reason in one line, a line pointing at the system's permission settings, a
  retry and a close
- [x] **Recording:** the panel: the timer, the title, the source, the participants, stop
- [x] **Silent:** the panel, and a line saying the call has been flat for 10 s and what that usually means
- [x] **Stopping:** the companion has been told to stop and the files are being closed; the button is busy

Two states outside the screen's list stand in for screens not built: the app's empty state is tagged
`Library_Empty`, and a finished recording is tagged `RecordingEnded` — where `Meeting_Processing` will
take over — saying whether the meeting was stored, and why it ended if it was not stopped.

## 2. API integration

| Call | Contract | Endpoint document |
| :--- | :--- | :--- |
| `listSources` | the companion protocol | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| `start`, `stop` | the companion protocol | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| events `silent`, `sound` | the companion protocol | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |

## 3. Initialisation

**Input parameters:** none. The menu bar's «Записать» takes the last source and skips the sheet.

**Requests on opening the sheet:**

| Call | Condition | Result |
| :--- | :--- | :--- |
| `listSources`, from a companion launched for the question | the sheet opens | the sources; about 0.16 s on the stand, launch included (`RealCompanionTest`) |

**Handling the responses:**

| Call | Case | Screen state |
| :--- | :--- | :--- |
| `listSources` | at least one application | **Setup**, preselecting the last source if it is playing, else the first application |
| `listSources` | `system` only | **SetupNoSource** |
| `listSources` | the companion cannot be started or does not answer | **StartFailed**, with its reason: the recording the sheet was for could not start either |

## 4. UI elements, top to bottom

### 4.1. The setup sheet (Setup, SetupNoSource)

- **Source:** a radio group of the sources by name, all system sound as «Весь звук системы»; in
  `SetupNoSource`, a line saying nothing plays instead.
- **Microphone:** a line, «по умолчанию»; the device is not chosen yet.
- **Title:** prefilled «Созвон 12 ноя, 18:10» — the design's words, the day, the month's short name,
  the time; editable.
- **Participants:** optional; names separated by commas, blanks and repeats dropped. The owner is not
  typed: they are the microphone channel (research D9). The names go into `meta.json` as the expected
  others, a hint for matching voices (B-18), not a list of voices.
- **Start** («Начать») and **Enter**, anywhere on the sheet:

| Case | Screen state |
| :--- | :--- |
| the companion answered `start` with `started` | **Starting**, then **Recording**; event `recordStart`; the source becomes the last source |
| the companion answered `error`, did not answer, or could not be started | **StartFailed** |

- **Cancel** («Отмена»): the sheet closes, nothing is recorded.

### 4.2. The recording panel (Recording, Silent, Stopping)

- **Timer**, `mm:ss` (`h:mm:ss` past an hour), the **title**, the **source** and the **participants**,
  «я» first.
- **Stop** («Остановить»): `stop`; **Stopping**, then the finished recording; event `recordStop`.
- **On `silent` for the call:** **Silent**; event `captureSilent`; `sound` brings **Recording** back.
  A silent microphone changes nothing.

### 4.3. The menu bar

A mark — a ring, or a red dot while recording — and a menu: «Записать» (the quick start) or «Остановить
запись», «Открыть окно», «Выйти». Quitting stops a running recording first, so its files are closed.

## 5. Navigation (summary)

- the sheet confirmed ──▶ the recording panel
- **StartFailed** ──▶ the sheet again («Ещё раз»), or the empty screen («Закрыть»)
- stop, or the companion gone ──▶ the finished recording ──▶ the empty screen («Закрыть»)
- target: **StartFailed**, **Silent** ──▶ `Settings_PermissionMissing`; stop ──▶ `Meeting_Processing`;
  another meeting in the library ──▶ that meeting, with `Library_Recording` pinned on top

## 6. Quirks

- **The quick start with no recording before it opens the sheet.** There is no last source to take,
  and recording all system sound unasked is a choice the user did not make.
- **A last source that is not playing is started anyway.** The companion does not check that the
  application plays: it taps it by bundle id with process restore on (research D13,
  `CoreAudioCapture.swift`). Whether the system creates such a tap — then the call is flat and the
  screen goes **Silent** after 10 s — or refuses it — **StartFailed** — is not observed (B-03).
- **The sheet asks a companion of its own.** Listing needs no permission; the recording launches
  another companion, so nothing from the question outlives it.
