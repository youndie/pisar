---
id: B-79
title: "MCP reads a meeting in progress, from a cursor, so an agent outside pisar can follow it"
status: open
priority: P1
size: M
stage: stage-8-live
blocked_by: [B-78]
---

# B-79 — MCP reads a meeting in progress, from a cursor, so an agent outside pisar can follow it

The five MCP tools read stored meetings only (`docs/api/endpoint-mcp-tools.md`, `mcp/`). A meeting being recorded is not in
the store until it is imported after processing.

- **The decision and its reason.** pisar exposes the live text, and nothing more. Whatever follows a
  meeting live (notes, «what did we just decide», looking up the code being discussed) is an agent
  outside pisar, connected over MCP. pisar stays a recorder that does not summarise and has no LLM
  inside (backlog, «Not in this backlog»). The owner's framing, 2026-12-15: with MCP and the live
  transcript, that can be built outside.
- A meeting in progress is listed with its state, and its live lines are readable from a cursor:
  `since`, the index of the last line the agent has, returns only newer lines. An agent polls with
  it and never re-reads the whole meeting.
- Open: a tool that waits for new lines (a long poll, `wait_for_lines`) instead of returning at once.
  It saves an agent empty turns and lowers its lag, but it holds an HTTP request open. Decided in
  this item after measuring how an agent behaves with polling alone.
- The tools stay read-only. A tool that writes back (a hint shown in pisar) stays out, as the brief
  has it.
- The token and the loopback binding do not change (research D4).

- AC: during a recording, an MCP client lists the meeting as in progress and reads its lines from a
  cursor, receiving each line once.
- AC: after stop and processing, the same meeting reads as today, with speakers.
- AC: `docs/api/endpoint-mcp-tools.md` documents the in-progress state and the cursor.
- Anchors: `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/PisarMcpServer.kt`, `docs/api/`.
