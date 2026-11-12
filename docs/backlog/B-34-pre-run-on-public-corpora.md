---
id: B-34
title: "Pre-run RQ3 and RQ4 on public corpora: an early warning, not a verdict"
status: open
priority: P0
size: M
stage: stage-0-risks
---

# B-34 — Pre-run RQ3 and RQ4 on public corpora: an early warning, not a verdict

Research D17 builds the product before RQ3 and RQ4 are measured on the owner's recordings. Their red
outcomes stop the project, so it is worth knowing early whether they are likely, and which model the
pipeline should start with.

- **The decision and its reason.** Run the three transcription candidates (research §1.2) through the
  pinned runtime on a public Russian corpus and a public English one, and the runtime's diarization on
  a public multi-speaker meeting corpus; score WER, DER, processing time and peak memory on the stand
  (the MacBook Air M1). The owner allowed the downloads, about 2–3 GB.
- What it is not: a verdict. The thresholds are about the owner's recordings, captured through the
  app. The result is written as a pre-run beside RQ3 and RQ4, never as their outcome.
- It chooses B-17's starting configuration: the model per language and how the language is chosen.
- Each corpus is named with its licence and the subset used; audio is not committed, the scoring
  script and the per-file results are.

- AC: `docs/research/rq3/pre-run/` and `docs/research/rq4/pre-run/` hold the method, the scorer and
  the results; research §1.2 has a paragraph saying what the pre-run suggests and what it cannot.
- Anchors: `docs/research/research-architecture.md`.
