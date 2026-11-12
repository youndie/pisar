# RQ3 pre-run on FLEURS: method

[B-34](../../../backlog/B-34-pre-run-on-public-corpora.md). **An early warning, not RQ3's verdict:**
RQ3's thresholds are about the owner's recordings captured through the app, with Russian and English
mixed in one call; FLEURS is read speech, one language per utterance, recorded on other microphones.

## Data

[google/fleurs](https://huggingface.co/datasets/google/fleurs) at `70bb2e8`, CC-BY-4.0: the `dev`
split of `ru_ru` and `en_us`, the first 100 recordings of each in the order of `dev.tsv` (one row per
recording). The reference is the dataset's normalised transcription. Audio is not committed.

## Models and runtime

sherpa-onnx `v2.0.1` through its Java API (`sherpa-onnx-jvm-2.0.1.jar` and the `osx-aarch64` native
jar), four threads, greedy search. The packages of the `asr-models` release (research §1.2):

| Model | Package | Files used |
|---|---|---|
| Parakeet TDT 0.6B v3 | `sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8` | int8 encoder, decoder, joiner |
| GigaAM v3 (RNN-T) | `sherpa-onnx-nemo-transducer-giga-am-v3-russian-2025-12-16` | int8 encoder; float decoder and joiner (no int8 in the package) |
| Whisper large-v3-turbo | `sherpa-onnx-whisper-turbo` | int8 encoder and decoder, language set per run |

GigaAM is run on Russian only: it is a Russian model (research §1.2).

## Measures

- **WER** by `spikes/pre-run/score.py`: both sides lower-cased, ё as е, punctuation removed; numbers
  are not spelled out, the same for every model.
- **Speed**: wall time of the decode alone over the audio's duration (RTF). The brief's bar — a
  60-minute call in at most 10 minutes — is an RTF of 0.167. Model loading is reported apart.
- **Peak memory**: the process's maximum resident set size from `/usr/bin/time -l`.

The stand is the owner's MacBook Air M1, 16 GB, macOS 27.0.1, with nothing else measured beside it.

```
cd spikes/pre-run && ./gradlew installDist && ./run.sh      # LIMIT=100 by default
```

## Results, 2026-11-12

| Run | WER | Words | RTF | 60 min of audio takes | Peak memory | Load |
|---|---|---|---|---|---|---|
| Parakeet, Russian | 6.9 % | 1,658 | 0.064 | 3.9 min | 1.20 GB | 2.4 s |
| GigaAM, Russian | 7.0 % | 1,658 | 0.039 | 2.3 min | 0.52 GB | 0.7 s |
| Whisper turbo, Russian | 4.8 % | 1,658 | 0.632 | 38 min | 1.97 GB | 1.9 s |
| Parakeet, English | 8.8 % | 1,973 | 0.084 | 5.1 min | 1.33 GB | 2.2 s |
| Whisper turbo, English | 5.5 % | 1,973 | 0.804 | 48 min | 2.26 GB | 1.7 s |

Per-utterance output is in `<model>-<lang>.jsonl`, the scores in `.wer.json`, the timings in
`.summary.json` and `.time.txt`.

**How to read it.**

- **Part of Whisper's lead is the reference's spelling, not hearing.** FLEURS writes numbers as digits
  and some foreign names in Latin script ("21 к 20", "all black"). Whisper does the same; GigaAM spells
  every number out (0 of 100 outputs hold a digit, against 18 for Whisper and 9 for Parakeet) and
  writes names in Cyrillic ("оллблэк"). The normalisation does not reconcile these, so GigaAM and
  Parakeet lose words Whisper keeps. On the owner's calls the reference is written by the owner, and
  this choice — digits or words, Latin or Cyrillic for an English term — has to be made once, before
  RQ3 is scored.
- **Whisper turbo fails the speed bar on this Mac** by a factor of four to five: RTF 0.63–0.80 against
  0.167. Unless a faster runtime path is found, it is out on speed whatever its WER.
- **Parakeet and GigaAM are well inside both bars** on read speech: about 7 % on Russian, a 60-minute
  call in 2–5 minutes, under 1.4 GB.

**What it suggests for B-17**, not a decision RQ3 has made: start with **Parakeet v3** for both
languages — one model, no language router, the only candidate that is both multilingual and fast —
with GigaAM kept as the Russian alternative RQ3 compares it against. The case neither corpus holds is
the owner's: Russian speech with English terms in it. In the one such phrase FLEURS has, Parakeet wrote the
English name in Cyrillic ("Олл Блэк"); whether it does so for "deploy" or "pull request" is RQ3's to see.
