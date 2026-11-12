---
id: B-20
title: "The store: meetings, segments, speakers, voice profiles, audio files"
status: open
priority: P1
size: M
stage: stage-3-store-search
epic: feature-library-and-search
---

# B-20 — The store: meetings, segments, speakers, voice profiles, audio files

Seed. One SQLite file owns everything but the audio, with the driver RQ9 chose.

- **The decision and its reason.** Every segment carries the meeting id, start and end time, the
  speaker id, the speaker's name or `unnamed`, and the text: attribution is the product, and the MCP
  contract returns exactly this.
- Not covered: search (B-21); retention (B-22).

- AC: a processed meeting survives a restart and reads back segment for segment.
- Anchors: `store/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.
