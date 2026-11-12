---
id: B-07
title: "RQ5: MCP over HTTP from inside the JVM app, on 127.0.0.1"
status: open
priority: P1
size: M
stage: stage-0-risks
blocked_by: [B-01, B-32]
---

# B-07 — RQ5: MCP over HTTP from inside the JVM app, on 127.0.0.1

The transport is in the SDK at the version read (research §1.3), so the brief's red outcome for RQ5
is already excluded on paper. What is left is behaviour.

- **Method.** A Ktor server inside a JVM process, bound to 127.0.0.1, mounting the SDK's streamable
  HTTP transport with one read-only tool. Called from Claude Code and from one other client.
- **Green.** Tools called from both clients; the server refuses a non-loopback peer, a wrong
  `Origin` and a wrong token.
- **Red.** The SDK at the pinned version lacks the transport the clients need.
- **What the write-up has to say besides green or red.** Which protocol revision each client
  negotiated, of the four the SDK names. Whether the stateless mount is enough. Where the token is
  checked: on the route, before the SDK sees the request (consequence 2).
- Rejected: an SSE-only server. It is the older transport, and the question is what current clients
  ask for.
- Not covered: the real tools (B-23); the settings screen that shows the address and the token.

- AC: `docs/research/rq5/` holds the server, the two client configurations and the transcript of the
  three refusals.
- AC: research §1.3 is amended with what the clients required.
- Anchors: `mcp/`, `docs/research/rq5/`.
