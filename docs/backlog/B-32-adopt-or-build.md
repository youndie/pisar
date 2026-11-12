---
id: B-32
title: "The owner decides: adopt Daisy, fork it, or build pisar"
status: done
priority: P0
size: XS
stage: stage-0-risks
blocked_by: [B-09]
---

# B-32 — The owner decides: adopt Daisy, fork it, or build pisar

RQ7's flag is raised. `ca33u/daisy-app` (Apache-2.0, Swift, active on 2026-11-12) meets all four
must-haves of the brief: no bot, local transcription and diarization including Russian, names across
meetings, MCP over HTTP. The kill criteria say what follows: **pause before any code; the owner
decides between adopting and building.** Research §1.6 has the evidence and what Daisy does that
pisar's decisions do not.

This item blocks every item that writes code or builds toward the product, B-28's design export
included. The owner's own questions (B-01, B-29) go on.

## The question

What the owner chooses between, as far as the research can see it:

- **Adopt.** Use Daisy and stop pisar. The cost: its summaries, cloud options, opt-in usage counts and
  acting MCP tools are there, off by default. Its interface is not toon-ui.
- **Fork.** Apache-2.0 allows it. The cost: an all-Swift app, which D2 rejected; D8 rejected forking.
  What a fork would remove (summaries, cloud providers, Sentry, Sparkle, acting tools) is a
  measurement of its own, not done.
- **Build, as planned.** pisar's reasons stand where they differ from Daisy: Kotlin/JVM and toon-ui
  (D2, D6), no LLM at all (D3), no network but model downloads (D5), read-only MCP. Daisy becomes the
  reference implementation for the companion, and RQ1–RQ4 stay as they are.
- **Measure first.** Run Daisy against RQ3 and RQ4 on the owner's recordings before deciding. Its
  numbers would say whether the bar is reachable in this kind of app, whichever path is taken. It
  needs B-01's thresholds and RQ1's recordings, so it delays the decision by those.

The research takes no side. It records that the brief's own rule triggered.

- AC: the owner's answer is written into research D8 with the date and the reason, and this item is
  `done`.
- AC: if the answer is build, the `blocked_by: [B-32]` lines are removed from B-02, B-03, B-07, B-10
  and B-28; if it is anything else, the items it makes pointless are `dropped` with this item named.
- Anchors: `docs/research/research-architecture.md`.

## Answer, 2026-11-12

**Build, with Daisy as a reference arm** (research D8). Daisy is run on the same recordings in RQ3
and RQ4 ([B-05](B-05-rq3-transcription-quality.md), [B-06](B-06-rq4-diarization-and-names.md)), so
pisar's numbers are read beside a shipping tool's. The pause is lifted: the `blocked_by: [B-32]`
lines are gone from B-02, B-03, B-07, B-10 and B-28.
