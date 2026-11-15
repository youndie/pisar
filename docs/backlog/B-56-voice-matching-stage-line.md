---
id: B-56
title: "The processing panel's voice-matching line says what happens now that profiles exist"
status: open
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
