---
id: B-37
title: "A taken MCP port leaks Ktor's bind failure into whatever coroutine test runs next"
status: open
priority: P2
size: S
stage: stage-4-mcp
epic: feature-mcp-access
blocked_by: []
---

# B-37 — A taken MCP port leaks Ktor's bind failure into whatever coroutine test runs next

Found by B-35's `make build` on 2026-11-13: `ProcessingPanelTest` failed with
`UncaughtExceptionsBeforeTest`, its suppressed exception a `java.net.BindException: Address already in
use` from a cancelled `LazyStandaloneCoroutine` on `Dispatchers.IO`. Two reruns of `:app:test` on the
same commit were green: it depends on when the leaked exception is handed over.

- **What was read.** `PisarMcpServer.start` catches the `CancellationException` Ktor's start throws
  and reports an `IOException` (B-24); the bind failure itself is thrown again inside CIO's own
  standalone coroutine, which nothing catches, so it goes to the global handler — stderr in the app,
  and in a test JVM to `kotlinx-coroutines-test`, which fails the next `runTest` with it.
  `McpAccessTest`'s taken-port case and `RefusalsTest`'s are what start such a server.
- **Not yet decided:** where the exception is caught — a `CoroutineExceptionHandler` in the server's
  context, a check that the port is free before `embeddedServer`, or the engine started in a scope the
  server owns.
- AC: the taken-port tests leave no uncaught exception behind (a test that runs a `runTest` right after
  them passes every time), and the app prints one line, not a stack trace, when the port is taken.
- Anchors: `mcp/src/main/kotlin/io/github/youndie/pisar/mcp/PisarMcpServer.kt`, `app/src/test/kotlin/io/github/youndie/pisar/app/mcp/McpAccessTest.kt`.
