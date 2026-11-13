---
id: B-38
title: "RQ8 re-run on the kit's own transcript turn: 1,500 turns still scroll"
status: done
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

## Done, 2026-11-14: green

Arm T added to `spikes/rq8-desktop/` — 1,500 `ToonTranscriptTurn`s, a named voice, an unnamed one or
"me" by speaker — and the spike moved to toon-core 0.1.0.37; A–C ran again beside it, D first and last.
Twelve runs, raw JSON and logs in `docs/research/rq8/runs/2026-11-14/`, the table in
[rq8/README.md](../research/rq8/README.md).

- **The new arm's frame work at p95**: 3.32 ms light, 3.34 night, 2.20 Bright Cel, against B-10's
  threshold of 16.7 ms; 60 FPS by Skiko's count once each run settled. **Green.**
- **The control** read 25.6 ms and 37–39 FPS, first and last, as on 2026-11-12.
- **The stand was loaded** (load average 19.6–24.2: two other sessions were starting builds), which
  the old arms show — B light 1.48 ms against 1.15 on 2026-11-12 — so T's figures are an upper bound.
  The verdict does not depend on them: the margin is fivefold.
- The research's RQ8 table carries the row; the README's "Not measured" no longer lists the turn.
