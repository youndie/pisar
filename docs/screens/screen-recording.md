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
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Setup: Recording_Setup_InkGouacheLight
    SetupNoSource: Recording_SetupNoSource_InkGouacheLight
    Starting: Recording_Starting_InkGouacheLight
    StartFailed: Recording_StartFailed_InkGouacheLight
    Recording: Recording_Recording_InkGouacheLight
    Silent: Recording_Silent_InkGouacheLight
    Stopping: Recording_Stopping_InkGouacheLight
---

# Screen: Recording

The screen is two things under one name: a sheet that sets a recording up, and a panel that takes the
content area while it runs.

**What exists** ([B-16](../backlog/B-16-start-and-stop-from-the-app.md)): every state below, with plain
toon-ui controls — buttons, radio groups, text fields, bars, lines of text — and all three entries;
and ([B-35](../backlog/B-35-the-panel-shows-and-edits.md)) the microphone chosen on the sheet with its
live level, both channels' live levels in the panel, and the title and participants edited in the
panel. Since [B-47](../backlog/B-47-recording-drawn.md) the panel — `Recording`, `Silent`, `Stopping` — is drawn
as the design draws it, with the kit's meters and chips, and the recording is pinned in the library.
Since [B-53](../backlog/B-53-setup-sheet.md) the setup sheet is drawn too, two columns over the window. The drawing comes from the design, frozen
in `reference/design/project/` with one reference PNG per artboard
([B-28](../backlog/B-28-freeze-design-and-references.md)); the `design:` block names the Ink & Gouache
light one at 1280 × 800 for each state, and the other two themes and 960 × 600 lie beside it. **Not
yet observed:** `Recording`, `Silent` and `Stopping` on a real call, which ask for the system's
permissions (B-03, research D17).

## 0a. Code anchors

| What | File |
|---|---|
| The screen, every state under its design name | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt` |
| The states and the transitions between them | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/RecordingController.kt` |
| The source list, the last source, the default title | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Sources.kt` |
| The inputs and the sheet's microphone monitor | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Microphones.kt` |
| The levels: the meter of every 100 ms, and the bar's decibels | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/Levels.kt` |
| The microphone, the levels and the panel's edits through the controller | `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecordingLevelsTest.kt` |
| The live text in the panel: its turns, following the end | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/LiveTextPanel.kt` |
| Where the panel's live text is read from: the recording's settled live lines | `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/RecordingsInProgress.kt` |
| «Созвон закончен?» over the panel | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/CallEndedDialog.kt` |
| The three entries: the title bar's button, the menu bar, the window | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| Each state reached by clicks on the real content | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/RecordingScreenTest.kt` |
| Each state and transition of the controller | `app/src/test/kotlin/io/github/youndie/pisar/app/recording/RecordingControllerTest.kt` |

## 0. Entry point and visibility

