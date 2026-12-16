---
id: screen-meeting
title: Meeting
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "a row of the sidebar's library; the newest meeting when none is chosen"
parent_feature: feature-library-and-search
calls_api: []
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/MeetingView.kt
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Processing: Meeting_Processing_InkGouacheLight
    Failed: Meeting_Failed_InkGouacheLight
    Content: Meeting_Content_InkGouacheLight
    AutoNamed: Meeting_AutoNamed_InkGouacheLight
    UnnamedSpeakers: Meeting_UnnamedSpeakers_InkGouacheLight
    AddParticipant: Meeting_AddParticipant_InkGouacheLight
    ReassignTurn: Meeting_ReassignTurn_InkGouacheLight
    Playing: Meeting_Playing_InkGouacheLight
    Find: Meeting_Find_InkGouacheLight
    AudioDeleted: Meeting_AudioDeleted_InkGouacheLight
---

# Screen: Meeting

One meeting beside the library: who was there and what each said, and the player.

**What exists** ([B-40](../backlog/B-40-meeting-content.md)): `Content` — the header with the title, a line
of facts and the people as the kit's speaker stickers, the transcript as the kit's `ToonTranscriptTurn`s
with its scrollbar, and the player bar — opened from the sidebar, and on the newest meeting when none is
chosen. A recording being processed stands in its place — the header from its `meta.json`, the three
stages with their bars — and a failed one shows the reason, a retry and its log
([B-42](../backlog/B-42-meeting-processing.md)). The player plays the meeting's call and microphone mixed, from the bar or from a
turn, and a meeting whose audio went says when and why ([B-44](../backlog/B-44-meeting-playback.md)).
An expected participant is added from the header, and a turn is given to someone else
(B-45). A voice is named from its turn's «назвать голос» ([B-52](../backlog/B-52-naming-sheet.md)). The title
is renamed in place: a click on it or its pencil, then Enter or a click away. Escape leaves it as it was
([B-59](../backlog/B-59-rename-a-meeting.md)). The pencil is not in the design. A banner over the transcript lists the voices a profile named, each with «Отменить», or counts the
voices with no name and leads to the naming sheet ([B-51](../backlog/B-51-meeting-voice-banners.md)).
**What is target:** filtering by a person. ⌘F finds in the open meeting, Enter and Shift+Enter
step through the matches, Escape closes it ([B-43](../backlog/B-43-meeting-find.md)). The drawing comes from the
design's `PisarMeetingView`, frozen in `reference/design/project/`.

## 0a. Code anchors

| What | File |
|---|---|
| The view, and a stored meeting as its page | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/MeetingView.kt` |
| The meeting chosen in the sidebar, read from the store | `app/src/main/kotlin/io/github/youndie/pisar/app/Main.kt` |
| The stages, and a recording's header from its meta | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/MeetingProgressTest.kt` |
| The player: the recordings mixed, from a second | `app/src/main/kotlin/io/github/youndie/pisar/app/playback/MeetingPlayer.kt` |
| Mixing, skipping, rates, seeking | `app/src/test/kotlin/io/github/youndie/pisar/app/playback/MeetingPlayerTest.kt` |
| Matches counted and stepped through | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/MeetingFindTest.kt` |
| Turns, people and facts from a stored meeting; the title renamed; the voice banners | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/MeetingViewTest.kt` |
| A title changed in the store | `store/src/test/kotlin/io/github/youndie/pisar/store/EditTest.kt` |
| The design's sample as fixtures draw it | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/DesignSample.kt` |
| `Meeting_Content` at both sizes in the three themes | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/DesignFixtures.kt` |

## 0. Entry point and visibility

- **Entry point:** a row of the library; with none chosen, the newest meeting.
- **Shown when:** nothing records and the settings are closed; a recording takes the content. While a
  recording is processed, or its processing failed, it takes the meeting's place until a meeting is
  chosen in the sidebar.

## 1. Screen states

- [x] **Processing:** the stages of a recording being transcribed, in the meeting's place
- [x] **Failed:** processing failed: the reason, a retry
- [x] **Content:** the header, the transcript, the player
- [x] **AutoNamed:** voices named by their profiles, a banner to undo each
- [x] **UnnamedSpeakers:** voices without a name, and the way to name them
- [x] **AddParticipant:** an expected participant added from the header
- [x] **ReassignTurn:** one turn moved to another speaker
- [x] **Playing:** the turn being played marked, the bar running
- [x] **Find:** matches in the meeting marked, the current one in `primary`
- [x] **AudioDeleted:** the audio gone, the transcript kept

## 2. API integration

None: `MeetingStore.meeting`, `speakers` and `segments` on the IO dispatcher, whenever the chosen meeting
or the library changes.

## 3. Initialisation

The newest meeting opens when none has been chosen; a chosen one stays open until another is chosen or
it leaves the library.

## 4. UI elements, top to bottom

- **Title**, 28/36 in the display face, one line, ellipsis.
- **Facts**, 14/20 at 600, muted: «Чт, 12 ноября», «10:30–10:52», «22 мин», «Zoom», «6 голосов».
- **People**, 48 dp: each a 24 dp sticker and the name; the owner «Я», a voice without a name «Голос N»
  and muted, an expected participant who never spoke dashed and muted; «+» after them opens the add card.
- **Voice banner**, 52 dp, 6 dp under the people: the design's `sheet` in `chipSelected`, in ink. Either
  «Узнаны по голосу:» and each voice a profile named, with its sticker and «Отменить»; or «2 голоса без
  имени.» and «Дать имена». The transcript then starts 64 dp lower.
- **Transcript**, from 148 dp to 72 dp above the foot: a speaker's consecutive segments as one turn, the
  time of its first.
- **Player**, 48 dp at the foot: play or pause, «00:15 / 22:23», the bar, which moves the place; a
  turn's play action plays from it, and the turn heard is marked. With the audio gone: the line «Аудио
  удалено 20 ноября по сроку хранения. Текст и имена остаются.» in its place, and no turn plays.

## 5. Navigation (summary)

```
sidebar row ──▶ that meeting
«Настройки» ──▶ settings; a row ──▶ back to a meeting
```

## 6. Quirks

- **A find counts as the design counts**: every occurrence of the typed text, in any case, inside words
  too; it does not stem, as the library's search does, so «миграц» finds «миграция» and «миграции» but
  «миграция» does not find «миграции».
- **Opening a find leaves the transcript where it stands**, as the design draws it; a step brings the
  current match into view.

- **One banner at a time, and the first one stays.** A meeting with voices a profile named and voices with
  no name shows the first banner only. A voice stays auto-named until it is undone or named in the naming
  sheet; the design has no «keep», so the banner of a meeting whose names were right never goes away, and
  hides the count. Undoing a voice turns it unnamed, and the count banner then counts it.
- **«Дать имена» opens the sheet on the first unnamed voice.** The sheet names one voice, and the banner
  then counts one fewer.
- **The banners count only voices that spoke.** An expected participant who never spoke is not a voice
  to name or to undo.

- **A turn's time is its first segment's start**, rounded to the second.
- **The design's sample times turns by their words** (4 s in, half a second a word and 1.6 s a line); the
  fixtures do the same so they draw what the references draw — the app uses the segments' own times.
