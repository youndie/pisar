---
id: B-08
title: "RQ6: an agent answers \"who decided what\" from the transcript alone"
status: question
priority: P1
size: M
stage: stage-0-risks
blocked_by: [B-05, B-06, B-07, B-11]
---

# B-08 — RQ6: an agent answers "who decided what" from the transcript alone

Decision D3 removes the summary and bets that a transcript with names, served through a handful of
read-only tools, is enough. This tests the decision and the tool design together.

- **Method.** Five real meetings. Before the run the owner writes 20 questions with known answers,
  such as "who decided X" and "what did Y commit to". An agent answers through the MCP tools only.
- **Green.** At least 16 of 20 correct with the right person named.
- **Red.** 10 of 20 or fewer.
- The write-up says, for every miss, whether it came from diarization, from transcription or from
  the tools. A miss that is the tools' is a change to the tool list, not to D3.
- The questions are written and committed before the first run, for the reason B-01 gives.
- Rejected: scoring the agent's answers by another model. Twenty questions are few enough for the
  owner to mark by hand, and the mark is the result.
- Not covered: the shipped tools; B-25 repeats the questions against those.

- AC: `docs/research/rq6/` holds the questions with their expected answers, the agent's answers and
  the marking.
- AC: research is amended: D3 stands or is reopened, and the tool candidates of the brief are
  confirmed or changed.
- Anchors: `mcp/`, `docs/research/rq6/`.

## Answer, 2026-11-12

**Build to the end (research D17):** the owner's twenty questions are asked of the shipped tools on
real meetings; this item is `question` until they exist.
