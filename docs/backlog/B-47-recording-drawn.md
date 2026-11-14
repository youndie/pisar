---
id: B-47
title: "Recording drawn to the design: the panel"
status: done
priority: P2
size: L
stage: stage-5-ui
blocked_by: []
---

# B-47 — Recording drawn to the design: the panel

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

The seven states the app has with plain controls, drawn as the design draws them: the setup sheet as a two-column sheet over the window under a scrim (`PisarRecordSetup`), its participants field (`PisarParticipantsField`), and the recording panel with the kit's level meters (`PisarRecordingView`). The goldens B-27 holds move to the design's drawing; parity is measured at both sizes.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Recording_Setup`, `Recording_SetupNoSource`, `Recording_Starting`, `Recording_StartFailed`, `Recording_Recording`, `Recording_Silent`, `Recording_Stopping` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `docs/screens/screen-recording.md`.
- Anchors: `app/`.

## Split, 2026-11-14

The setup sheet's four states — `Setup`, `SetupNoSource`, `Starting`, `StartFailed` — are a sheet over
the window with a scrim, two columns and the participants' field: [B-53](B-53-setup-sheet.md). This item
keeps the panel's three.

## Done, 2026-11-14

- **The panel** (`PisarRecordingView`), the content while a recording runs: the state and «Остановить ·
  ⌘⇧R», the timer at 64 (44 under 600 dp, 38 when silent), the title, edited where it stands with its
  Cyrillic in the kit's face, «Zoom · идёт звонок · начато в 18:10», the kit's two level meters, the
  people expected as the kit's chips and a field where a comma ends a name (`ParticipantsField`), and the
  line on what happens after. `Stopping` is the same panel with «Сохраняю запись» and the button busy.
- **Found on the way and fixed:** the companion names an application's source `app:<bundle id>`, which
  the library's, the meeting's and the pinned recording's «Zoom» did not read — they would have shown the
  id. `sourceName` drops the prefix.
- The start time reads a wall clock a fixture stops (`LocalWallClock`), as the timer does.
- `RecordingScreenTest` (7) still types the title and the names and reads both meters through the new
  panel; every golden is re-recorded.

**Parity**, light / night / Bright Cel:

| | 1280 × 800 | 960 × 600 |
|---|---|---|
| Recording | 5.84 / 5.30 / 5.62 | 8.24 / 7.51 / 7.70 |
| Silent | 11.03 / 9.86 / 13.68 | 16.15 / 14.76 / 19.49 |
| Stopping | 8.36 / 5.00 `MATCH` / 8.56 | 12.66 / 6.95 / 12.79 |

What is left:

- **Silent's banner** is the design's `sheet` filled with `warn`; the kit's panel is paper only (the same
  gap as B-51), so the warning stands as a line with its icon, and «Проверить разрешения» is not there.
- **The microphone's name** is not in the capture, so its meter has no source where the design writes
  «MacBook Pro».
- **Stopping**'s spinner is captured at 500 ms of the clock; Bright Cel's text and 960 × 600's tighter
  spacing carry the rest.
