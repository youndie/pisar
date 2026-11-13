---
id: B-23
title: "The MCP tools: list, get, transcript, search, speakers — read-only"
status: done
priority: P1
size: M
stage: stage-4-mcp
epic: feature-mcp-access
blocked_by: [B-21]
---

# B-23 — The MCP tools: list, get, transcript, search, speakers — read-only

Seed. Candidates from the brief: `list_meetings`, `get_meeting`, `get_transcript`,
`search_transcripts`, `list_speakers`. RQ6 confirms or changes the list.

- **The decision and its reason.** All read-only in the first version; write tools are a non-goal.
  The contract is the endpoint document `endpoint-mcp-tools`, with the auth tier of every tool.
- AC: each tool is called from a real client and returns segments in the store's shape.
- Anchors: `mcp/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Done, 2026-11-13

- **The tools** are the brief's five — `list_meetings`, `get_meeting`, `get_transcript`,
  `search_transcripts`, `list_speakers` — all marked read-only, in `PisarTools`; the contract is
  [endpoint-mcp-tools](../api/endpoint-mcp-tools.md). RQ6 (B-25) confirms or changes the list.
- **The server** is `PisarMcpServer`: CIO on 127.0.0.1:54329, kore-mcp 0.1.17 with its bearer token on the
  transport's route, and the spike's refusal of any `Origin` on the same node (research §1.3, consequence 4).
- **The AC, by a real client twice over:** the SDK's own client calls every tool in the tests; Claude Code
  2.1.322, pointed at `serve` over two AMI meetings the pipeline had processed, called all five and
  answered from them (`docs/research/rq5/runs/2026-11-13-b23/`).
- **Found on the way:** a 319-segment transcript did not fit in one tool result of Claude Code, which read
  a saved copy instead. `get_transcript` is paged — `offset`, `limit`, `total`, `next_offset` — and Claude
  Code then paged to the end by itself (research §1.3, consequence 6).
- **Also here:** a hook told each tool's name as it is called, for `Settings_McpOn`'s "last request".
- 7 mutants, each killed by a named test.
- **Moved on:** the app hosting the server and keeping its token is [B-24](B-24-mcp-auth-and-client-setup.md).
