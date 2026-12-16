---
id: B-83
title: "The echo rule by words may drop the owner's answer that reuses the other side's words"
status: open
priority: P2
size: S
stage: stage-2-pipeline
epic: feature-speakers
blocked_by: []
---

# B-83 — The echo rule by words may drop the owner's answer that reuses the other side's words

Found by B-82 on B-81's demo call (`spikes/b81-follow/`, made-up dialogue, 2026-12-16). Line 5 of the
live text is the owner's 9-word answer. The other side's question ends 1.2 s before it, and their reply
starts 0.5 s after it. Together the two hold 6 of its 9 words, among them «на» and «с». That is 0.67,
past `Attribution.ECHO_SHARE` (0.6), so with a 2 s window both ways the live rule took the answer for an
echo and never gave it. After B-82 the live window ends 0.5 s past a microphone piece (research D19):
the question alone holds 4 of 9, and the line is given.

**Hypothesis, not checked:** the after-stop rule (`Attribution`, 2 s both ways) drops the same line from
the stored transcript. It decides by words *or* by the level test, and the words alone are enough here.

## What to do

- Run the after-stop pipeline on the demo recording and see whether the line is dropped.
- If it is: find what tells an answer from an echo. Candidates are the window after the piece (D19's
  reasoning holds after stop too), short function words left out of the count, and a call piece that
  starts after the microphone piece ends not counting. Measure each against B-18's echo cases, so that
  a real echo is still dropped.

## Acceptance

- The demo's line 5 is in the stored transcript, as the owner's.
- B-18's echo tests still drop their echoes.
