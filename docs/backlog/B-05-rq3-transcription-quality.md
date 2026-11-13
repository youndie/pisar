---
id: B-05
title: "RQ3: transcription quality and speed on the owner's recordings"
status: question
priority: P0
size: L
stage: stage-0-risks
blocked_by: [B-01, B-03]
---

# B-05 — RQ3: transcription quality and speed on the owner's recordings

Three candidates have converted packages for one runtime (research §1.2): Parakeet TDT 0.6B v3 as
`int8`, GigaAM v3, Whisper large-v3-turbo. Their cards disagree with each other and say nothing
about the converted files or about calls that mix Russian with English terms.

- **Method.** Six 10-minute recordings taken through RQ1's capture path and hand-corrected: Russian
  with English terms, English, mixed. Word error rate per model and language, processing time and
  peak memory on the Mac named in B-01. Runtime: sherpa-onnx `v2.0.1` through its Java API.
- **Green.** One configuration, possibly a model per language, with WER at most 12 % for Russian and
  10 % for English, and a 60-minute call processed in at most 10 minutes.
- **Red.** The best Russian WER is above 20 %. Red stops the project: cloud transcription breaks D5.
- **What the write-up has to say besides the numbers.** If the answer is a model per language, how
  the language is chosen for a meeting or a segment (consequence 3). How a long call is cut
  (consequence 4).
- **Daisy as a reference arm** (research D8). The same six recordings through Daisy's own
  transcription, scored the same way. It is not a candidate: its number says whether the
  thresholds are reachable on this kind of app and this Mac, beside pisar's.
- Rejected: taking the WER from the cards. Lead L6 already records a measurement that did not
  reproduce the card's gap.
- Time box: two working days, not counting the hand-correction of the references.
- Not covered: diarization (B-06); the production pipeline (B-17).

- AC: `docs/research/rq3/` holds the method, the scoring script, the per-file results and the raw
  logs; the reference transcripts are committed only if the owner says the calls may be.
- AC: research §1.2 is amended with the measured table and the chosen configuration, or with the
  refutation.
- Anchors: `pipeline/`, `docs/research/rq3/`.

## Answers, 2026-11-12

- **References are drafted by a model and corrected by the owner** — any model, the owner's choice.
  The drafting model is named beside the result, because a reference corrected from one model's
  output leans toward that model's WER.
- **Build to the end (research D17):** B-17 takes the transcription models now on the evidence of §1.2
  and B-34; this measurement is made on the owner's recordings when they exist.

## Answer, 2026-11-13

- **The speed bar is transcription's alone.** "A 60-minute call processed in at most 10 minutes" is
  the time to transcribe both channels, model loading reported apart; diarization and the rest of the
  pipeline are timed and reported beside it, not scored against it. On the AMI meetings that is 6.4–9.0
  minutes an hour for transcription (B-17) against 26–30 for the whole pipeline (B-18).
