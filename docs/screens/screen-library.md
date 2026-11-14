---
id: screen-library
title: Library
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "the window: the sidebar stands in it on every screen but onboarding"
parent_feature: feature-library-and-search
calls_api: []
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/LibrarySidebar.kt
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Empty: Library_Empty_InkGouacheLight
    Content: Library_Content_InkGouacheLight
    Recording: Library_Recording_InkGouacheLight
    SearchResults: Library_SearchResults_InkGouacheLight
    NoResults: Library_NoResults_InkGouacheLight
---

# Screen: Library

The library is the window's sidebar and what the content shows beside it: the meetings by day under a
search field, the recording pinned above them, and navigation at the foot. It stays on every screen of
the window but onboarding, so its states are the window's.

**What exists** ([B-26](../backlog/B-26-window-shell.md)): the window it stands in — the stage, the
title bar with its record button, the sidebar at 300 dp (248 below 1200), the split handle that resizes
it within 240–360 dp — and the sidebar listing the store's meetings by day, re-read as processing moves.
The stage runs under the title bar (appframe 0.3.1.47's `background`), and the content lies on the
kit's paper panel (toon-core 0.1.0.38's `ToonPanel`). All five states are drawn as the design draws them, at
both sizes in the three themes ([B-41](../backlog/B-41-library-states.md)): a meeting chosen opens
beside the list; a running recording is pinned above it and takes the content back on a click; the
search finds across the meetings' text with a snippet per row and opens the meeting with its matches;
nothing found is said in one line. **What is target:** a search over titles and participants as well as text.
«Голоса» opens the people screen ([screen-speakers.md](screen-speakers.md)). The drawing comes from the design, frozen in
`reference/design/project/` ([B-28](../backlog/B-28-freeze-design-and-references.md)).

## 0a. Code anchors

| What | File |
|---|---|
| The window's numbers and its body: sidebar, split handle, content | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/Window.kt` |
| The sidebar, and the meetings by day as it lists them | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/LibrarySidebar.kt` |
| `Library_Empty`'s content: the empty title card, the note, «Записать созвон» | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt` |
| The window put together under appframe's title bar | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| The layout's numbers, the handle's drag, the days and the rows' lines | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/WindowTest.kt` |
| The search's rows, days, counts and snippets | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/LibrarySearchTest.kt` |
| Every state at both sizes in the three themes | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/DesignFixtures.kt` |

## 0. Entry point and visibility

- **Entry point:** the window. Onboarding, when it exists, is the one screen without the sidebar.
- **Visible to:** the owner; there are no other users.

## 1. Screen states

The design's coverage table lists five; a ticked one is built and has its screenshot test.

- [x] **Empty:** no meeting yet. The sidebar says so; the content shows the empty title card «Пока тихо»,
  what the app does, and «Записать созвон», the third way into a recording
- [x] **Content:** the meetings by day, one selected and open beside the sidebar
- [x] **Recording:** a recording runs while another meeting is read; it is pinned above the list
- [x] **SearchResults:** the rows found, each with the phrase that matched
- [x] **NoResults:** nothing found, in one line saying where the search looked

## 2. API integration

None: the sidebar reads `MeetingStore.meetings()` on the IO dispatcher whenever the processing state
changes, so a meeting appears once it is imported (B-36).

## 3. Initialisation

The window opens at 1100 × 720 — smaller than the design's 1280 × 800, which the owner found too large in use (2026-11-14) — and cannot be made smaller than 960 × 600. The sidebar is 300 dp wide,
248 dp in a window narrower than 1200; once the handle is dragged, it keeps the width it was given,
held to 240–360 dp.

## 4. UI elements, top to bottom

- **Title bar**, 52 dp: the window's controls, and the record button 20 dp from the right
  ([screen-recording.md](screen-recording.md), section 0).
- **Sidebar**, 14 dp from the left, down to 20 dp from the bottom: the search field «Поиск по
  созвонам» with ⌘K, the days «Сегодня», «Вчера», «Пн, 9 ноября», each row the meeting's title over
  «10:30 · 22 мин · Zoom»; with nothing to list, «Созвонов пока нет» and «Запись появится здесь, как
  только закончится.»; «Настройки» at the foot, which opens and closes the settings.
- **Split handle**, 16 dp: dragged, or ← and → with keyboard focus, it resizes the sidebar.
- **Content**, to 20 dp from the right and the bottom: the screen the window shows.

## 5. Navigation (summary)

```
sidebar «Настройки» ──▶ settings in the content ──▶ «Настройки» again ──▶ back
«Записать созвон» / record button ──▶ Recording_Setup
```

## 6. Quirks

- **A call that ended is listed before it is a meeting.** Under «Обрабатываются», above the days: its
  title and «13:59 · 1 ч 56 мин · Распознаю речь 40%» — the stage and its share, «Размечаю речь» while
  diarization's first pass runs with no count, «В очереди» behind it, «Не получилось». Choosing it brings
  the processing page back. Not in the design (live test, 2026-11-14: on a two-hour call nothing showed
  for most of an hour); `pendingGroup` in `LibrarySidebar.kt`.
- **A recording left unprocessed is queued at start.** Every recording directory with `end.json` that
  is not a meeting yet goes to processing when the app opens, oldest first — what quitting mid-processing
  leaves (`Processor.resume`).

- **The title bar is appframe's in the app, the kit's in the fixtures.** In the app appframe draws the
  window's controls over the stage, with no colour and no title of its own; a fixture has no window, so
  it draws the kit's `ToonTitleBar` with the controls' dashed places, as the design does. The bar's
  glyphs still take their colour from the `MaterialTheme` bridge's `onSurfaceVariant`.
- **The search reads the transcript only.** `MeetingStore.search` indexes segments; the design also
  finds by title and participant. A meeting found by its title alone is not listed yet.
- **A snippet's match is the first word a query term begins**, the term's last two letters dropped —
  near enough to the store's stems for one line of a row; the meeting itself marks what the kit's turn
  marks, the query as typed.
