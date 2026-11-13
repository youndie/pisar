---
id: B-24
title: "MCP auth, and a config snippet the user pastes into a client"
status: open
priority: P1
size: S
stage: stage-4-mcp
epic: feature-mcp-access
blocked_by: [B-23]
---

# B-24 — MCP auth, and a config snippet the user pastes into a client

Seed. Loopback bind, `Host` and `Origin` validation, a bearer token checked on the route (research
§1.3, consequence 2); the settings screen shows the address, the token and a ready snippet
(`Settings_McpOn`).

- The mount is kore-mcp, and a request carrying any `Origin` is refused on the same route node:
  kore-mcp 0.1.17 alone lets a foreign `Origin` through (research §1.3, consequence 4).
- A client that gets 401 starts OAuth discovery (RQ5: the Inspector did); `Settings_McpOn` says the
  token is a bearer header, so a wrong token is not read as a broken OAuth setup.
- B-23 built the server with its guards — kore-mcp's token and the `Origin` refusal — and a `serve`
  command that writes a fresh token to a file each start. Left here: the app starting the server, a token
  kept between launches so a pasted snippet keeps working, the settings screen with the address, the
  token and the snippet, and the refusals measured against the app's server.
- AC: the three refusals of RQ5 hold against the shipped server.
- Anchors: `mcp/`, `app/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.
