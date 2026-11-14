---
id: B-53
title: "Recording's setup sheet drawn to the design: Setup, SetupNoSource, Starting, StartFailed"
status: open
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
