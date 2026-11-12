---
id: B-07
title: "RQ5: MCP over HTTP from inside the JVM app, on 127.0.0.1"
status: done
priority: P1
size: M
stage: stage-0-risks
blocked_by: [B-01]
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

## Iteration 1, 2026-11-12

The spike is `spikes/rq5-mcp/`; method, results and what is left are in
[docs/research/rq5/README.md](../research/rq5/README.md); research §1.3 has the facts.

- **The three refusals hold** — a non-loopback peer, a wrong `Origin`, a wrong token — but the
  `Origin` one only with pisar's own guard. kore-mcp 0.1.17 leaves the SDK's Origin check off, and a
  valid token with a foreign `Origin` got 200; the control run shows it, the guarded run shows 403.
- **The red outcome is excluded:** the transport the clients use is in the SDK, and Claude Code
  2.1.317 connected, negotiated 2025-11-25 and listed the tools. It asked for 2026-07-28 first.
- **Not done:** a tool call from Claude Code (the nested CLI here could not sign in to the model),
  and a second, independent client.

## The question

Green needs two things this environment cannot do, both small and both the owner's:

1. Call a tool from a signed-in Claude Code — one `claude mcp add`, one question, one
   `claude mcp remove`; the steps are in the method file.
2. Call the tools from one other client: VS Code's MCP support, the MCP Inspector, or Codex.

Separately, whether the Origin refusal goes into kore-mcp (the owner's library, so every consumer
gets it) or stays in pisar: research §1.3, consequence 4, recommends kore-mcp.

## Answers, 2026-11-12

- **The second client is the MCP Inspector**, run by the loop through `npx` (the owner allowed the
  download).
- **The Claude Code call:** the owner signs in to the CLI again, after which the loop makes the call
  itself with a one-off `--mcp-config`.

## Result, 2026-11-13: green

- Claude Code 2.1.322 called both tools and answered "Anna — m-0001" from them; the MCP Inspector
  2.13.0 listed and called them. Logs in `docs/research/rq5/runs/2026-11-13/`.
- The refusals hold: a non-loopback peer, a wrong token, a foreign `Origin` — the last through pisar's
  own guard, because kore-mcp 0.1.17 does not check `Origin` (B-24 carries the guard).
- Found: a client reads 401 as a request for OAuth; the settings screen says a bearer token is wanted.
