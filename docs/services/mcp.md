---
id: mcp
title: mcp
type: service
module: mcp
tech_stack: [Kotlin/JVM, Ktor, MCP Kotlin SDK, kore-mcp]
owner: unassigned
depends_on:
  - store
publishes: []
---

# mcp

## 1. Responsibility

Serves the store to agents over MCP (research D4): a server inside the app's process, streamable HTTP on
loopback, seven read-only tools that return meetings, speakers and segments in the store's shape, and the
lines of a meeting still being recorded from a cursor (B-79).

It deliberately does **not**: write anything — write tools are a non-goal of the first version (B-23);
listen anywhere but `127.0.0.1`; summarise (D3); keep the token or start itself — the app does (B-24).

**What exists** ([B-23](../backlog/B-23-mcp-read-tools.md)): `PisarMcpServer` with kore-mcp's token
guard and the `Origin` refusal; `PisarTools`; a `serve` command for a client pointed at it by hand.
The app hosts it since [B-24](../backlog/B-24-mcp-auth-and-client-setup.md), which also holds RQ5's
refusals against it (`RefusalsTest`). **Not yet observed:** RQ6's questions (B-25).

## 2. API contracts

* **Contract:** [endpoint-mcp-tools](../api/endpoint-mcp-tools.md).
* **Auth tiers:** one — a bearer token on the transport's route, and no `Origin`.

## 2a. Code anchors

| File | What is there |
|---|---|
| `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/PisarMcpServer.kt` | the server: CIO on loopback, kore-mcp, the `Origin` refusal |
| `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/PisarTools.kt` | the seven tools and their JSON |
| `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/LiveMeetings.kt` | a meeting in progress and its lines, as the app hands them to the tools (B-79) |
| `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/McpTool.kt` | the wire names |
| `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/Serve.kt` | `serve`: a store over MCP from the command line |
| `mcp/src/test/kotlin/io/github/youndie/pisar/mcp/PisarMcpServerTest.kt` | the tools through the SDK's client; 401 and 403 |
| `mcp/src/test/kotlin/io/github/youndie/pisar/mcp/RefusalsTest.kt` | RQ5's refusals on raw HTTP: the token, the paths, `Host`, `Origin`, a LAN peer, a taken port |

## 3. How it is built

`./gradlew :mcp:check`; `make build` runs it with the rest. By hand:

```
./gradlew :mcp:serve -Pstore=<pisar.db> -Pstate=<dir> [-Pimport=<recording>]
```

writes the token to `<dir>/token`, readable by its owner alone and never printed, and prints one line per
tool called. A client is pointed at `http://127.0.0.1:54329/mcp` with `Authorization: Bearer <token>`.

## 4. Dependencies

| Kind | Name | What for |
|---|---|---|
| Module | store | what the tools read |
| Library | `io.github.youndie:kore-mcp:0.1.17` | the guarded mount: token on the route, over kotlin-sdk-server 0.15.0 |
| Library | `io.ktor:ktor-server-cio`, at the catalog's Ktor (3.6.0) | the HTTP engine |
| Library, tests | `io.modelcontextprotocol:kotlin-sdk-client:0.15.0`, `ktor-client-cio` | a real MCP client |

## 8. Quirks

* **Port 54329**, clear of Daisy's 54321 (research §1.6), so both can run on one Mac.
* **A taken port fails twice inside Ktor.** CIO's start is cancelled — `PisarMcpServer.start` turns that
  into an `IOException` naming the port — and its server coroutine, launched in the server's parent
  context, throws the `BindException` again. With no handler there it reached the global one: a stack
  trace on stderr, and in a test JVM the failure of whichever coroutine test ran next
  ([B-37](../backlog/B-37-a-taken-mcp-port-leaks-its-bind-failure.md)). The engine now runs in a
  supervisor scope of its own whose handler drops the bind failure and prints anything else in one line;
  the app prints «pisar: MCP is off, …» once.
* **kore-mcp alone lets a foreign `Origin` through** (research §1.3, consequence 4): the refusal is pisar's,
  installed on the route node kore-mcp mounts on. It belongs in kore-mcp; until it is there it is here.
* **Inside kore-mcp's block, `tools` is the SDK server's own map**: a field of that name in
  `PisarMcpServer` is shadowed there, so it is named as `this@PisarMcpServer.tools`.
