# RQ8 — toon-ui and appframe on the desktop: method and results

The question and its thresholds are in [B-10](../../backlog/B-10-rq8-toon-ui-and-appframe.md). Raw
results of 2026-11-12 are in `runs/2026-11-12/`: one JSON and one log per frame run, and the title
bar in the three themes.

## The spike

`spikes/rq8-desktop/`: Compose Multiplatform 1.12.1 on Kotlin 2.4.20, with
`io.github.youndie:toon-core-desktop:0.1.0.13` and `io.github.youndie:appframe-desktop:0.3.0`.

```
cd spikes/rq8-desktop
./gradlew run --args="titlebar --out <dir>"      # the title bar, headless, three themes
./run-frames.sh                                   # nine frame runs, ~4 minutes, windows in front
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

## Not measured

* The design's own transcript turn — `ToonTranscriptTurn` is not built yet (B-33). Arm B is the kit's
  nearest, arm C an upper bound. The measurement is re-run when the component exists: it is in
  `toon-core` 0.1.0.37, and the re-run is [B-38](../../backlog/B-38-rq8-on-the-kits-transcript-turn.md).
* An external display at 120 Hz, where the budget is 8.3 ms.
