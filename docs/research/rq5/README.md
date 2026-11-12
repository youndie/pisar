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
| Claude Code calling a tool | **not observed on 2026-11-12**: the nested `claude -p` could not authenticate to the model ("OAuth session expired"); see below for 2026-11-13 | — |
| a second, independent client | **not run on 2026-11-12**; see below | — |

## Results, 2026-11-13: the two clients

Same server, same guard, after the owner signed in to the CLI again. Logs in `runs/2026-11-13/`.

| Client | What it did | Log |
|---|---|---|
| Claude Code 2.1.322 (`claude -p` with a one-off `--mcp-config`) | `server/discover` under 2026-07-28, refused; `initialize` at 2025-11-25; `tools/list`; two `tools/call`; answered "Anna — m-0001" to "who says the release moves to Friday", which only the tools could tell it | `claude-code-2.1.322-requests.txt`, `claude-code-answer.txt` |
| MCP Inspector 2.13.0 CLI (`npx`, the newest release older than two weeks) | `initialize` at 2025-11-25, `tools/list`, `tools/call get_transcript` with the segments returned | `mcp-inspector-2.13.0-requests.txt` |
| MCP Inspector with a wrong token | refused 401; the Inspector reads a 401 as a request to start OAuth and stops, saying it needs a terminal | the last line of the same log |

Neither client sent an `Origin` header.

## Verdict: green

Both clients called the tools; the server refused a non-loopback peer, a wrong `Origin` and a wrong
token. **With one condition**: the `Origin` refusal is pisar's own guard on the transport's route, not
kore-mcp's, which lets a foreign `Origin` through (`runs/2026-11-12/probe-without-origin-guard.txt`).
The shipped server carries that guard (B-24) until kore-mcp does.

One thing for the settings screen: a client that gets a 401 reads it as "start OAuth", as the
Inspector did. A user who pasted the wrong token sees an OAuth message, not "wrong token";
`Settings_McpOn` says which header the token goes in.
