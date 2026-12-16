# RQ10 — live recognition during a call ([B-77](../../backlog/B-77-rq10-live-recognition-load.md))

**Status, 2026-12-16: closed on the stand (research D18).** On the research stand, recognizing each
piece as it closes costs a fifth of one core on average and keeps the text about a second behind the
speech. The owner took that as enough. The live transcript is built behind a setting that is off by
default, and the calls are measured in the product from the logs the live layer keeps (B-78).

## Method

`spikes/rq10-live/` is a separate build and not product code.
- `tail` reads the `call.wav` and `mic.wav` that a recording is writing, the way the app's `WavWriter`
  lays them out: a 44-byte header that claims no data, then samples.
- It cuts each channel with the product's level cut, made live. A piece closes after 0.6 s of quiet, or
  is cut at its quietest frame past 15 s once it reaches 25 s. The threshold uses the product's numbers
  (×4 the tenth percentile, at least −50 dBFS), but over the last two minutes instead of the whole call,
  which a live reader does not have.
- One worker recognizes each piece with Parakeet TDT 0.6B v3 int8 through sherpa-onnx 2.0.1, using 4
  threads as `ParakeetRecognizer` does.
- `replay` writes a WAV pair into a recording directory as the app would, paced at a chosen speed.

Each run logs into its own directory here:

| File | What it holds |
|---|---|
| `pieces.jsonl` | One line per piece: channel, start, length, when it closed, wait and decode time, `lag_ms` (text ready − piece closed), `since_speech_ms` (text ready − the last loud frame read), the queue at close, the number of characters. No text. |
| `metrics.jsonl` | Once a second: the process's CPU (100 = one core), RSS, queue length, audio waiting. |
| `therm.log` | `pmset -g therm` every 10 s. `powermetrics` needs root and was not used. |
| `summary.json` | The run's percentiles and maxima. |

The stand is the research stand: MacBook Air M1 (MacBookAir10,1), 16 GB, fanless.

The source audio is synthetic, made by macOS `say` with the voice Milena, in Russian.
- The call channel has the install note's paragraphs repeated, with 1.5 s pauses: 36 minutes, about
  2,000 s of speech.
- The microphone has single sentences with 9 s pauses: 22 minutes.
- That is denser speech than a call, so a heavier load.
- No real call's audio was used, and none of it is committed.

## Runs

| Run | Speed | Pieces | Lag after close, p50 / p95 / max | Speech end to text, p95 | Queue max | Drained after end | CPU mean / max | RSS max |
|---|---|---|---|---|---|---|---|---|
| [control-50x](control-50x/summary.json) | 50× | 309 | 32.7 / 63.5 / 67.0 s | 63.5 s | 175 | 66.8 s | 437 % / 475 % | 1,754 MB |
| [stand-1x](stand-1x/summary.json) | 1× | 309 | 0.23 / 0.65 / 0.89 s | 1.27 s | 2 | 0.14 s | 19.6 % / 394 % | 1,454 MB |

- **The control can fail.** At 50 times real time the recognizer falls behind, as it must. The queue
  grows to 175 pieces, and the text arrives a minute late. The harness shows a recognizer that cannot
  keep up.
- **In real time it keeps up with room to spare.** Decoding takes 0.037 of the speech's length (90.8 s
  for 2,436 s of speech on both channels). The CPU sits near zero between pieces and rises to about four
  cores for a few hundred milliseconds per piece: median 1.4 %, p95 130 %. `pmset` recorded no thermal or
  performance warning in the whole run.
- **RSS is the spike's whole JVM:** the model, the JVM with its default heap, and the buffers. Within the
  app, the model would be added to an already running JVM. What that adds is B-78's to measure.

## Live text against the after-stop pipeline

The stand-1x recording was also run through `./gradlew :pipeline:transcribe`, and the live text was
compared to it with `compare.py`, which prints numbers only:

| Channel | Words, after stop | Words, live | Edits |
|---|---|---|---|
| call | 3,734 | 3,734 | 0 |
| microphone | 926 | 1,108 | 182 |

- **On the call channel the live text is the after-stop text, word for word.** Same model, same samples,
  and here the same pieces. The live floor matched the whole-call floor because the synthetic audio's
  silence is digital. On a real call, with a noise floor that moves, the pieces may differ at their
  edges. That has to be checked on the calls.
- **On the microphone the difference is the echo rule, not recognition.** The pipeline dropped 14
  microphone pieces as echo (`echo_dropped: 14`), because the synthetic microphone reads the same text as
  the call. The 182 edits are all insertions, those pieces' words. A live layer has to apply the same
  text rule (B-78).
- Consequence for B-78: the live text can be kept, and the after-stop run can skip recognition, which
  saves 93 s on this recording. The precondition is that the calls confirm that the pieces match.

## What is left, in the product (D18)

1. B-77's thresholds, read against the live layer's per-recording logs.
2. Three calls of at least 30 minutes with the setting on (or `spikes/rq10-live/run.sh call <name>`
   beside a recording). One of them without headphones. One control call with the spike off. After
   each call, ask the other side whether anything stuttered.
3. The Windows arm, on the Windows 11 host.