- **Entry point:** the record button in the title bar (appframe's `actions` slot), the kit's
  `ToonRecordButton` since [B-26](../backlog/B-26-window-shell.md); «Записать» in the menu bar item's
  menu; «Записать созвон» of the empty library ([screen-library.md](screen-library.md), `Empty`).
- **Shown when:** always. While a recording runs the title bar's button reads «Стоп» with its timer and
  stops it, and the menu
  bar's mark is a red dot. Closing the window while recording only hides it: the recording keeps
  running and the menu bar reopens it.

## 1. Screen states

Each state's root carries a test tag that is its design name, `Recording_<State>`; the tests find a
state by that name.

- [x] **Setup:** the sheet over the window, prefilled: the applications playing sound and all system
  sound, all system sound preselected (or the last source, if listed again), the microphone, the title. Enter starts the recording, Esc closes it
- [x] **SetupNoSource:** no application is playing sound; the sheet says so and records all system sound
- [x] **Starting:** the companion has been asked and has not answered; the same sheet, held, its button busy
- [x] **StartFailed:** the same sheet with the reason in one line, a way to the system's privacy settings,
  a retry and a cancel
- [x] **Recording:** the panel: the timer, the title, the source, both levels, the participants, stop
- [x] **Silent:** the panel, and a line saying the call has been flat for 10 s and what that usually means
- [x] **Stopping:** the companion has been told to stop and the files are being closed; the button is busy

Two states outside the screen's list belong to other screens: the app's empty state is the library's
`Empty` ([screen-library.md](screen-library.md)), and a finished recording is tagged `RecordingEnded` — where `Meeting_Processing` will
take over — saying whether the meeting was stored, and why it ended if it was not stopped.

## 2. API integration

| Call | Contract | Endpoint document |
| :--- | :--- | :--- |
| `listSources` | the companion protocol | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| `listInputs`, `monitor`, event `level` | the companion protocol, 0.2 | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| `start`, `stop` | the companion protocol | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| events `micReleased`, `micTaken` | the companion protocol, 0.3 | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| events `silent`, `sound` | the companion protocol | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |

## 3. Initialisation

**Input parameters:** none. The menu bar's «Записать» takes the last source and skips the sheet.

**Requests on opening the sheet:**

| Call | Condition | Result |
| :--- | :--- | :--- |
| `listSources`, from a companion launched for the question | the sheet opens | the sources; about 0.16 s on the stand, launch included (`RealCompanionTest`) |
| `listInputs`, from another such companion | after the sources | the microphones; none, or a refusal, leaves the default microphone alone |
| `monitor`, from a companion kept for it | the sheet is open, and again for each microphone chosen | the chosen microphone's level; closed when the sheet closes, before the recording opens the microphone |

**Handling the responses:**

| Call | Case | Screen state |
| :--- | :--- | :--- |
| `listSources` | at least one application | **Setup**, preselecting the last source if it is listed, else all system sound |
| `listSources` | `system` only | **SetupNoSource** |
| `listSources` | the companion cannot be started or does not answer | **StartFailed**, with its reason: the recording the sheet was for could not start either |

## 4. UI elements, top to bottom

### 4.1. The setup sheet (Setup, SetupNoSource, Starting, StartFailed)

`PisarRecordSetup` (B-53): a paper sheet over the window under the design's scrim, 760 dp wide at most
and 120 narrower than the window, over whatever the window shows — the open meeting or the empty
library. «Новая запись» and «Enter — начать · Esc — закрыть» head it; the source and the microphone are
its left column, the title and the participants its right.

- **Source** («Источник звонка»): the kit's radio group — Zoom as «Zoom · идёт звонок», Chrome as
  «Chrome · вкладка Google Meet», all system sound as «Весь звук системы», anything else by its name. In
  `SetupNoSource`, «Ни одно приложение сейчас не звучит.» above all system sound alone, and a line that
  an application appears in the list once Zoom or Google Meet sounds.
- **Microphone** («Микрофон»): the kit's level meter, named for the chosen input — the default one
  while «По умолчанию» is chosen — with «встроенный» for the Mac's own, «по умолчанию» for another default.
  A click on it lists «По умолчанию (<the default input's name>)» and every input by name in the kit's
  menu. Choosing one moves the level to it and is the microphone the recording takes (`meta.json`'s
  `microphone`, its UID). With no inputs listed, the meter alone.
- **Title:** prefilled «Созвон 12 ноя, 18:10» — the design's words, the day, the month's short name,
  the time; editable.
- **Participants:** optional; names separated by commas, blanks and repeats dropped. The owner is not
  typed: they are the microphone channel (research D9). The names go into `meta.json` as the expected
  others, a hint for matching voices (B-18), not a list of voices.
- **Start** («Начать запись») and **Enter**, anywhere on the sheet:

| Case | Screen state |
| :--- | :--- |
| the companion answered `start` with `started` | **Starting**, then **Recording**; event `recordStart`; the source becomes the last source |
| the companion answered `error`, did not answer, or could not be started | **StartFailed** |

- **Cancel** («Отмена») and **Esc**: the sheet closes, nothing is recorded.
- **Starting:** the source, the title and «Отмена» are inert and the meter is still; «Начать запись»
  turns. The participants stay editable, as the design leaves them.
- **StartFailed:** the reason under the fields in the danger colour — «Нет доступа к звуку системы: macOS
  не дала разрешение на запись.» when the companion's message names a permission, else «Запись не
  началась: <the message>» — and «Открыть настройки», the system's Screen & System Audio Recording
  pane. «Попробовать снова» (and Enter) opens the sheet again, «Отмена» (and Esc) closes it.

### 4.2. The recording panel (Recording, Silent, Stopping)

- **Timer**, `mm:ss` (`h:mm:ss` past an hour).
- **Title**, a text field: what is typed is the title in `meta.json` at once, so a quick start, which
  starts with the default title, is named here.
- The **source**, and two bars, «Звонок» and «Микрофон»: each channel's highest peak of every 100 ms,
  in decibels from −60 to full scale. They fall to the bottom when the sound stops.
- **Participants**, a text field as on the sheet — «я» is not typed — written to `meta.json` the same way.
- **The live text** ([B-80](../backlog/B-80-recording-screen-shows-live-text.md)), only when the recording
  started with «Текст во время звонка» on and the model installed (B-78): under the participants,
  «ТЕКСТ ВО ВРЕМЯ ЗВОНКА · черновик · голоса — после остановки», then the turns — the kit's sticker,
  «Я» or «Собеседник» and the time from the start, and the lines of one side run together. They are
  the lines `get_live_transcript` gives (B-79), read once a second: a microphone line waits until it is
  settled, and an echo of the call is not shown. Until the first line, «Текст появится, когда кто-то
  заговорит.» The text takes what the panel leaves, so a line that arrives moves nothing above it; it
  scrolls into view while the last turn is in view, and a reader who has scrolled up is left there. In
  a window 600 dp high or less, the participants' field gives the text its room. The line under the
  panel reads «Полный транскрипт с голосами — после остановки.» The design has no artboard for it: the
  fixtures `Recording_LiveFew_*`, `Recording_LiveMany_*` and `Recording_LiveEmpty_*` hold it.
- **Stop** («Остановить»): `stop`; **Stopping**, then the finished recording; event `recordStop`.
- **On `silent` for the call:** **Silent**; event `captureSilent`; `sound` brings **Recording** back.
  A silent microphone changes nothing.
- **On `micReleased`** ([B-76](../backlog/B-76-ask-when-the-call-ends.md)): the window is shown and brought to the front, and the kit's
  dialog «Созвон закончен?» lies over the panel (tag `Recording_CallEnded`; the design has no artboard
  for it, the fixtures `Recording_CallEnded_*` hold it): «Остановить» is stop, «Отмена» closes it and the
  recording goes on. `micTaken`, a stop, or the recording ending otherwise closes it too.

### 4.3. The menu bar

A mark — a ring, or a red dot while recording — and a menu: «Записать» (the quick start) or «Остановить
запись», «Открыть окно», «Выйти». Quitting stops a running recording first, so its files are closed.

## 5. Navigation (summary)

- the sheet confirmed ──▶ the recording panel
- **StartFailed** ──▶ the sheet again («Попробовать снова»), the window («Отмена»), or the system's
  privacy pane («Открыть настройки»)
- stop, or the companion gone ──▶ the finished recording ──▶ the empty screen («Закрыть»)
- another meeting in the library ──▶ that meeting, with the recording pinned on top (`Library_Recording`);
  a click on the pinned row ──▶ the panel again
- «Закрыть» after a stop ──▶ `Meeting_Processing` while the recording is transcribed (B-42)
- target: **Silent** ──▶ `Settings_PermissionMissing` (B-49), which the settings show since B-84

## 6. Quirks

- **The quick start with no recording before it opens the sheet.** There is no last source to take,
  and recording all system sound unasked is a choice the user did not make.
- **A last source that is not playing is started anyway.** The companion does not check that the
  application plays: it captures the applications whose bundle id the source names through
  ScreenCaptureKit (`CoreAudioCapture.swift`); one that is not running at all is **StartFailed**, one
  that is running but silent is a flat call and **Silent** after 10 s (B-03).
- **The sheet asks a companion of its own.** Listing needs no permission; the recording launches
  another companion, so nothing from the question outlives it.
- **The sheet's level opens the microphone.** Its monitor is a companion that holds the microphone while
  the sheet is open, so the system's microphone prompt is expected on the first sheet, not at the first
  start (not observed, B-03). The monitor is closed before the recording's companion starts.
- **The meters hold no ballistics.** The kit's meter at the last 100 ms's peak, nothing held and no
  motion of its own: the design's live strip moves around a level, the app's shows the level it has.
- **The source names are the app's guess.** The companion knows an application by its bundle id, not
  what it plays: Zoom sounding is taken for a call and Chrome for a Google Meet tab, as the library names
  it «Google Meet».
- **«Открыть настройки» opens the system's pane by its URL** (`x-apple.systempreferences:`…
  `Privacy_ScreenCapture`); that the pane opens there was not observed (B-04).
- **The live text follows the setting as it was at the start.** The layer is started with the recording
  (B-78), so turning «Текст во время звонка» on during a call shows nothing until the next one, and
  turning it off leaves this call's text running.
