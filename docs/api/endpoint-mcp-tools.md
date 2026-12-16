---
id: endpoint-mcp-tools
title: The MCP tools
type: api_endpoints
status: active
services:
  - mcp
contract_source:
  - "mcp: io.github.youndie.pisar.mcp PisarTools — the tools, their arguments and their JSON"
  - "mcp: io.github.youndie.pisar.mcp PisarMcpServer — the transport, the bind, the guards"
  - "store: io.github.youndie.pisar.store Segment — the segment every tool returns"
parent_feature: feature-mcp-access
---

# API: the MCP tools

What an agent reads of the owner's meetings (research D4): one MCP server inside the app's process,
streamable HTTP, seven tools, all read-only (B-23; a meeting in progress, B-79, read at once or waited for, B-81). **What exists:** the server and the tools, called from
the SDK's own client in tests and from Claude Code 2.1.322 by hand; the app starting the server from
`Settings`, its token kept between launches, the snippet to paste, and RQ5's refusals held against it
(B-24). **Not yet observed:** RQ6's twenty questions through these tools (B-25).

## Transport

| What | Value |
|---|---|
| Endpoint | `http://127.0.0.1:54329/mcp`; loopback only, so a connection to another address of the Mac is refused before HTTP |
| Protocol | MCP over streamable HTTP, through kotlin-sdk-server 0.15.0 under kore-mcp 0.1.17 |
| `Host` | `127.0.0.1` or `localhost` |

## Routes — all of them, no exceptions

| Method and path | Service | Auth tier | In the generated schema? | Purpose |
|---|---|---|---|---|
| `POST /mcp`, `GET /mcp`, `DELETE /mcp` | mcp | bearer token, and no `Origin` | — (MCP lists its tools itself) | the MCP transport: `initialize`, `tools/list`, `tools/call` |

Every tool is behind the same tier: a request without `Authorization: Bearer <token>` is 401 on the
transport's own route (kore-mcp); one that carries any `Origin` is 403 on the same route node — MCP
clients send none, browsers always do (research §1.3, consequence 4).

## Tools

Every tool is marked `readOnlyHint`; nothing writes. Each answers one text content holding JSON.

| Tool | Arguments | Returns |
|---|---|---|
| `list_meetings` | `limit` (default 50) | `[{id, title, started_at, duration_seconds, participants, state}]`, newest first; the meetings not stored yet come first, with `state` `recording` or `processing`, a null `duration_seconds` and no participants; a stored one is `done` (B-79) |
| `get_meeting` | `meeting_id` | `{id, title, started_at, duration_seconds, source, participants, speakers, segments, audio, transcript_model, diarizer?}` — `segments` is a count, `audio` the channels whose audio is still kept (B-22) |
| `get_transcript` | `meeting_id`, `offset` (default 0), `limit` (default 100, at most 500) | `{meeting_id, total, offset, segments, next_offset}`; `next_offset` is null on the last page |
| `search_transcripts` | `query`, `limit` (default 20) | `[segment + {meeting_title, meeting_started_at}]`, best first — every word of the query, in any of its forms |
| `list_speakers` | `meeting_id` | `[{id, speaker, named, auto_named, seconds}]` — `auto_named` when a voice profile, not a person, gave the name (B-19) |
| `get_live_transcript` | `meeting_id`, `since` (default -1) | `{meeting_id, state, lines, last_index}` — a meeting in progress (B-79): `lines` are `{index, start, end, speaker_id, speaker, text}` after `since`; a stored meeting is `state: done` with no lines and a `note` pointing at `get_transcript` |
| `wait_for_lines` | `meeting_id`, `since` (default -1), `timeout_seconds` (default 20, 1 to 30) | what `get_live_transcript` returns, held until there is a line after `since` (B-81): at once when there are lines already or the meeting is not `recording`, otherwise when a line comes or the time is up — no lines with `state: recording` means nobody spoke. It looks at the live file every 250 ms while it waits |

**A segment**, in every tool that returns one: `meeting_id`, `start` and `end` in seconds from the start
of the call, `speaker_id`, `speaker` — the name, or `unnamed` — and `text`. The speaker ids are `me` (the
owner, named "me"), `voice-<n>` (a voice of the call), `unattributed` (call speech with no voice).

