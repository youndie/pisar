---
id: B-22
title: "Audio is deletable per meeting, and old audio expires"
status: open
priority: P2
size: S
stage: stage-3-store-search
epic: feature-retention
blocked_by: [B-20]
---

# B-22 — Audio is deletable per meeting, and old audio expires

Seed. The default is to keep raw audio, deletable per meeting (open question in B-01).

- **The decision and its reason.** Deleting a meeting removes its audio, its segments and its index
  entries in one transaction; deleting only the audio leaves the transcript (`Meeting_AudioDeleted`).
- AC: after a deletion nothing of the meeting is left in the data directory or in a search result.
- Anchors: `store/`.
