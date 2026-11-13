# B-17's speed check: the pipeline on a recording shaped like B-14's

[B-17](../../../backlog/B-17-transcription-pipeline.md)'s acceptance: a recording of B-14 becomes
segments with start and end times, within RQ3's speed threshold on the same Mac. **Not RQ3's verdict**
— RQ3 is the owner's calls and their references (B-05); this is the pipeline as built, timed on public
meetings, with no word error rate.

## The recordings

Two AMI meetings of the pre-run ([B-34](../../../backlog/B-34-pre-run-on-public-corpora.md),
`docs/research/rq4/pre-run/README.md` names the files), each turned into the directory the recorder
writes:

| File | Made with | Why |
|---|---|---|
| `call.wav` | `afconvert -f WAVE -d LEI16@48000 -c 2` of the meeting's headset mix | the tap's format on this Mac: 48 kHz stereo, 16-bit |
| `mic.wav` | `afconvert -f WAVE -d LEI16@48000 -c 1` of the same mix | the worst case for speed: no headphones, so the microphone hears the whole call and both channels are full of speech |
| `end.json` | both channels' first host times equal | the channels start together |

The audio is not committed; the two commands remake it from the cache B-34 downloaded.

## The run

```
./gradlew :pipeline:transcribe -Precording=<directory> -Pmodels=<models>
```

For the memory figure the same main class ran in its own JVM under `/usr/bin/time -l`, since the Gradle
task forks a JVM the timer does not see. The stand is the owner's MacBook Air M1, 16 GB, macOS 27.0.1;
JDK 25.0.4.1; sherpa-onnx 2.0.1 with four threads; the pipeline as B-17 merged it; nothing else
measured beside it.

## Results, 2026-11-13

| Meeting | Call length | Speech cut out, both channels | Wall time | RTF | An hour would take | Peak memory | Segments |
|---|---|---|---|---|---|---|---|
| ES2004a | 1,049 s | 1,615 s | 157 s | **0.150** | 9.0 min | 1.60 GB | 344 |
| TS3003a | 1,506 s | 1,374 s | 159 s | **0.106** | 6.4 min | 1.39 GB | 632 |

Raw lines in `runs/2026-11-13/`: the main's own summary (`<meeting>.json`) and the timer's report
(`<meeting>.time.txt`). Model loading, 1.8–2.0 s, is in the wall time.

**How to read it.**

- **Both are inside the bar of 0.167** — a 60-minute call in at most 10 minutes — and ES2004a, at 0.150,
  only just. It is the worst case twice over: the microphone carries the whole call, and the mix is
  noisy enough that the level cut keeps 77 % of each channel as speech, against 46 % on TS3003a.
- **With headphones the microphone holds the owner alone**, so the speech to transcribe is about the
  call's length once, not twice; that halves the ES2004a figure. Not measured: there is no such
  recording to time until the owner makes one (B-03).
- **Diarization is not in these numbers**, and need not be: the 10-minute bar is transcription's
  alone (the owner, 2026-11-13; research §1.2, consequence 7). The pre-run measured diarization at
  RTF 0.30–0.43, and B-18 the whole pipeline at 26–30 minutes an hour; those are reported, not scored.
- **The runtime resamples each piece itself** — 48 kHz to the model's 16 kHz — and says so on stderr
  once per piece (392 and 664 times here). That cost is inside the wall time.
