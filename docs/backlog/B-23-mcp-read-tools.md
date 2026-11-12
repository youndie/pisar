---
id: B-23
title: "The MCP tools: list, get, transcript, search, speakers — read-only"
status: open
priority: P1
size: M
stage: stage-4-mcp
epic: feature-mcp-access
blocked_by: [B-07, B-21]
---

# B-23 — The MCP tools: list, get, transcript, search, speakers — read-only

Seed. Candidates from the brief: `list_meetings`, `get_meeting`, `get_transcript`,
`search_transcripts`, `list_speakers`. RQ6 confirms or changes the list.

- **The decision and its reason.** All read-only in the first version; write tools are a non-goal.
  The contract is the endpoint document `endpoint-mcp-tools`, with the auth tier of every tool.
- AC: each tool is called from a real client and returns segments in the store's shape.
- Anchors: `mcp/`.
