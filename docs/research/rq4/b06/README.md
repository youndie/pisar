# B-06 — why a two-hour podcast came out as one voice, 2026-11-14

The first real long recording: a YouTube podcast played on this Mac and recorded through the app,
6,986 s. The owner's account of it: two people, a host and a guest, until a second video starts at
5,213 s with one speaker of its own and short clips of others. The recording is not committed; these
are its numbers, in `runs/2026-11-14/`.

## Method

1. **The excerpt** (the first 360 s, marked by hand: the host 3.4–69.8 s and 321.3–322.7 s, the
   guest's spans from 160.7 s) through sherpa-onnx's diarizer at several clustering thresholds, with
   WeSpeaker ResNet34-LM and NeMo TitaNet small — `VoiceSeparationStudyTest`, gated by environment
   variables. `excerpt-sweep.txt`, `excerpt-sweep-clusters.txt`.
2. **The whole call, voices unmerged**, through the real pipeline (`./gradlew :pipeline:transcribe
   -Pmerge=0`): WeSpeaker at 0.4 and TitaNet at 0.6, the thresholds the excerpt chose, clusters under
   10 s folded into the nearest voice. `whole-call-*-unmerged.json` (timings, voices and turns, no text).
3. **The merge, offline**: each run's voices compared by their own embeddings (each from 20 s of the
   voice's longest turns, as the pipeline stores them) and merged by complete linkage. `voices.py` and
   `merges.py` read a `transcript.json`; `voice-distances-*.txt` and `merge-ladder-*.txt` are their output.
4. **The whole call again**, TitaNet with the merge built in (`Attribution.mergeVoices`, 0.5).
   `whole-call-titanet-merged.json`.

## Results

| Run | Voices | What they are |
|---|---|---|
| WeSpeaker, threshold 0.9, the pre-run's | 3 | One voice holds 5,094 s of the first 80 minutes, host and guest together |
| Excerpt, WeSpeaker 0.4 | 6, 2 of them 10 s or more | Host's main cluster 98 % of his time, guest's 100 % |
| Excerpt, TitaNet small 0.6 | 7, 2 of 10 s or more | 96 % and 100 %, in 45 s against WeSpeaker's 101 s |
| Whole call, WeSpeaker 0.4, unmerged | 21 | Each person split into clusters that alternate mid-sentence |
| Whole call, TitaNet 0.6, unmerged | 21 | The same; no voice on both sides of the cut |
| Whole call, TitaNet 0.6, merged at 0.5 | 6 | The podcast in two: the host 1,664 s, the guest 3,503 s, both in every ten minutes of it; the excerpt's host 100 % on one, its guest 100 % on the other. The second video in four (1,395, 253, 34 and 18 s), none of them in the podcast |

The merge ladders. **TitaNet:** every merge inside one person at a cosine distance of 0.37 or less; the
next merge at 0.63, inside the second video (its speaker and a 287 s group that may be its clips); host
and guest at 0.75. **WeSpeaker:** within a person up to 0.27, host and guest at 0.40. So TitaNet leaves
a gap of 0.26 where WeSpeaker left 0.13, and the merge distance of 0.5 sits 0.13 from either side.

| | Transcription | Diarization | Whole run |
|---|---|---|---|
| WeSpeaker | 1,583 s | 2,920 s | 4,504 s |
| TitaNet small, unmerged | 1,251 s | 1,037 s | 2,288 s |
| TitaNet small, merged | 881 s | 992 s | 1,873 s |

Transcription is the same work in all three; its spread, 881–1,583 s, is the Mac's other load.

## What it does not show

- One call, two people, one recording chain. The margin is a measurement of this call only.
- A cluster that holds both people cannot be split by the merge. Under WeSpeaker one did (voice-5, 230 s,
  the host's questions and the guest's answers); under TitaNet not checked.
- Under WeSpeaker the host's main cluster and the guest's met at a cosine similarity of 0.74–0.76; on
  AMI different speakers met at 0.53 at most, and B-19 names a voice from a profile at 0.6. Profiles
  are now TitaNet embeddings; B-19's 0.6 has not been measured on them.
