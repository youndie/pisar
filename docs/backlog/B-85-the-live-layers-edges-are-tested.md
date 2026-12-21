---
id: B-85
title: "The live layer's edges are tested: the echo window, a line held for the call, the regions' first frame"
status: open
priority: P3
size: S
stage: stage-2-pipeline
blocked_by: []
---

# B-85 — The live layer's edges are tested: the echo window, a line held for the call, the regions' first frame

Mutation testing came to `:pipeline` with the kaputt rollout (youndie/kaputt#5). The first run replayed three
fixes on their own lines: B-61's tar on Windows (`f1ffd2c`), #38 (`049aa32`) and #39 (`181f158`). It ran on the
Mac, on kaputt `0.1.0.9`, with `-Pmutation.since=f1ffd2c~1` and the whole module's tests. Of the 391 mutants on
the range's lines, 108 sit on lines those three commits wrote (by `git blame`). 61 were killed and 47 survived.
B-61's 7 were all killed.

Holes — a test to write for each:

- **The echo window's edges, 12 mutants.** They sit in `Attribution.kt:55` (recorded calls) and
  `LiveLines.kt:61-62` (live). No test places a call word at the window's ends: 2.0 s before a microphone piece
  starts, and 0.5 s after it ends. Every mutant of both bounds survives: `2.0` → `1.0`/`3.0`, `0.5` → `-0.5`,
  `+` → `-`, `>=` → `>`, `<=` → `<`. A hand check removed #39's whole point, `m.end + 0.5` → `m.end - 0.5`, and
  `AttributionTest`, `LiveLinesTest` and `TranscriptionPipelineTest` stayed green. Each test should put a call
  word just inside and just outside each edge, on both paths.
- **A line held for the call, `LiveLines.kt:43`.** `callDone <= after` → `<` survives. Nothing tests the call
  being done exactly at a microphone piece's end plus 0.5 s.
- **The regions' first frame, `LiveRegions.done` (`:40-41`).** Speech starting at frame 0 (`first >= 0` →
  `> 0`, `0` → `±1`) is untested. So is a channel with fewer than `PAD` frames (`maxOf(0, …)` → `maxOf(±1, …)`).
  With `-1` the layer would report a negative progress.
- **Progress while frames wait, `writeProgress`, `LiveTranscription.kt:318`.** `waiting` replaced with `0`
  survives: progress would not advance while anything is pending, and no test reads progress mid-call.
  `LiveTranscriptionTest` reads the last one.
- **The file's format, `LiveProgress` (`:67-68`, `:74`).** Neither field's default, nor `ignoreUnknownKeys`, is
  read by any test. The defaults apply when a field is missing; `ignoreUnknownKeys` applies when a newer layer
  wrote one more. The app reads this file (`RecordingsInProgress`), so the test belongs where the file is read.

Not holes, each named:

- **`LiveProgress.microphone` is written and read by no one.** The app reads `call` only. This covers the
  microphone's clock shift in `done()` (`:319-320`: `0.0` → `±1.0`, and both `channel == Channel.Call`
  negations) and the `0.0` of a channel not yet started (`:317`, `-1.0`). Either the field goes, or it gets a
  reader and a test.
- **`settled`'s default `callDone = 0.0` (`LiveLines.kt:35`).** `-1.0` is equivalent, because `after` is never
  below 0. `1.0` differs only for a microphone piece that ends in the first half second of a call.
- **The temporary file's name (`:325`).** `".next"` → `""` writes the file in place, and `"live-done.json"` →
  `""` names the temporary file `.next`. The first loses the write's atomicity, which no test can see without
  a reader racing the writer. The second changes nothing a reader sees.
- **The retry for a refused move on Windows (`:329`, `:340`, 11 mutants).** It never runs on macOS or Linux,
  where `Files.move` over an open file succeeds. A test needs a `Files.move` that can be made to fail, or a
  Windows runner.

AC: the replay above leaves no survivor on the three fixes' lines except the ones named here. Each hole's
mutant, applied by hand, turns its new test red.
