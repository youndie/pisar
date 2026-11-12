---
id: B-19
title: "A named voice is recognised in the next meeting"
status: open
priority: P2
size: M
stage: stage-2-pipeline
epic: feature-speakers
blocked_by: [B-18]
---

# B-19 — A named voice is recognised in the next meeting

Seed. Naming a voice creates a voice profile; a later meeting names that voice by itself, and the
user can undo it per person (`Meeting_AutoNamed`).

- **The decision and its reason.** Profiles are embeddings kept in the store, deletable, never
  leaving the machine (D5).
- Not covered: merging two profiles by hand.

- AC: a voice named in one meeting is named automatically in the next, at RQ4's rate.
- Anchors: `pipeline/`, `store/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.
