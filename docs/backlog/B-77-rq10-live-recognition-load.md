---
id: B-77
title: "RQ10: Parakeet keeps up with a call while it runs, on the testers' Mac, without hurting the call"
status: done
priority: P1
size: M
stage: stage-8-live
---

# B-77 — RQ10: Parakeet keeps up with a call while it runs, on the testers' Mac, without hurting the call

The owner reopened the live transcript on 2026-12-15 (research §3, the owner's answers). The work is
cheap where it is the pipeline's: each channel is already cut into pieces by level and recognized
piece by piece (`SpeechRegions.kt`, `Recognizer.kt`), so a live transcript recognizes a piece as soon
as it closes instead of after stop. What nobody has measured is the cost of that **during** the call.
Today the models are loaded after stop and released after processing, because they take memory
(`docs/services/app.md` §8; 1.9 GB peak with all three). Live recognition keeps Parakeet (487 MB int8)
loaded for the whole call, on the same CPU Zoom is using. On a fanless MacBook Air M1 that can make
the call stutter, or throttle the machine.

- **The question.** Can the recognizer keep up while the app records a real call, on the research
  stand (MacBook Air M1, 16 GB, research §3), without anyone on the call noticing?
- **Method.** First a spike, `spikes/rq10-live/`, kept out of the product. It tails the `call.wav` and
  `mic.wav` that the app is writing, closes pieces with the same level cut, and recognizes each piece
  with the same Parakeet. For each piece it logs the close time, the time its text is ready and the
  queue length; for the process it logs CPU and RSS every second. Run it beside the app on three
  calls of at least 30 minutes on the stand. One call is without headphones, so both channels carry
  speech. Log `powermetrics` (thermal pressure, CPU frequency) for the same window. After each call,
  ask the other side whether the owner's audio or video stuttered. Repeat one call with the spike
  off, as the control. A second arm runs on the Windows 11 host, where transcription speed has never
  been measured.
- **Proposed thresholds, the owner confirms them before the first run.**
  - **Green:** text ready at most 3 s after a piece closes at the 95th percentile; the queue drains
    within every call; the spike's mean CPU at most one core and RSS at most 1.5 GB; no stutter the
    other side notices; no thermal pressure above "nominal" that the control call does not also show.
  - **Red:** the queue grows over the call (the recognizer falls behind), or the other side notices
    stutter that the control call does not have. Red does not stop the project: the live transcript
    is then dropped, or limited to machines that pass.
  - **Amber**, anything between them, is the owner's call.
- **Also to report.** Whether the text of a piece recognized live equals the text that the
  after-stop pipeline produces for the same audio. It should, being the same model on the same
  samples. If it does, B-78 can keep the live text and skip recognizing it again after stop, which
  saves about 8 minutes per hour of call.
- Rejected: a streaming ASR model (a streaming zipformer or similar). It would put two different
  models' transcripts on one meeting. Its Russian quality is unmeasured here, and RQ3 chose Parakeet.
- Rejected: cloud recognition, as interview assistants do. It breaks D5.
- Time box: two working days, not counting the calls themselves.

- AC: `docs/research/rq10/` holds the method, the spike's logs per call and the control, and the
  summary table; no call audio or transcript text is committed.
- AC: research is amended with the verdict, and the owner's answer «live transcript: no» is replaced
  by a decision (D18) or kept with the measurement that refused it.
- Anchors: `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/SpeechRegions.kt`,
  `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/Recognizer.kt`, `spikes/rq10-live/`,
  `docs/research/rq10/`.

## Iteration 1, 2026-12-16

- The spike is built: `spikes/rq10-live/` (`tail`, `replay`, `run.sh`, `compare.py`). The live cut is
  the product's level cut with its floor taken over the last two minutes, because a live reader does not
  have the whole call.
- Two stand runs on the research stand, on 36 minutes of synthetic Russian speech made by `say`
  ([docs/research/rq10/](../research/rq10/README.md)). This is not a call.
  - The positive control at 50× real time falls behind as it must: the queue reaches 175 pieces and
    the lag reaches a minute. The harness can tell a recognizer that does not keep up.
  - At real time: lag after a piece closes p95 0.65 s; from the end of speech to text p95 1.27 s;
    the queue is at most 2; mean CPU 0.2 of a core (bursts of about 4 cores for a few hundred ms
    per piece); spike RSS at most 1,454 MB; no thermal or performance warning from `pmset`.
  - On the call channel the live text equals the after-stop text, word for word. The microphone
    differs only by the 14 pieces the after-stop echo rule dropped.
- Stopped by what only the owner can supply: the threshold confirmation, and the calls.

## Question for the owner

The stand says the recognizer keeps up with a wide margin. What RQ10 asks, whether a real call
notices, still needs:

1. **The thresholds.** Confirm the proposed ones above, or change them. They are frozen at the first
   call.
2. **The calls.** Three calls of at least 30 minutes, one of them without headphones, with
   `spikes/rq10-live/run.sh call <name>` started right after pisar starts recording. Plus one
   control call with the spike off. After each, ask the other side whether anything stuttered.
3. **The Windows arm.** Run it on the Windows 11 host, or drop it from this item.

Until then B-78…B-80 stay blocked. The alternative is to take the stand result as enough for B-78
(build behind a setting that is off by default) and measure the calls in the product instead of the
spike. That is also the owner's call.

## The owner's answer, 2026-12-16

The stand is enough. The live transcript is built behind a setting that is off by default, and the
calls are measured in the product, from logs the live layer keeps per recording: research D18. The
thresholds above stay as written and are read against those logs. The Windows arm goes with them.
