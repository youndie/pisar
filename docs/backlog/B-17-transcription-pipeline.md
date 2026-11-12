---
id: B-17
title: "A recorded call becomes a transcript"
status: open
priority: P1
size: L
stage: stage-2-pipeline
epic: feature-transcribe
---

# B-17 — A recorded call becomes a transcript

Seed. Its shape is RQ3's result: which model or models, how a language is chosen, how a long call is
cut.

- **The decision and its reason.** `pipeline` wraps the Java API of the runtime jar (research §1.2,
  consequence 1) and reports progress in the three stages the design draws in `Meeting_Processing`.
- Models are downloaded from a manifest with a size and a checksum per file; that is the app's only
  network traffic (D5).
- Not covered: speakers (B-18).

- AC: a recording of B-14 becomes segments with start and end times, within RQ3's speed threshold on
  the same Mac.
- Anchors: `pipeline/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.
