---
id: B-18
title: "The transcript's segments carry a speaker"
status: open
priority: P1
size: L
stage: stage-2-pipeline
epic: feature-speakers
blocked_by: [B-17]
---

# B-18 — The transcript's segments carry a speaker

Seed. Its shape is RQ4's result, including what is done about remote voices in the microphone
channel.

- **The decision and its reason.** The microphone channel is the owner; the call channel is
  diarized into voices; a voice is matched to an enrolled profile or stays unnamed with a stable id.
  The three words stay apart: a participant is a named person, a voice is a cluster in one meeting,
  a voice profile carries across meetings.
- Not covered: the naming UI; expected participants.

- AC: stage 2's exit — a recorded call becomes a transcript with speakers.
- Anchors: `pipeline/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.
