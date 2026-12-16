---
id: B-83
title: "The echo rule by words may drop the owner's answer that reuses the other side's words"
status: done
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

## Findings (2026-12-16)

- **The hypothesis held.** The after-stop pipeline (`:pipeline:transcribe`) on the demo recording
  dropped one microphone piece as an echo, and that piece was line 5. The owner had 20 lines of 21.
- **The fix is the window after the piece**, D19's reasoning applied after stop. `Attribution.ECHO_AFTER_SECONDS`
  is 0.5 s, and `LiveLines.AFTER_SECONDS` is the same constant, so the live and after-stop rules agree
  by words. The other candidates were not needed: function words are still counted, and a call piece
  that starts before the microphone piece ends still counts.
- **Measured.** Each run went through the after-stop pipeline, with a flag for the window used only for
  this measurement:

  | Recording | 2 s after | 0.5 s after |
  |---|---|---|
  | B-81's demo call (made-up dialogue) | 1 dropped, the owner's line 5 | 0 dropped, 21 of 21 lines kept |
  | B-03's podcast, 6,986 s through the speakers, owner silent | 821 dropped, 0 kept | 821 dropped, 0 kept |

  The podcast's `.opus` channels were decoded to WAV with ffmpeg for the run. The recording stays on the
  machine; only these counts are committed. The counts are words and level together; the words rule
  alone was not counted. The AMI recordings (B-18) were not on this machine. There the microphone is the
  call's own audio at the same moment, so the window after the piece does not reach them.
- **Held by tests:** `AttributionTest.the owner's answer made of the question's words and the reply's is
  kept`. The two mutants, the constant back at 2 s and the filter on the 2 s window, are each killed.
  Setting the constant back to 2 s also fails three `LiveLinesTest` cases.
- **Not checked:** a real call where the owner speaks over the loudspeakers. Research risk 4's hypothesis
  about the owner's voice and the level test is still open (B-03).
