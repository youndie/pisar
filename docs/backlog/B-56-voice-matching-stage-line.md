---
id: B-56
title: "The processing panel's voice-matching line says what happens now that profiles exist"
status: done
priority: P3
size: S
stage: stage-5-ui
---

# B-56 — The processing panel's voice-matching line says what happens now that profiles exist

Found while tidying the documentation, 2026-11-15. The processing panel lists three stages, and the third,
`PipelineStage.VoiceMatching`, always reads «Сопоставление с известными голосами — появится с профилями
голосов». That was true before voice profiles existed. Since [B-19](B-19-voice-profiles.md) a meeting's
voices are matched against the profiles by the store, on import. The pipeline never reports the stage, so
the line never moves.

- AC: the line no longer promises a feature that exists. Either it follows the import (waiting, then done),
  or the stage leaves the panel and the enum. Which one is the owner's call: the design's `Meeting_Processing`
  draws three stages.
- AC: `ProcessingPanelTest` holds the new line, and the goldens of `Meeting_Processing` are re-recorded and
  looked at.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/ui/ProcessingPanel.kt`,
  `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/PipelineStage.kt`,
  `app/src/test/kotlin/io/github/youndie/pisar/app/ui/ProcessingPanelTest.kt`.

## Done, 2026-12-01

- **The choice.** The line follows the import, and the design's three stages stay. Leaving the stage
  out would have been a departure from `Meeting_Processing`, which is the owner's to make; following
  the import needs no departure.
- **The processor** reports `Working(VoiceMatching, 0.0)` right before `store.import`, which matches the
  meeting's voices against the profiles. Then it reports `Done`. The panel's line has lost its special
  case and reads like the other two («ждёт», a percentage, «готово»). `stagesAt` had none to lose.
- **Held by:**
  - `ProcessorTest.the voices are matched while the store imports the meeting, and the panel is told so`.
    The test holds the store's monitor, so the import waits, and sees the stage before the meeting
    exists.
  - `ProcessingPanelTest` holds the new line.
- **Mutation:** without the report, the processor test fails at its deadline.
- **Goldens:** no fixture draws the stale line. `viddikVerify` is green with no golden re-recorded,
  against this item's AC, which expected `Meeting_Processing` to be re-recorded.
- **Also:** `PipelineStage`'s KDoc and `docs/services/pipeline.md` say who reports the stage.

