# RQ3 pre-run on Podlodka: spontaneous Russian with English terms

[B-54](../../../../backlog/B-54-pre-run-on-podlodka.md). **An early warning, not RQ3's verdict**, like
the FLEURS pre-run beside it ([../README.md](../README.md)): podcast speech recorded on the hosts'
microphones, not the owner's calls captured through the app.

## Data

[bond005/podlodka_speech](https://huggingface.co/datasets/bond005/podlodka_speech), the files as of its
last commit (2024-04-05): 87 clips of the Russian tech podcast «Подлодка», 6–59 s each, 1,981 s in all,
4,853 reference words, from 9 episodes on observability, learning programming languages, organisations, chess, drug making and
more. The `train` split (67) and `validation` (20) are used; `test` is the same file as `validation`
(SHA-256 `53ebea8e…`). The audio is 16 kHz mono PCM, used as it is.

- **The card states no licence** and does not say how the transcripts were made. They read as written by
  hand — fillers kept («вот» 66 times, «ну» 40), English terms in Latin script, a comma misplaced in the
  first line — but nobody listened to the clips against them. Neither the audio nor the transcripts are
  committed: the per-clip files here hold numbers only.
- **What it has that FLEURS does not:** conversation, not reading; Russian with English terms in it —
  128 Latin-script words in the references (observability, Datadog, one-on-one, performance…) — and
  numbers mostly spelled out (21 words with a digit).
- **What it does not have:** speakers. No labels, no timestamps inside a clip, so nothing here for RQ4.

## Run

The same harness, models and scorer as the FLEURS pre-run (sherpa-onnx `v2.0.1`, four threads, greedy;
`spikes/pre-run/score.py`'s normalisation):

```
python3 -I spikes/pre-run/podlodka.py ~/.cache/pisar-research/podlodka   # pyarrow and ffmpeg
spikes/pre-run/podlodka.sh
```

The stand is the owner's MacBook Air M1, 16 GB, macOS 27.0.1. **It was not quiet**: other sessions were
building, the load average 5.5 to 17 during the runs, so the speeds are upper bounds.

## Results, 2026-11-14

| Model | WER | ≤ 30 s clips | > 30 s clips | Without Latin and digit words | Latin words kept | RTF | 60 min takes | Peak memory |
|---|---|---|---|---|---|---|---|---|
| Parakeet TDT v3 | 13.0 % | 13.3 % | 12.5 % | 11.9 % | 58 of 128 | 0.067 | 4.0 min | 1.70 GB |
| **GigaAM v3** | **7.9 %** | 8.2 % | 7.5 % | **7.5 %** | 0 of 128 | 0.048 | 2.9 min | 0.67 GB |
| Whisper turbo | 21.4 % | 12.7 % | 36.4 % | 20.7 % | 52 of 128 | 0.565 | 34 min | 2.29 GB |

Per clip (length, words, errors, Latin and digit words kept) in `<model>-ru.clips.jsonl`; totals in
`.wer.json`, timings in `.summary.json`, memory in `.time.txt`.

**How to read it.**

- **On conversational Russian GigaAM leads Parakeet by five points**, and not by spelling: with every
  Latin and digit word taken out of both sides it is still 7.5 % against 11.9 %. On FLEURS' read speech
  the two were level (7.0 % and 6.9 %). GigaAM writes every English term in Cyrillic («дейта дог»,
  «обзервабилити») and every number in words; Parakeet keeps some terms in Latin and writes digits.
- **Whisper's long clips are cut, not misheard.** On clips over 30 s it returns about half the words
  (71 of 141 on the longest): the runtime's Whisper decodes one 30-second window. On the short clips it
  scores 12.7 %, between the other two. It stays out on speed either way.
- **The speed bar holds** for Parakeet and GigaAM with room, on a loaded Mac.
- **Not settled here:** the owner's microphones, Zoom's codec, the call and the microphone mixed, the
  owner's own spelling of terms. RQ3 is still B-05's.
