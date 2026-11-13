# RQ8 — toon-ui and appframe on the desktop: method and results

The question and its thresholds are in [B-10](../../backlog/B-10-rq8-toon-ui-and-appframe.md). Raw
results of 2026-11-12 are in `runs/2026-11-12/`: one JSON and one log per frame run, and the title
bar in the three themes. The re-run on the kit's own transcript turn
([B-38](../../backlog/B-38-rq8-on-the-kits-transcript-turn.md)) is in `runs/2026-11-14/`.

## The spike

`spikes/rq8-desktop/`: Compose Multiplatform 1.12.1 on Kotlin 2.4.20, with
`io.github.youndie:toon-core-desktop` — 0.1.0.13 on 2026-11-12, 0.1.0.37 since 2026-11-14 — and
`io.github.youndie:appframe-desktop:0.3.0`.

```
cd spikes/rq8-desktop
./gradlew run --args="titlebar --out <dir>"      # the title bar, headless, three themes
./run-frames.sh                                   # twelve frame runs, ~6 minutes, windows in front
```

**The title bar.** appframe's `TitleBar`, rendered with `ImageComposeScene` — no window, no
permission — inside toon-ui's theme. appframe takes its colours and title type from `MaterialTheme`
only, so a `MaterialTheme` built from toon-ui's tokens carries them; two `ToonIconButton`s sit in its
`actions` slot.

**The frames.** A 1280 × 800 window holding a `LazyColumn` of 1,500 turns on the theme's stage,
scrolled by 30 px every frame for 20 s after a warm-up. Per frame it records the interval between
frame callbacks, and the time from the frame's start to the end of its drawing — taken by a 1 dp canvas
drawn last and invalidated every frame. Skiko's own frame counter runs beside it
(`-Dskiko.fps.enabled=true`) as a second witness.

| Arm | Every turn is |
|---|---|
| A | the speaker's name, the time and the text: no drawn shape — the floor |
| B | a 32 dp `ToonIcon` drawn in ink as the speaker's sticker, the name, the time, the text — the nearest the kit gets to the design's turn |
| C | a full `ToonListItem` row (ink sticker, plank rule) as the header, then the text — heavier than the design |
| D | A, plus 25 ms of busy work in every frame — the positive control |
| T | the kit's `ToonTranscriptTurn`, the design's turn: sticker, name, time and the text, a named voice, an unnamed one or "me" (since 2026-11-14) |

D runs first and last. The text is 16/25.6 sp at most 640 dp wide, Russian and English, one to four
sentences a turn.

## Results, 2026-11-12, MacBook Air M1, macOS 27.0.1, built-in display at 60 Hz

| Run | Frames in 20 s | Interval p50 / p95 / max, ms | Work p50 / p95 / max, ms | Skiko FPS |
|---|---|---|---|---|
| D light (first) | 761 | 26.1 / 27.9 / 30.6 | 25.2 / 25.6 / 28.5 | 38 |
| A light | 1202 | 16.7 / 18.7 / 18.8 | 0.51 / 1.16 / 8.7 | 60 |
| B light | 1202 | 16.7 / 18.7 / 18.8 | 0.51 / 1.15 / 4.1 | 60 |
| C light | 1202 | 16.7 / 18.6 / 18.8 | 0.52 / 1.92 / 10.3 | 60 |
| B night | 1202 | 16.7 / 18.6 / 18.8 | 0.49 / 1.11 / 3.7 | 60 |
| C night | 1200 | 16.7 / 18.6 / 52.4 | 0.48 / 1.94 / 16.0 | 60 |
| B cel | 1201 | 16.7 / 18.7 / 26.6 | 0.35 / 0.86 / 7.7 | 60 |
| C cel | 1201 | 16.7 / 18.6 / 23.9 | 0.35 / 1.37 / 17.4 | 60 |
| D light (last) | 758 | 26.2 / 28.1 / 35.5 | 25.3 / 25.6 / 28.1 | 38 |

**How the threshold is read.** "The 95th-percentile frame" is read as the frame's work: start of the
frame to the end of its drawing. The interval cannot carry the threshold on this display: its p95 is
18.7 ms on arm A, which draws no shape at all, while every arm delivers 60 frames a second — the
interval's p95 is the jitter of the frame clock, the ruler's own floor, not the transcript's cost. The
control shows the work figure moves: 25 ms of added work reads as 25.6 ms and 38 FPS.

**What the work figure does not hold.** It ends where the last canvas is recorded; rasterisation on the
GPU is not in it. The frame count and Skiko's 60 FPS say the GPU kept up at this speed, and only at
this speed: 30 px a frame, about 1,800 px/s, not a fling.

## Results, 2026-11-14: the kit's own transcript turn, toon-core 0.1.0.37

The same Mac and display, the same ruler; arm T added, A–C run again beside it on the new build.

| Run | Frames in 20 s | Interval p50 / p95 / max, ms | Work p50 / p95 / max, ms | Skiko FPS, per 5 s |
|---|---|---|---|---|
| D light (first) | 756 | 26.3 / 28.1 / 29.9 | 25.3 / 25.6 / 28.1 | 37 37 38 38 |
| A light | 1193 | 16.7 / 17.6 / 84.7 | 0.36 / 0.97 / 23.0 | 42 59 60 60 |
| B light | 1164 | 16.7 / 21.3 / 136.8 | 0.59 / 1.48 / 52.7 | 52 56 57 60 |
| C light | 1190 | 16.7 / 17.6 / 74.0 | 0.46 / 1.78 / 15.6 | 43 60 60 60 |
| **T light** | 1194 | 16.7 / 17.7 / 58.7 | 0.66 / **3.32** / 31.3 | 41 59 60 60 |
| B night | 1192 | 16.7 / 17.6 / 77.5 | 0.32 / 0.73 / 5.5 | 52 58 60 60 |
| C night | 1201 | 16.7 / 17.6 / 26.1 | 0.40 / 1.31 / 11.5 | 53 60 60 60 |
| **T night** | 1180 | 16.7 / 20.3 / 76.7 | 0.68 / **3.34** / 43.1 | 32 58 59 59 |
| B cel | 1200 | 16.7 / 18.3 / 31.3 | 0.38 / 1.00 / 3.8 | 48 60 60 60 |
| C cel | 1189 | 16.7 / 18.3 / 55.2 | 0.48 / 1.94 / 29.0 | 24 59 59 60 |
| **T cel** | 1201 | 16.7 / 17.7 / 28.4 | 0.44 / **2.20** / 24.7 | 47 60 60 60 |
| D light (last) | 760 | 26.1 / 28.0 / 33.3 | 25.3 / 25.6 / 32.3 | 37 38 38 39 |

**The stand was not quiet.** Two other sessions on this Mac were starting their builds while it ran:
the load average read 19.6–24.2 just after. It shows in the first five seconds of most runs (Skiko's
FPS in the 20s–50s, intervals to 137 ms) and in the old arms' work, higher than on 2026-11-12 (B light
1.48 ms against 1.15). The control read the same 25.6 ms as then, so the ruler held; the figures for
T are an upper bound, not a floor.

**What it says.** The design's turn costs two to three times the kit's nearest stand-in — 2.2–3.3 ms of
frame work at p95 against B's 0.7–1.5 — and still sits at a fifth of B-10's threshold, 16.7 ms, in all
three themes, at 60 FPS once the runs settle. Green, by the same reading as B-10.

## Not measured

* An external display at 120 Hz, where the budget is 8.3 ms. T's 3.3 ms would fit it too, with a margin
  this stand does not measure.
* A quiet stand for T: the figures above were taken under load, and a quiet re-run would lower them.
