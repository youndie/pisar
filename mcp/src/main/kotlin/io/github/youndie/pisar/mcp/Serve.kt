package io.github.youndie.pisar.mcp

import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64

/**
 * `serve --store <pisar.db> --state <directory> [--port <n>] [--import <recording>]…`: the MCP server on
 * its own, for a client to be pointed at by hand (B-23's acceptance). The token is written to
 * `<state>/token`, readable by its owner alone, and never printed; each tool called is one line on
 * stdout, its name and the time. In the app the server runs inside the app's process (B-24).
 */
public fun main(args: Array<String>) {
    // Only for this command's own log lines: the local clock is what a person reading them wants.
    val now: () -> Instant = Instant::now

    fun value(name: String) = args.indexOf(name).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }
    val store = MeetingStore.open(File(value("--store") ?: error("--store is required")))
    args.indices.filter { args[it] == "--import" }.forEach { store.import(File(args[it + 1])) }
    val state = File(value("--state") ?: error("--state is required")).apply { mkdirs() }
    val token =
        ByteArray(32)
            .also {
                SecureRandom().nextBytes(it)
            }.let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
    state.resolve("token").apply {
        writeText(token)
        setReadable(false, false)
        setReadable(true, true)
        setWritable(false, false)
        setWritable(true, true)
    }
    val tools = PisarTools(store) { tool -> println("${now()} $tool") }
    val port = PisarMcpServer(tools, token, value("--port")?.toInt() ?: PisarMcpServer.DEFAULT_PORT).start()
    println(
        "${now()} listening on http://${PisarMcpServer.LOOPBACK}:$port/mcp, ${store.meetings().size} meetings",
    )
    Thread.currentThread().join()
}
