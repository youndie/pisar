---
id: B-37
title: "A taken MCP port leaks Ktor's bind failure into whatever coroutine test runs next"
status: done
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

## Done, 2026-11-13

- **Reproduced first:** with the thread's default handler replaced, a server started on a taken port
  left a `BindException: Address already in use` there within a second, every run
  (`RefusalsTest.a port another program holds leaves no uncaught exception behind`).
- **Where it comes from**, read in `ktor-server-cio-jvm-3.6.0.jar!/io/ktor/server/cio/CIOApplicationEngine.class`:
  the server job is `CoroutineScope(application.parentCoroutineContext + dispatcher).launch(LAZY)`; and
  in `ktor-server-core-jvm-3.6.0.jar!/io/ktor/server/engine/EmbeddedServerKt.class`, the scoped
  `embeddedServer` sets that parent context to the scope's context plus the one given.
- **The fix:** `PisarMcpServer.start` builds the server in `CoroutineScope(SupervisorJob() + handler)`;
  the handler drops a bind failure, which `start` already reports as its `IOException`, and prints
  anything else in one line. The scope is cancelled with the server. `McpAccess` prints
  «pisar: MCP is off, the port … is taken: …» once, beside `Settings`' own reason.
- **Verified:** the reproduction passes, nothing on stderr from the engine, and the app's taken-port
  test sees exactly that one line (`McpAccessTest.a port another program holds leaves it off, saying so`).
  Mutants, each killed: the engine without a scope of its own, the handler printing the bind failure,
  the app printing nothing.
- **Not as the AC put it:** a `runTest` right after the taken-port case did *not* fail before the fix
  when run alone, so that test was dropped — it could not tell the defect from its absence. The
  acceptance stands on the cause instead: no uncaught exception reaches the global handler, which is
  where `ProcessingPanelTest`'s `UncaughtExceptionsBeforeTest` came from.

