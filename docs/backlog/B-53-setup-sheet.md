---
id: B-53
title: "Recording's setup sheet drawn to the design: Setup, SetupNoSource, Starting, StartFailed"
status: done
priority: P2
size: L
stage: stage-5-ui
blocked_by: [B-47]
---

# B-53 — Recording's setup sheet drawn to the design

Split from [B-47](B-47-recording-drawn.md) on 2026-11-14. `PisarRecordSetup` over the window under a scrim:
«Новая запись» and «Enter — начать · Esc — закрыть»; the source as the kit's radio group and the
microphone with its live meter on the left; the title and the participants' field (`ParticipantsField`,
B-47) on the right; «Отмена» and «Записать» (busy while starting); a start that failed says why and opens
the system's settings. Today these four states are plain controls in the content.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Recording_Setup`, `Recording_SetupNoSource`, `Recording_Starting`,
  `Recording_StartFailed` are drawn as the design draws them, over the meeting the window shows; each has
  fixtures at both sizes in the three themes; `viddikDesignParity` reads `MATCH` at viddik's defaults for
  each, or the residual is named in the item.
- Read first: `docs/screens/screen-recording.md`; `PisarRecordSetup`, `PisarParticipantsField`.
- Anchors: `app/`.

## Done — 2026-11-14

- `SetupSheet` (`app/.../ui/SetupSheet.kt`) draws the four states as one sheet: the kit's panel, radio
  group, level meter, text field, buttons and menu, and `ParticipantsField`. The window lays it over
  everything with the naming sheet's scrim and place (`NamingOver`), over the meeting or the empty
  library; `RecordingScreen` does the same in its pane for the tests and the fixtures. The start and the
  refusal keep what the sheet was filled with, since their states do not carry it.
- Departures, each written into screen-recording: the microphone is chosen from a menu under the meter (the
  design draws the meter alone, and B-35's choice had to stay); a refusal's line is the design's only
  when the companion names a permission; «Открыть настройки» opens the privacy pane by URL, not observed.
- Parity at viddik's defaults, 24 fixtures (two sizes, three themes, over the Russian meeting): 1280 x 800
  2.9–5.0 %, `MATCH` but `SetupNoSource` in Bright Cel at 5.04 %; 960 x 600 3.4–6.3 %, 6 of 12 `MATCH`. The rest is text — the display face of
  «Новая запись» set 2–5 dp lower in Compose, Bright Cel most — and the library under the scrim.
- Tests: `RecordingScreenTest` 7/7 through the new sheet (the microphone through the menu's actions);
  `:app:test` 123/123, `viddikVerify` green.
