---
id: B-46
title: "Speakers: the people pisar knows by voice"
status: done
priority: P2
size: M
stage: stage-5-ui
blocked_by: []
---

# B-46 — Speakers: the people pisar knows by voice

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The «Голоса» row of the sidebar and its screen (`PisarSpeakersView`): nobody yet (`Empty`), the list with each person's sticker, name, voice profiles and meetings (`Content`), merging two voices (`Merge`) and deleting a profile (`DeleteProfile`) behind the kit's dialog.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Speakers_Empty`, `Speakers_Content`, `Speakers_Merge`, `Speakers_DeleteProfile` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: a new `docs/screens/screen-speakers.md`; the store's `profiles`.
- Anchors: `app/`.

## Done, 2026-11-14

- **«Голоса»** in the sidebar, before «Настройки», opens the people screen; the row was missing from every
  window until now, and every golden moved with it.
- **The list** (`SpeakersView`): the owner first, then everyone a voice or a turn is named after, newest
  first; «3 профиля голоса · 24 созвона · последний сегодня», «Нет профиля голоса» for someone named
  without a voice (`PeopleTest`). **The placeholder** «Пока никого» when nobody is known, the one
  `Library_Empty` draws, now shared (`Placeholder.kt`).
- **A row's «⋮»** opens the kit's menu: «Это …» for each other person with a profile, and «Удалить
  профиль». Each asks first in the kit's `ToonDialog` over the window; merging is a new store operation,
  `mergeProfiles` (`ProfilesTest`), deleting is `deleteProfile`.
- Not covered: finding a person (the field is drawn, not wired); the naming sheet (B-52).

**Parity**, light / night / Bright Cel at 1280 × 800: Empty 2.14 / 2.02 / 2.41 `MATCH`; Content 5.04 /
4.40 `MATCH` / 5.69; Merge 3.85 `MATCH` / 3.21 `MATCH` / 8.17; DeleteProfile 3.98 / 3.32 / 4.77 all
`MATCH`. Across the window, with «Голоса» in the sidebar, 29 of the 90 library, meeting and people
states now match. What is left here: the owner's row shows no profile (the owner is the microphone);
the dialog's words are neutral where the design's name a case; Bright Cel's text sits lower; «⋮» is the
kit's 48 dp button.
