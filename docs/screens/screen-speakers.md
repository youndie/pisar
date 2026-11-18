---
id: screen-speakers
title: Speakers
type: client_screen
platform: [desktop]
status: active
entry:
  desktop: "«Голоса» at the foot of the sidebar"
parent_feature: feature-speakers
calls_api: []
source: app/src/main/kotlin/io/github/youndie/pisar/app/ui/SpeakersView.kt
design:
  canvas: "Claude Design project fc2c88bc-3b5a-4dc2-a976-c589ef695d0b, frozen in reference/design/project/ on 2026-11-13"
  references: reference/design/references
  states:
    Empty: Speakers_Empty_InkGouacheLight
    Content: Speakers_Content_InkGouacheLight
    Naming: Speakers_Naming_InkGouacheLight
    Merge: Speakers_Merge_InkGouacheLight
    DeleteProfile: Speakers_DeleteProfile_InkGouacheLight
---

# Screen: Speakers

The people the app knows: who was in the meetings, who has a voice profile it recognises them by.

**What exists** ([B-46](../backlog/B-46-speakers-screen.md)): the list — the owner, then everyone a voice
or a turn is named after, newest first, with their voice profile, their meetings and the last one — the
placeholder when nobody is known, and a row's menu that merges two people or deletes a profile, each
behind the kit's dialog. The naming sheet opens from a turn's «назвать голос» ([B-52](../backlog/B-52-naming-sheet.md)). It plays
the first 15 s of the voice's longest turn. It keeps to the window, its lines are cut at three, its body
scrolls, and Escape skips ([B-58](../backlog/B-58-naming-sheet-long-lines-and-fragment.md)). **What is
target:** finding a person in the list; in the sheet, «Тот же голос, что и…».

## 0a. Code anchors

| What | File |
|---|---|
| The rows, the screen, the dialogs | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/SpeakersView.kt` |
| The placeholder it shares with the library | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/Placeholder.kt` |
| Merging and deleting profiles | `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt` |
| The rows and their counts | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/PeopleTest.kt` |
| A merge, in the store | `store/src/test/kotlin/io/github/youndie/pisar/store/ProfilesTest.kt` |
| The naming sheet: its page, the fragment, the window it keeps to | `app/src/main/kotlin/io/github/youndie/pisar/app/ui/NamingSheet.kt`, `app/src/test/kotlin/io/github/youndie/pisar/app/ui/NamingTest.kt` |
| Every state in the three themes | `app/src/test/kotlin/io/github/youndie/pisar/app/ui/DesignFixtures.kt` |

## 0. Entry point and visibility

- **Entry point:** «Голоса» in the sidebar; «Голоса» again, «Настройки» or a meeting leaves it.
- **Visible to:** the owner.

## 1. Screen states

- [x] **Empty:** nobody yet: «Пока никого» and what naming a voice does
- [x] **Content:** the list
- [x] **Naming:** «Кто это?» over the meeting: the voice, a fragment, three lines; the expected who never spoke, the known people nearest first, a new name
- [x] **Merge:** «Объединить голоса?» — two people become one
- [x] **DeleteProfile:** «Удалить профиль?» — the person is no longer recognised; old names stay

## 2. API integration

None: `MeetingStore.meetings`, `speakers` per meeting and `profiles`, read when the screen opens and after
an edit; `mergeProfiles` and `deleteProfile` on the IO dispatcher.

## 3. Initialisation

Read when «Голоса» is chosen.

## 4. UI elements, top to bottom

- **Header**: «Участники», «11 участников · 15 профилей голоса», the search field «Найти участника» (not
  wired yet).
- **Rows**, 64 dp: the sticker, the name, «3 профиля голоса · 24 созвона · последний сегодня»; «Нет профиля
  голоса» for someone named without a voice; «⋮» with «Это …» for each person with a profile and «Удалить
  профиль».

## 5. Navigation (summary)

```
«⋮» ──▶ «Это Денис» ──▶ Speakers_Merge ──▶ «Объединить» ──▶ one person
«⋮» ──▶ «Удалить профиль» ──▶ Speakers_DeleteProfile ──▶ «Удалить» ──▶ no profile
```

## 6. Quirks

- **A profile here counts its voices.** The store keeps one profile per person, the mean of the voices
  named after them; the design's «3 профиля голоса» is read as those three voices.
- **The owner has no profile**: the owner is the microphone, not a voice to recognise, so the row shows
  meetings only where the design shows «1 профиль голоса».
- **The dialogs' words are neutral** where the design's are not: the app does not know a name's gender or
  case, so «Все их реплики будут под одним именем» stands for «Все реплики перейдут к Денису».
