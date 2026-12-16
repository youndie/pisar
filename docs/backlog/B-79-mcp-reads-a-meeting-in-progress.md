---
id: B-79
title: "MCP reads a meeting in progress, from a cursor, so an agent outside pisar can follow it"
status: done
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

## Findings, 2026-12-16

- **Built.** `get_live_transcript(meeting_id, since)`: the lines after `since`, and `last_index` to pass
  next. `list_meetings` now puts the meetings not stored yet first, as `recording` or `processing`, and
  marks stored ones `done`. A meeting keeps its id when it is stored, so after processing
  `get_live_transcript` answers `state: done` and points at `get_transcript`, which reads it as before,
  with speakers.
- **Where the lines come from.** The app's `RecordingsInProgress` reads the recording directories: the
  one the controller is recording, and the ended ones the store does not have yet. A recording left by a
  crash is not listed. An id that is not the recorder's directory shape is never looked up: it comes
  from an agent. The `mcp` module sees only `LiveMeetings` and does not depend on the pipeline.
- **The echo rule, live.** B-78's decision had live lines go through the echo rule's text check, and B-78
  did not build it. It is built here, at reading time, in `LiveLines`. A microphone piece is given only
  once a later piece starts 2 s past its end, or the recording has ended. Only then has the call had its
  window to say the same words. The lines after an unsettled one wait, so a line once given is never
  taken back. An echo, or a piece with no words, is skipped, but the cursor moves past it. The level test
  is not used live: it reads whole files.
  - Known gap: a call region still open over the microphone piece (someone talking long over the owner's
    echo) may not be written yet when the piece settles. That echo is then given. The after-stop
    transcript drops it. Closed by B-82: a microphone piece now settles on how far the call channel is
    done, so an open call region holds it.
- **Held by tests:**
  - `PisarMcpServerTest` uses the SDK's client over HTTP. It covers the state in `list_meetings`, and
    lines read from a cursor once each, with an echo counted but not given. A stored meeting reads
    `done`, and an unknown id is an error.
  - `RecordingsInProgressTest`: the recording in progress, its echo and its empty piece dropped; an ended
    one as `processing`; an id with `../` and a crashed directory not read.
  - `LiveLinesTest`: settling, and echo by words.
  - Mutants killed: the cursor including `since`; settling removed; the echo filter removed.
- **`RefusalsTest.a peer that is not loopback cannot connect at all` fails on this Mac, on main's code
  too**: the socket to the Mac's own LAN address on the server's port connects. That is outside this
  item. CI runs it.
- **Left open:** `wait_for_lines`, which needs an agent on a real call, is now [B-81](B-81-wait-for-lines-after-a-real-call.md).
