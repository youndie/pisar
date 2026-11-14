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

- **2026-11-14 — the first real two-hour recording (a YouTube podcast, host and guest, played on this
  Mac).** Diarization split it by time, not by voice: voice-1 holds 5094 s of the first 80 minutes, host
  and guest together, voice-3 the last 35 minutes; 190 turns in 116 minutes; a profile named on an earlier
  recording then put «Ведущий» on voice-3. On a six-minute excerpt (the first 360 s, both voices in it from
  70 s on), WeSpeaker ResNet34-LM with fast clustering gave one voice at threshold 0.9 and 0.7 (343 s
  against 2 s), one voice still with the count forced to 2, and three voices at 0.5 (110 / 216 / 18 s)
  with some changes where the text has them (81 s, 114–122 s). So the embedding hardly tells the two
  apart on this audio, and the threshold the pre-run tuned on one AMI meeting does not carry over (as
  research §1.2 consequence 7 warned). Next, the owner's to choose: a hand-marked reference for the
  excerpt and a comparison of embeddings (3D-Speaker CAM++/ERes2Net beside WeSpeaker) and thresholds.
- **2026-11-14, the same day — the comparison** (`docs/research/rq4/b06/README.md`). On the hand-marked
  excerpt WeSpeaker at threshold 0.4 separated host and guest (98 % and 100 % of each on one cluster),
  and TitaNet small at 0.6 did the same (96 % and 100 %) in 45 s against 101 s; both left crumbs of a
  second or two, and forcing two clusters gave one place to a crumb. On the whole call either threshold
  split each person further, 21 voices. Each cluster's own embedding (20 s of its longest turns) puts
  them back: with TitaNet every merge within a person came at a cosine distance of 0.37 or less and host
  and guest at 0.75 (WeSpeaker: 0.27 and 0.40). **The owner chose TitaNet**; the pipeline now diarizes
  with it at 0.6, folds the crumbs, merges the clusters by complete linkage at 0.5, and never passes the
  participants' count. The whole call through it: six voices, the podcast in two (the host 1,664 s,
  the guest 3,503 s, alternating through every ten minutes; the excerpt's host and guest each 100 % on
  their own), the second video in four of its own; 31 minutes for two hours instead of 75. Open: whether 0.5
  holds on another call; B-19's profile threshold of 0.6, measured on WeSpeaker, now applied to TitaNet.
