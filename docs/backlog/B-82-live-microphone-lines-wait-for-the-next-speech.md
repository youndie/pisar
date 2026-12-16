---
id: B-82
title: "A live microphone line waits for the owner's next speech, and every line behind it waits too"
status: done
priority: P1
size: M
stage: stage-8-live
blocked_by: []
---

# B-82 — A live microphone line waits for the owner's next speech, and every line behind it waits too

Found by B-81's demo call (`spikes/b81-follow/`, 2026-12-16): a 5.5-minute made-up dialogue, spoken by
`say`, replayed in real time through the product's live layer and MCP server. Recognition kept up: a piece
was recognized about 0.2 s after it closed (`live-log.jsonl`). The lines could be read over MCP much later:

| Line | From the end of its speech to readable over MCP |
|---|---|
| the owner's (microphone), 20 lines | median 13.3 s |
| the other side's (call), 22 lines | median 6.7 s |
| both, around a 40 s pause | 50–54 s |

The cause is `LiveLines.settled` (B-79):

- **A microphone piece settles only once a later piece starts 2 s past its end** (`Attribution.ECHO_WINDOW_SECONDS`).
  In a dialogue the reply starts within a second, so that is not it: the owner's line waits for the
  owner's next line, or for whoever speaks after a pause.
- **The lines are handed out as a prefix**, so the cursor is one index. Every call line written after an
  unsettled microphone line waits with it.

The rule exists so that a microphone line is never given before the call's words that may make it an echo.
What it needs to know is that the call channel can no longer write a piece reaching into the echo window.
`live.jsonl` alone cannot say that: a call piece is written when it closes, up to 25 s after it starts.

## What to do

- The live layer records how far each channel is done: the time before which no piece can still be written
  (the read position, or the start of the region still open, and nothing queued). For example, a line per
  second in a small file next to `live.jsonl`.
- `LiveLines.settled` settles a microphone piece once the call channel is done past its end plus the echo
  window, instead of waiting for a later piece.
- Whether call lines may pass an unsettled microphone line is a choice that changes the cursor (`since`
  as one index). Measure first whether it is still needed once the first change is in.

## Acceptance

- On B-81's demo call (`spikes/b81-follow/run.sh`), the median from the end of the speech to readable over
  MCP is under 3 s on both channels, and no line waits through a pause.
- The echo rule still drops an echo: `LiveLinesTest`'s echo case, and a microphone piece whose echo arrives
  on the call channel after it, are held until the call is done past the window.
- The screen (B-80) reads the same lines and needs no change of its own.

## Findings (2026-12-16)

Measured on B-81's demo call, the same audio, the server only (`lag.py`, results in
[docs/research/b81-follow/b82/](../research/b81-follow/b82/)): from a piece's end to when it could first
be read over MCP.

| Run | The owner, median / p95 / max | The other side, median / p95 / max |
|---|---|---|
| before (B-81's run) | 13.1 / 54.1 / 54.1 s | 6.5 / 20.6 / 50.4 s |
| the call's progress, 2 s window | 6.7 / 8.6 / 8.6 s | 0.77 / 0.87 / 0.92 s |
| the call's progress, 0.5 s window | 0.83 / 0.94 / 8.5 s | 0.76 / 0.87 / 0.88 s |

- **Progress.** The live layer writes `live-done.json` (`LiveProgress`). For each channel it holds the
  seconds before which no piece can still be written: the open region's start, or what was read less
  the padding, and never past a region closed but not yet written. A microphone line settles once the
  call is done past it. This alone took the other side's lines under 1 s and ended the waits through a
  pause.
- **The window.** With 2 s, the owner's line still waited for the whole of the other side's reply,
  because a reply starts within 2 s. The owner chose to narrow the live window to 0.5 s past a
  microphone piece (research D19). The one line left over (8.5 s) is a reply that started 0.39 s after
  the owner stopped.
- **Call lines passing an unsettled microphone line** are not needed. The other side's lines wait at most
  0.9 s, so the cursor stays one index.
- **An echo the 2 s window made up.** With 2 s, the owner's line 5 was dropped as an echo. The question
  before it and the reply after it hold 6 of its 9 words. With 0.5 s it is given. The after-stop rule may
  drop it too: [B-83](B-83-echo-words-rule-drops-an-answer-in-a-dialogue.md).
- **Held by tests:** `LiveLinesTest`, five cases: the settle point, a later microphone line settling
  nothing, an echo written after its microphone piece held and then dropped, and the other side
  repeating the owner's words not being an echo. `LiveTranscriptionTest`: the progress file never runs
  ahead of a piece still to be written, and ends at the recording's end. `RecordingsInProgressTest`: the
  app reads the progress. Seven mutants, each killed by its test.
- **Not checked:** a real call. On a real call there is echo, and the channels are not clean.
