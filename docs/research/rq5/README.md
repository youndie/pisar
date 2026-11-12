# RQ5 — MCP in-process: method and results

The question and its thresholds are in [B-07](../../backlog/B-07-rq5-mcp-in-process.md); why the
server is built this way is in [research §1.3](../research-architecture.md). Raw logs of the run of
2026-11-12 are in `runs/2026-11-12/`.

## The spike

`spikes/rq5-mcp/`: a Kotlin/JVM process that binds Ktor's CIO engine to `127.0.0.1` and mounts MCP
with `io.github.youndie:kore-mcp-jvm:0.1.17` — the owner's guarded mount over the official SDK
(`kotlin-sdk-server` 0.15.0, Ktor 3.6.0, stateless streamable HTTP). Two read-only tools,
`list_meetings` and `get_transcript`, over made-up data. A random bearer token is written to the
state directory, mode 600, and never logged. Every request is logged with its method, path, `Host`,
`Origin`, whether the token was valid, and the JSON-RPC method and protocol revision it carried.

```
cd spikes/rq5-mcp
./gradlew installDist
./build/install/pisar-rq5/bin/pisar-rq5 --port 54329 --state <dir>     # the server
./probe.sh <dir> 54329                                                  # the refusals, exit 1 on any miss
```

`RQ5_NO_ORIGIN_GUARD=1` starts it without pisar's own `Origin` refusal: that run is the probe's
positive control.

## Results, 2026-11-12, on the MacBook Air M1, macOS 27.0.1

| Check | Result | Log |
|---|---|---|
| `initialize` asking 2025-11-25, 2025-06-18, 2025-03-26 | answered with the revision asked for | `probe-with-origin-guard.txt` |
| `initialize` asking 2026-07-28 | answered with 2025-11-25 | the same |
| `tools/list`, `tools/call` | 200, with the segments | the same |
| no token, a wrong token, a token without `Bearer` | 401 | the same |
| no token on `//mcp` and `/%6Dcp`, which routing resolves to `/mcp` | 401 | the same |
| `Host: evil.example` with the token | 400 | the same |
| `Origin: http://evil.example`, `http://localhost:3000`, `null`, with the token | **200 without pisar's guard**, 403 with it | `probe-without-origin-guard.txt`, `probe-with-origin-guard.txt` |
| a connection to this Mac's LAN address | refused before HTTP: the socket listens on `127.0.0.1` only | both probes |
| Claude Code 2.1.317 | opens with `server/discover` and `MCP-Protocol-Version: 2026-07-28`, is refused 400, falls back to `initialize` 2025-11-25, then `tools/list`; sends no `Origin` | `claude-code-2.1.317-requests.txt`, `server-warnings.txt` |
| Claude Code calling a tool | **not observed**: the nested `claude -p` could not authenticate to the model ("OAuth session expired") | — |
| a second, independent client | **not run** | — |

## What is left for the owner

1. **A tool call from Claude Code.** In a session that is signed in, with the server running:
   `claude mcp add --transport http pisar-rq5 http://127.0.0.1:54329/mcp --header "Authorization: Bearer $(cat <dir>/token)"`,
   ask for "who said the release moves to Friday", and save the server's `requests.jsonl` lines for
   that session under `runs/`. `claude mcp remove pisar-rq5` afterwards.
2. **A second client** that is not Claude Code and not the Kotlin SDK: VS Code's MCP support, the MCP
   Inspector, or Codex. Its requests are logged the same way.
