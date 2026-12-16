---
id: B-81
title: "Whether get_live_transcript needs a waiting form, decided after an agent follows a real call"
status: wip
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
