---
id: B-18
title: "The transcript's segments carry a speaker"
status: done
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

## Done, 2026-11-13

- **Speakers on segments:** `me` for the microphone; `voice-1`, `voice-2`, … for the call, numbered in
  the order they are first heard; none where no diarized turn is within a second. A call piece is split
  where the voice changes, word by word — Parakeet's tokens carry their times.
- **Diarization:** pyannote segmentation 3.0 and the WeSpeaker ResNet34-LM embedding, as the pre-run
  chose (research §1.2, consequence 7), on the call channel resampled to 16 kHz. The number of voices
  is the setup sheet's expected participants when there are any — research consequence 7, which is newer
  than this item's "not covered: expected participants", decided it; the threshold of 0.9 otherwise.
- **The echo:** Daisy's text rule (research §1.6, consequence 7; risk 4): a microphone piece is dropped
  when the call said 60 % of its words within 2 s. It is what this item does about remote voices in the
  microphone channel.
- **Profiles' raw material:** each voice keeps an embedding from up to 20 s of its longest turns, in
  `transcript.json`. Matching them to enrolled profiles is B-19; until then every voice is unnamed.
- **Measured** on the two AMI meetings, four expected (`docs/research/rq4/b18/README.md`): DER 16.4 %
  and 15.0 %; 81 % and 94 % of the call segments' time to the right speaker; every echo dropped; the
  whole pipeline at RTF 0.44–0.50, an hour in 26–30 minutes — over the brief's ten minutes if the bar
  means the whole pipeline, which is the owner's reading.
- **Found on the way:** the first resampling filter cost TS3003a four points of DER for one decibel of
  SNR; the merged filter scores it at 15.0 %, and the untouched corpus file at the pre-run's 16.0 %
  (research §1.2, consequence 8). And kotlinx.serialization drops defaults: a segment with no speaker
  had no `speaker` key until the transcript's encoder wrote defaults.
- **The manifest** gained pyannote and WeSpeaker. GitHub states no digest for either asset, so every
  package now lists the SHA-256 of each file it holds, read from B-34's downloads, and the store checks
  them after unpacking; nothing was downloaded by this item.
- 15 mutants, each killed by a named test, once the test of a given number of speakers asked for counts
  the threshold would not find.
