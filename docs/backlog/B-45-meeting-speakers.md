---
id: B-45
title: "Meeting: AddParticipant and ReassignTurn"
status: done
priority: P2
size: L
stage: stage-5-ui
blocked_by: [B-40]
---

# B-45 — Meeting: AddParticipant and ReassignTurn

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

What the design does with voices in a meeting: a voice named by its profile and marked so (`AutoNamed`); voices without a name with a way to name them (`UnnamedSpeakers`), the naming sheet with a fragment to hear, candidates and merge (`Speakers_Naming`); adding an expected participant from the header (`AddParticipant`); moving one turn to another speaker (`ReassignTurn`). Each change goes to the store and, for a name, to a voice profile.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_AutoNamed`, `Meeting_UnnamedSpeakers`, `Meeting_AddParticipant`, `Meeting_ReassignTurn`, `Speakers_Naming` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/features/feature-speakers.md`; the store's `profiles`.
- Anchors: `app/`.

## Split, 2026-11-14

The item held five states that need three different things. It keeps the two the kit can draw now;
`Meeting_AutoNamed` and `Meeting_UnnamedSpeakers` are [B-51](B-51-meeting-voice-banners.md) — their banner is
a panel filled with `chipSelected`, which the kit's `ToonPanel` cannot be — and `Speakers_Naming` is
[B-52](B-52-naming-sheet.md), a sheet of its own.

## Done, 2026-11-14

- **The store** (`MeetingStore`): `addParticipant` adds an expected participant after the others, once;
  `reassign` gives the segments of a turn to a speaker of that name, or to a new speaker with no voice —
  the way an expected participant who never spoke is one — and leaves the voice's profile as it was
  (`EditTest`).
- **`Meeting_AddParticipant`**: «+» in the header opens a paper card under it with the kit's text field,
  «Добавить участника», and the kit's menu of the known people the text matches, then «Новый участник
  «…»»; choosing adds the name and reads the meeting again.
- **`Meeting_ReassignTurn`**: the turn's own menu has «Reassign turn»; it opens the kit's menu of the
  header's people but the owner, and «Новый участник», which opens the add card. The menu lies over the
  turns after it without moving them.

**Parity**, light / night / Bright Cel:

| | 1280 × 800 | 960 × 600 |
|---|---|---|
| AddParticipant | 6.29 / 5.86 / 7.63 | 7.50 / 6.95 / 8.29 |
| ReassignTurn | 12.88 / 7.13 / 13.78 | 15.69 / 8.06 / 16.11 |

Not within tolerance. What is left:

- **The turn whose menu is open** lies on its plate with its three actions shown in the design; the kit's
  `ToonTranscriptTurn` shows that only on its own hover or its own menu, and a consumer cannot ask for it,
  so that region is red. The light themes read twice the night one for this state; the cause is not read.
- **The add card**'s height and the menu's place under the field are the design's numbers read off the
  reference, not its `PisarParticipantsField`; «+» is the kit's 48 dp button.
- `Meeting_Content`'s residual: the «Голоса» row, the people's drift, Bright Cel's text.
- **Not exercised:** no test opens the card or the menu; the app was not launched with this build.