Times are UTC ISO-8601 (`2026-11-06T14:00:00Z`).

**A meeting in progress** (B-79) is one the app is recording (`recording`), or one that has ended and
waits for processing (`processing`). It keeps its id when it is stored. Its lines are the live layer's
pieces (`live.jsonl`, B-78), only while the live transcript is on in `Settings`; with it off, a meeting
in progress has no lines.
- **The cursor.** `index` is a line's place in that file, which only grows. An agent passes the
  `last_index` it got as `since`, and receives each line once. `last_index` moves past lines that are not
  given: a microphone piece that is the call's echo by the words rule, or a piece with no words.
- **A microphone line is given only once it is settled.** That is when the call channel is done 0.5 s
  past its end (`live-done.json`, B-82): no call piece that could hold its echo can still be written. Or
  the recording has ended. Until then the lines after it wait too, so a line once given is never taken
  back. The echo window reaches 2 s before a microphone line and 0.5 s after it, live and after stop
  (research D19).
- **Speakers.** The speaker is `me` or `unattributed`. The call's voices are told apart only after stop;
  `get_transcript` then has them.

## Handlers (code anchors)

| What | Code |
|---|---|
| The tools: arguments, JSON, refusals | `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/PisarTools.kt` |
| The server: bind, kore-mcp, the `Origin` refusal | `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/PisarMcpServer.kt` |
| The wire names | `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/McpTool.kt` |
| A meeting in progress, as the tools see it | `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/LiveMeetings.kt` |
| The app's meetings in progress: the recording directories, their live lines settled, echoes dropped | `app/src/main/kotlin/io/github/youndie/pisar/app/mcp/RecordingsInProgress.kt` |
| When a live line is settled, and whether it is an echo | `pipeline/src/main/kotlin/io/github/youndie/pisar/pipeline/LiveLines.kt` |
| The server on its own, for a client by hand | `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/Serve.kt` |
| Every tool through the SDK's client, the refusals | `mcp/src/test/kotlin/io/github/youndie/pisar/mcp/PisarMcpServerTest.kt` |

## Request and response bodies

The arguments are the tools' input schemas, which `tools/list` returns; the bodies are the JSON above,
built in `PisarTools`. This document does not copy the code.

## Errors

| Condition | What the client sees |
|---|---|
| No token, or a wrong one | HTTP 401 — and a client may then start OAuth discovery, as the Inspector did (research §1.3) |
| Any `Origin` header | HTTP 403 `{"error":"origin refused"}` |
| A meeting id that is not stored (nor in progress, for `get_live_transcript`) | the tool's result with `isError`: "no meeting <id>; list_meetings gives the ids" |
| A required argument missing or blank | the tool's result with `isError`: "<name> is required" |

A tool's refusal is its result, not a protocol error, so the agent reads it and can try again.

## Observed clients

| Client | What it did | Raw lines |
|---|---|---|
| Kotlin SDK client 0.15.0, in the tests | listed the seven tools, called each, read pages, followed a meeting in progress from a cursor and by waiting, got 401 and 403 | `PisarMcpServerTest` |
| Raw HTTP, as RQ5's probe sent it | 401 without the token, wrong or not `Bearer`, and on `//mcp`, `/%6Dcp`, `/mcp/`, `/./mcp`, `/MCP` never 200; 403 for three `Origin`s; 400 for `Host: evil.example`; no connection on a LAN address | `RefusalsTest` |
| Claude Code 2.1.322 (`claude -p`, one-off `--mcp-config`), 2026-11-13 | answered from two AMI meetings: the selling price with the meeting, the voice and the time (`search_transcripts`); the meetings, a meeting, its speakers and its first segments (the other four); the last two segments of 319 by paging | `docs/research/rq5/runs/2026-11-13-b23/` |

## Quirks

* **A transcript is paged because a client could not take it whole.** Before paging, Claude Code read a
  319-segment transcript from a copy it saved to disk, saying it was too large for one result; a
  two-hour call is some 1,500 segments.
* **The SDK logs through SLF4J and none is bound**: it warns once on stderr and logs nothing.
* **A port another program holds is reported by Ktor as a cancelled coroutine**, the bind failure deep in
  its causes; `PisarMcpServer.start` turns it into an `IOException` naming the port, and `Settings` shows
  it.
