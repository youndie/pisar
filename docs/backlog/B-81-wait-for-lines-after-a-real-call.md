---
id: B-81
title: "Whether get_live_transcript needs a waiting form, decided after an agent follows a real call"
status: done
priority: P2
size: S
stage: stage-8-live
blocked_by: [B-79]
---

# B-81 — Whether get_live_transcript needs a waiting form, decided after an agent follows a real call

B-79 left one thing open. A tool that waits for new lines, a long poll called `wait_for_lines`, instead
of returning at once. It saves an agent empty turns and lowers its lag, but it holds an HTTP request
open. B-79 said to decide it "after measuring how an agent behaves with polling alone", and that needs an
agent following a real call, which a test cannot stand in for.

- **The measurement.** Record a call of at least 20 minutes with «Текст во время звонка» on. Have an agent
  outside pisar (Claude Code with the MCP snippet) follow it with `get_live_transcript` and `since`.
  - Count its calls that returned no lines.
  - Count how long a line waited between `live.jsonl` and the agent's next call.
  - Count what that cost in the agent's tokens.
  - `live-log.jsonl` gives the first half of the lag.
- **The choice.** If the empty calls and the lag are negligible, polling stays and this item is
  dropped. If not, add `wait_for_lines` with a bounded wait (seconds, not minutes) on the same route and
  tier, read-only.

## Question for the owner

This needs a real call with an agent following it. Run it when there is one, or drop the item and keep
polling.

## Owner's answer, 2026-12-16

«Делай wait_for_lines. На какой-нибудь дэмо записи». Build the tool, and measure the two forms on a demo
recording — synthetic speech replayed in real time through the product's live layer — instead of waiting
for a real call.

## Findings, 2026-12-16

- **Built.** `wait_for_lines(meeting_id, since, timeout_seconds)` on the same route and tier, read-only.
  It answers as `get_live_transcript` does, held until there is a line after `since`, for 20 s by default
  and 30 at most. It answers at once when there are lines already or the meeting is no longer recording.
  While it waits it looks at the live file every 250 ms, in a coroutine, without holding a thread.
  `get_live_transcript`'s description points an agent that follows a call to it.
- **Measured on a demo call** ([docs/research/b81-follow](../research/b81-follow/README.md)): two Claude
  Code agents followed the same 5.5-minute call at once.
  - Polling made 322 calls, 300 of them empty, and cost $1.67.
  - Waiting made 25 calls, 4 of them empty, and cost $0.16.
  - Waiting also got each line sooner: 110 ms p50 against 434 ms.
  - So the tool stays, and polling is kept for a client that cannot wait.
- **Found on the way.** A line waits up to a minute before either tool can give it, because of the live
  settle rule. Recorded as [B-82](B-82-live-microphone-lines-wait-for-the-next-speech.md).
- **Not measured:** a real call. The demo stands in for it by the owner's choice.
