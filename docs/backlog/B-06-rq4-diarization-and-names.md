---
id: B-06
title: "RQ4: the transcript says who spoke, by name"
status: question
priority: P0
size: L
stage: stage-0-risks
blocked_by: [B-01, B-03]
---

# B-06 — RQ4: the transcript says who spoke, by name

Attribution is the product: an agent asked "who decided" needs a name on the segment. Decision D9
gives three sources of names; diarization on the call channel is what they are attached to.

- **Method.** Four meetings of three to six speakers, hand-labelled. Diarization error rate on the
  call channel, the share of words attributed to the right named person, and recognition of an
  enrolled voice in a later meeting. Run once with headphones and once with loudspeakers, where
  remote voices leak into the microphone channel.
- **Green.** DER at most 15 % with headphones; at least 90 % of words attributed to the right person;
  an enrolled voice recognised in at least 9 of 10 later meetings.
- **Red.** DER above 30 %, or the loudspeaker case duplicates remote speech into the owner's channel
  with no working suppression.
- **Fallback before the kill.** The active speaker read from the call app's UI through
  Accessibility. If that also fails: stop, or re-scope to an unnamed transcript only on the owner's
  explicit decision.
- **Daisy as a reference arm** (research D8). The same four meetings through Daisy, scored the same
  way, its text-level echo suppression included in the loudspeaker run (research §1.6,
  consequence 7).
- The loudspeaker run is not optional: research risk 4 is the case where the transcript says the
  owner said everything.
- Time box: two working days, not counting the labelling.
- Not covered: the naming UI; merging voices by hand.

- AC: `docs/research/rq4/` holds the method, the labels' format, the scoring and the raw logs for
  both runs.
- AC: research is amended: D9 stands, or names the source that carried the result; risk 4 gains its
  measured mitigation or its refutation.
- Anchors: `pipeline/`, `docs/research/rq4/`.

## Answer, 2026-11-12

**Build to the end (research D17):** B-18 and B-19 are built now on the runtime's diarization and
speaker embedding; this measurement needs the owner's meetings and is made in use. A pre-run on a
public meeting corpus is B-34.
