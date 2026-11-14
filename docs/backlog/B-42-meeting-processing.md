---
id: B-42
title: "Meeting: Processing and Failed for a meeting not yet transcribed"
status: done
priority: P2
size: M
stage: stage-5-ui
blocked_by: [B-40]
---

# B-42 — Meeting: Processing and Failed for a meeting not yet transcribed

Filed on 2026-11-14 from the design's coverage table (`reference/design/project/README.md`), one item per
screen or group of states, after the window ([B-26](B-26-window-shell.md)) and the kit's components
([B-33](B-33-toon-ui-desktop-components.md)) were in.

A stored recording before its transcript: the stages the processor reports in the meeting's place (`Processing`), and a failed processing with its reason and a retry (`Failed`). Today `ProcessingPanel` shows them above whatever screen is open; the design puts them in the meeting.

- **The decision and its reason.** Built from the kit's components and the design's assembly named
  above, read in `reference/design/project/`; a component the kit lacks is the kit's to add (research
  D14), not drawn here.
- AC: the states `Meeting_Processing`, `Meeting_Failed` are built, ticked in their screen document's section 1 and named in its
  `design:` block; each has fixtures at its sizes in the three themes; `viddikDesignParity` reads
  `MATCH` at viddik's defaults for each, or the residual is named in the item.
- Read first: `app/.../processing/Processor.kt`, `ProcessingPanel.kt`.
- Anchors: `app/`.

## Done, 2026-11-14

- **`Meeting_Processing`**: while the processor works on a recording, it stands in the meeting's place —
  the header from the recording's `meta.json` (title, day, hours, length, app; the owner and the
  expected participants), then «Обрабатываю запись» and the pipeline's three stages, each «Готово»,
  «46%» or «Ждёт» over the kit's `ToonProgress`, and the design's note.
- **`Meeting_Failed`**: «Не получилось» on the kit's empty title card with the processor's reason,
  «Повторить» (`Processor.retry`) and «Открыть лог» (the recording's `events.jsonl`, or its directory).
  The note says what this processor does — «Повторная попытка начнёт обработку заново» — not the
  design's «с этого места»: a retry starts the recording over.
- Either gives way when a meeting is chosen in the sidebar; `ProcessingPanel` keeps only the models'
  question, the download and «done» until B-48.
- `MeetingProgressTest` holds the stages and the header read from `meta.json`.

**Parity**, light / night / Bright Cel:

| | 1280 × 800 | 960 × 600 |
|---|---|---|
| Processing | 7.19 / 6.37 / 7.78 | 11.55 / 10.20 / 12.06 |
| Failed | 6.03 / 5.47 / 6.37 | 14.88 / 12.94 / 16.10 |

Not within tolerance; what is left, after three rounds:

- **At 960 × 600 the pane is shorter than what it holds.** The design centres the 250 dp card, the note
  and the buttons between the header and the foot and lets them run over the header's rule; Compose
  centres them in the same box with other heights, so everything stands lower and the rule shows. The
  same with the three stages, whose rows come out 3–4 dp shorter than the browser's.
- **The failure's note** is this processor's, two lines where the design has its own two.
- **The header** carries B-40's residual: the people drift a few dp per name, «+» is 48 dp, Bright Cel's
  text sits lower; and the «Голоса» row is missing (B-46).
- A 3 dp lift of the title inside its row made every meeting state worse, and was undone.
