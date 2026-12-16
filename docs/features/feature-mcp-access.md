---
id: feature-mcp-access
title: Agents read the meetings over MCP
type: feature
status: active
owner: unassigned
involved_services:
  - mcp
  - store
client_entries: []
api:
  - endpoint-mcp-tools
tags: [mcp]
---

# Agents read the meetings over MCP

**What exists:** seven read-only tools on a loopback server behind a bearer token, answered from the store,
the last two from a meeting still being recorded ([B-79](../backlog/B-79-mcp-reads-a-meeting-in-progress.md), [B-81](../backlog/B-81-wait-for-lines-after-a-real-call.md));
Claude Code called the first five by hand ([B-23](../backlog/B-23-mcp-read-tools.md)); the app runs the server
when the owner turns it on in `Settings`, keeps the token across launches and shows the snippet to paste
([B-24](../backlog/B-24-mcp-auth-and-client-setup.md)). **Not yet observed:** RQ6 — whether twenty real
questions get answered through these tools (B-25).

## 1. Overview

pisar does not summarise (D3): it gives an agent the owner's meetings to work with. An agent — Claude
Code, or any MCP client — asks for the meetings, a transcript, who spoke, or where something was said,
and gets segments that say who said what and when.

## 2. Business rules

* MCP is off until the owner turns it on, and stays as they left it across launches.
* The token is made once, kept readable by the owner alone, and replaced only when they ask; the old one
  is refused at once.
* The server listens on `127.0.0.1` and nowhere else.
* Every request carries the bearer token; one without it is refused before any tool sees it.
* A request with an `Origin` is refused: browsers send one, MCP clients do not.
* Every tool is read-only.
* A segment always carries its meeting, start, end, speaker id, speaker name or `unnamed`, and text.
* A long transcript is read a page at a time.
* A tool's refusal — an unknown meeting, a missing argument — is its result, which the agent reads.

## 3. Flow

1. The owner turns MCP on in `Settings`; the app starts the server and shows the address, the token and
   the snippet, which they paste into a client.
2. The client connects with the token and lists the tools.
3. The agent calls them as its question needs: a search first, then a meeting or a transcript.

## 4. Code anchors

| Service | Code |
|---|---|
| mcp | `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/` — the server and the tools |
| store | `store/src/main/kotlin/io/github/youndie/pisar/store/MeetingStore.kt` — what they read |
| mcp | [endpoint-mcp-tools](../api/endpoint-mcp-tools.md) — the contract |

## 5. Scenarios (BDD / test cases)

### Scenario: An agent finds who said something, and when
* **Given:** last week's meeting where Anna said the release moves to Friday
* **When:** a client calls `search_transcripts` with "перенос релиза"
* **Then:** it gets the segment with "Анна", the meeting's id and title, and the time
* **Automated:** `PisarMcpServerTest.search_transcripts finds the release moved, with the meeting it is in`

### Scenario: Every tool is listed read-only and answers in the store's shape
* **Given:** a stored meeting
* **When:** a client lists the tools and calls each
* **Then:** the seven are there, each read-only, and each segment has the six fields
* **Automated:** `PisarMcpServerTest.the read-only tools are listed, each marked read-only`, `PisarMcpServerTest.get_transcript returns every segment in the store's shape`

### Scenario: An agent follows a meeting while it is recorded
* **Given:** a call being recorded with the live transcript on
* **When:** a client calls `get_live_transcript` again and again, each time with the `last_index` it got as `since`
* **Then:** it gets each new line once, `me` or `unattributed`, without the call's echo on the microphone; and once the meeting is stored, `state: done` sends it to `get_transcript`
* **Automated:** `PisarMcpServerTest.a meeting being recorded is read from a cursor, each line once, and reads done once stored`, `RecordingsInProgressTest.the recording in progress is listed and read without the call's echo or empty pieces`, `LiveLinesTest.a microphone line waits until a later line starts past the echo window, and the lines after it wait too`

### Scenario: An agent follows a meeting by waiting instead of asking again and again
* **Given:** a call being recorded with the live transcript on
* **When:** a client calls `wait_for_lines` with the `last_index` it got as `since`
* **Then:** the answer comes when the next line does, or after `timeout_seconds` with no lines; at once when there are lines already, or the meeting is no longer recorded or is stored
* **Automated:** `PisarMcpServerTest.wait_for_lines holds the request until a line comes, and answers at once when there is one`, `PisarMcpServerTest.wait_for_lines gives up after its timeout, and does not wait on a meeting no longer recorded`

### Scenario: A long transcript is read to its end
* **Given:** a meeting longer than one page
* **When:** a client asks again from `next_offset` until it is null
* **Then:** the pages add up to the transcript
* **Automated:** `PisarMcpServerTest.a long transcript comes a page at a time, and the pages add up to it`

### Scenario: A snippet pasted once keeps working
* **Given:** the owner turned MCP on and pasted the snippet into a client
* **When:** the app is quit and opened again
* **Then:** MCP is on again with the same token, and the snippet still works
* **And:** a new token from `Settings` locks the old one out
* **Automated:** `McpAccessTest.the token and being on outlive the app, and the token is the owner's alone to read`, `McpAccessTest.a new token replaces the old, which is refused from then on`

### Scenario: A browser page cannot reach the tools
* **Given:** the server is running
* **When:** a request comes with an `Origin`, or without the token
* **Then:** it is refused, 403 or 401
* **Automated:** `PisarMcpServerTest.a request with an Origin is refused, and one without the token too`, `RefusalsTest`

## 6. Out of scope

* Write tools: naming a voice, deleting a meeting. A non-goal of the first version.
* MCP over stdio, or any address but loopback.

## 7. Quirks

* **A client that gets 401 may start OAuth** instead of saying the token is wrong (research §1.3);
  `Settings_McpOn` says the token is a bearer header, and what an OAuth offer means.
