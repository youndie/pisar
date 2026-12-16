---
id: screen-onboarding
title: Onboarding
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "the window, on the first launch"
parent_feature: feature-capture-call
calls_api:
  - endpoint-companion-protocol
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/OnboardingScreen.kt
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Welcome: Onboarding_Welcome_InkGouacheLight
    Microphone: Onboarding_Microphone_InkGouacheLight
    SystemAudio: Onboarding_SystemAudio_InkGouacheLight
    ModelDownload: Onboarding_ModelDownload_InkGouacheLight
    TestCapture: Onboarding_TestCapture_InkGouacheLight
    Denied: Onboarding_Denied_InkGouacheLight
---

# Screen: Onboarding

The first run ([B-49](../backlog/B-49-onboarding.md)): one sheet in the middle of a window with no sidebar
and no record button, as the design's `PisarOnboardingView` draws it. It covers what the app does, the two
permissions, the models, and a sound check. Each permission is asked of the system and read back through
the companion's `checkPermissions` and `requestPermission` (protocol 0.4,
[endpoint-companion-protocol](../api/endpoint-companion-protocol.md)). The drawing comes from the design,
frozen in `reference/design/project/`.

## 0a. Code anchors

| What | File |
|---|---|
| The screen: the sheet, its six states, the words | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/OnboardingScreen.kt` |
| The steps behind its two buttons | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/Onboarding.kt` |
| What the system allows, through a companion of its own | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/SystemAccess.kt` |
| The sound check: a capture measured and dropped | `app/src/main/kotlin/io/github/youndie/pisar/app/recording/CaptureProbe.kt` |
| When it is shown, and what ends it | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| The steps on fakes | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/OnboardingTest.kt` |
| The buttons on the real content | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/OnboardingScreenTest.kt` |
| The fixtures, one per state and theme | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/OnboardingFixtures.kt` |

## 0. Entry point and visibility

- **Entry point:** the window at launch.
- **Shown when:** the data directory has no `onboarded` file and the store has no meeting. «Всё работает»
  writes the file, and the window becomes the library. An owner who already has meetings never sees it.

## 1. Screen states

- [x] **Welcome:** what the app does and that everything stays on this machine; «Начать»
- [x] **Microphone:** step 2; «Разрешить микрофон» shows the system's prompt; «Не сейчас» goes on
- [x] **SystemAudio:** step 3; «Разрешить звук системы» shows the system's prompt for screen and system audio recording; «Не сейчас» goes on
- [x] **ModelDownload:** step 4; the models and their sizes. «Загрузить» starts the download, and then the progress shows how much and about how long. «Дальше» waits for it to end
- [x] **TestCapture:** step 5; the microphone's and the system's levels from a capture nothing is written from; «Всё работает», «Не слышно»
- [x] **Denied:** in place of step 3; where to switch the permission on; «Открыть Системные настройки», «Проверить снова»

## 2. API integration

| Call | Contract | Endpoint document |
| :--- | :--- | :--- |
| the permissions' status and requests | `checkPermissions`, `requestPermission` → `permissions` (0.4) | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |
| the sound check | `start` with `system`, frames measured only; stdin closed to end it | [endpoint-companion-protocol](../api/endpoint-companion-protocol.md) |

## 3. Initialisation

**Input parameters:** none. The first step reads both permissions once, so the steps already granted are
skipped.

## 4. UI elements, top to bottom

- «ШАГ N ИЗ 5» and five dots: the steps behind in ink, this one in the accent. **Denied** reads as step 3.
- **Welcome:** the kit's splash title card, «pisar» and «Созвоны в текст, на этом Mac». Every other state
  has a 56 dp tile with the step's icon instead; on **Denied** the tile is the warning's colour.
- The title and the text.
- **ModelDownload:** the models as `Settings` lists them (recognition; the two that tell voices apart), each
  with its size; once agreed, the progress bar and «Загружаю 203 МБ из 534 МБ · около 2 минут».
- **TestCapture:** the microphone's meter with the default input's name, and the system's meter with what
  plays now («сейчас: Safari») when an application does.
- **Denied:** the three places to switch it on.
- The main button, the second one as a text button, and a note at the bottom right.

## 5. Navigation (summary)

- **Welcome** ──▶ the first of **Microphone**, **SystemAudio**, **ModelDownload** still needed, else
  **TestCapture**
- **Microphone** ──▶ the next needed step, whatever the answer
- **SystemAudio** ──▶ granted: the next needed step; refused or not known: **Denied**
- **Denied** ──▶ «Проверить снова» granted: the next needed step
- **ModelDownload** ──▶ **TestCapture**
- **TestCapture** ──▶ «Всё работает»: the library; «Не слышно»: **Denied**

## 6. Quirks

- **On Windows both permission steps are skipped.** Loopback asks for no permission, and the microphone's
  privacy switch is not read (the Windows companion reports it as `undetermined`). Its steps read
  «Шаг 1», then «Шаг 4».
- **The system's audio has no «denied» before it is asked.** `CGPreflightScreenCaptureAccess` answers only
  whether access is granted. **Denied** is shown when a request in this run came back without it.
- **Nothing is downloaded until «Загрузить»** (D5). The design draws the step during the download; before it,
  the button reads «Загрузить» and there is no progress, which the design does not draw.
- **A grant after the system's settings may need pisar restarted.** macOS can keep the old answer for a
  running process; «Проверить снова» then still reads not granted. This has not been observed on the
  installed app.
