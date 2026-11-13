---
id: B-38
title: "RQ8 re-run on the kit's own transcript turn: 1,500 turns still scroll"
status: open
priority: P3
size: S
stage: stage-5-ui
blocked_by: [B-33]
---

# B-38 — RQ8 re-run on the kit's own transcript turn: 1,500 turns still scroll

[B-10](B-10-rq8-toon-ui-and-appframe.md) measured the scroll of 1,500 turns before the design's
transcript turn existed: arm B was the kit's nearest component, arm C an upper bound, and
[rq8/README.md](../research/rq8/README.md) lists the design's own turn as not measured, to be re-run
when it exists. `ToonTranscriptTurn` is in `toon-core` 0.1.0.37 ([B-33](B-33-toon-ui-desktop-components.md)).

- **The decision and its reason.** The same spike, the same ruler and the same thresholds as B-10 (frozen
  with B-01), with one more arm: 1,500 `ToonTranscriptTurn`s. The old arms are run again on the new build
  beside it, so a change in the kit between `0.1.0.13` and `0.1.0.37` is not read as the new arm's cost.
- AC: the new arm's frame-work p95 and frame count against B-10's thresholds, green, amber or red, with the
  raw logs under `docs/research/rq8/`; the research's RQ8 entry and the README's "Not measured" amended
  at the place they say it.
- Anchors: `spikes/rq8-desktop/`, `docs/research/rq8/README.md`.
