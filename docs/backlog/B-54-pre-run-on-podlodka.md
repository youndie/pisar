---
id: B-54
title: "Pre-run RQ3 on Podlodka: spontaneous Russian with English terms"
status: done
priority: P2
size: S
stage: stage-0-risks
blocked_by: [B-34]
---

# B-54 — Pre-run RQ3 on Podlodka: spontaneous Russian with English terms

The owner's question of 2026-11-14: can a public Russian speech set stand in for real calls while the
transcription is debugged? [B-34](B-34-pre-run-on-public-corpora.md)'s FLEURS is read speech; the owner's
calls are conversation, Russian with English terms in it. bond005/podlodka_speech is podcast
conversation in that register.

- **The decision and its reason.** Run the same three candidates through the same harness and scorer as
  B-34, so the numbers sit beside FLEURS'. The owner allowed the download (188 MB). Its card states no
  licence, so neither audio nor transcripts are committed — numbers only.
- What it is not: RQ3's verdict, nor anything for RQ4 (no speaker labels) or RQ1 (no capture).
- AC: `docs/research/rq3/pre-run/podlodka/` holds the method, the scripts' outputs and the results;
  research §1.2 says what it suggests.
- Anchors: `spikes/pre-run/podlodka.sh`, `docs/research/rq3/pre-run/podlodka/README.md`.

## Result, 2026-11-14

87 clips, 33 minutes, 4,853 words: **GigaAM 7.9 % WER, Parakeet 13.0 %, Whisper turbo 21.4 %** (12.7 % on
clips within its 30-second window). GigaAM's lead holds with English terms and digits taken out of both
sides (7.5 % against 11.9 %), so it is hearing, not spelling. B-17 started with Parakeet for both
languages; on conversational Russian that costs about five points of WER. Research §1.2, consequence 6
is amended.

- **Not done:** listening to clips against their transcripts; the card does not say they were written by
  hand, though they read so.
- The data stays in `~/.cache/pisar-research/podlodka` (188 MB of parquet, 87 WAV files).
