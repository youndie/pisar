# B-81 — following a call by polling or by waiting ([B-81](../../backlog/B-81-wait-for-lines-after-a-real-call.md))

**Status, 2026-12-16: decided on a demo call.** An agent that waits with `wait_for_lines` makes a tenth of
the calls, costs a tenth, and gets each line sooner than one that polls `get_live_transcript`. Both
tools stay. `get_live_transcript`'s description points an agent that follows a call to `wait_for_lines`.

## Method

The owner asked for a demo recording instead of a real call: «на какой-нибудь дэмо записи».

- **The call.** [`spikes/b81-follow/dialogue.txt`](../../../spikes/b81-follow/dialogue.txt) is a made-up
  5.5-minute planning call, 46 lines in Russian, with pauses of 15, 25 and 40 s. `make-audio.py` speaks it
  with macOS `say` (voice Milena; 175 words a minute for the other side, 150 for the owner) into
  `call.wav` and `mic.wav`, mono 16 kHz, on one timeline. While one side speaks, the other channel is
  silent, as on a call with headphones. No audio is committed. It is made again from the text.
- **The product path.** `./gradlew :app:demoCall`
  ([`DemoCall.kt`](../../../app/src/test/kotlin/io/github/youndie/pisar/app/demo/DemoCall.kt)) replays the
  pair into a recording directory in 20 ms frames, paced by the clock. Beside it run the product's
  `LiveTranscription` with Parakeet, `RecordingsInProgress`, and `PisarMcpServer` on loopback with a
  token. It logs each tool called, and when each line could first be read over MCP (`visible.jsonl`,
  looked at every 50 ms). At the end it writes `end.json` as the recorder does and serves 90 s more.
- **The agents.** [`run.sh`](../../../spikes/b81-follow/run.sh) starts two `claude -p` (Claude Code
  headless, model Sonnet) at once on the same call, with only the pisar MCP server and no built-in tools.
  Each gets the same prompt: follow the meeting from `since=-1`, write one line per new batch, and when it
  is no longer recording, read once more and summarize. One may call only `get_live_transcript`, the other
  only `wait_for_lines` (`timeout_seconds` 20). Each event of their `stream-json` is stamped with the clock.
- **Read back.** [`analyze.py`](../../../spikes/b81-follow/analyze.py) pairs each tool call with its
  answer. It counts the calls that returned no lines while the call was recording. A line's lag is from
  when it could first be read over MCP to when the agent got it. The tokens and cost are the CLI's own
  `result` event. The committed logs hold times, indexes and counts, no text.

The stand is the research stand of RQ10: MacBook Air M1, 16 GB.

## Result — [demo-1](demo-1/summary.json)

| | Polling `get_live_transcript` | Waiting `wait_for_lines` |
|---|---|---|
| Calls during the 332 s call | 322 | 25 |
| Of them with no lines | 300 (93 %) | 4 |
| Lines got / missed | 42 / 0 | 42 / 0 |
| Lag of a line, p50 / p95 / max | 434 / 826 / 1,028 ms | 110 / 229 / 702 ms |
| Agent's own time between calls, p50 | 972 ms | 1,343 ms |
| Turns | 325 | 28 |
| Tokens: cache read / cache write / output | 10.8 M / 63 k / 34 k | 0.32 M / 19 k / 5.3 k |
| Cost | $1.67 | $0.16 |

- **Polling costs grow with the call.** Each poll is a turn that rereads the whole conversation, so the
  cache read grows with the square of the call's length. 5.5 minutes cost $1.67; an hour at that rate
  would be some 3,500 turns, past what one context holds. Waiting costs a turn per batch of speech, not
  per second.
- **Waiting is also faster.** A polling agent only notices a line on its next turn, a second away. A
  waiting one gets it within the 250 ms the tool looks again, unless it is busy writing its note.
- **Neither lost a line or the end.** Both read once more after the state left `recording` and got the
  last line, 2.7 s after the end.
- **Both lags are the agent's half only.** Before a line can be read at all it waits for the live layer's
  settle rule. In this run that wait was a median 13 s for the owner's lines and 7 s for the other side's,
  and up to 54 s around a pause. That is a defect of its own,
  [B-82](../../backlog/B-82-live-microphone-lines-wait-for-the-next-speech.md). Fixed there: on the same
  audio, the medians are now 0.83 s and 0.76 s ([b82/](b82/), `spikes/b81-follow/lag.py`).

## What this does not show

- A real call. The speech is synthetic and the channels are clean, so no echo was filtered. The cost and
  the call counts depend on how often people speak, not on the audio, and a real call has more pauses
  than this one. That would make polling worse, not better.
- Another agent or model. A polling agent that sleeps between calls (Bash `sleep`) would make fewer calls,
  at the price of lag. These agents had no tools but MCP.
