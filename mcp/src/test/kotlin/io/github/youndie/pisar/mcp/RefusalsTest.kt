package io.github.youndie.pisar.mcp

import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * RQ5's three refusals (research §1.3, B-07's probe) against the server pisar ships (B-24): no token, a
 * browser's `Origin`, a peer that is not loopback. Requests go over a raw socket, so a path and a `Host`
 * reach the server exactly as written — what `curl --path-as-is` did in the probe.
 */
class RefusalsTest {
    private val root: File = Files.createTempDirectory("pisar-refusals").toFile()
    private val token = "a-token-only-this-test-knows"
    private lateinit var store: MeetingStore
    private lateinit var server: PisarMcpServer
    private var port = 0
    private val list = """{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}"""
    private val initialize =
        """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25",""" +
            """"capabilities":{},"clientInfo":{"name":"refusals","version":"0"}}}"""

    @BeforeTest
    fun start() {
        store = MeetingStore.open(root.resolve("pisar.db"))
        server = PisarMcpServer(PisarTools(store), token, port = 0)
        port = server.start()
    }

    @AfterTest
    fun stop() {
        server.close()
        store.close()
    }

    /** The status of one POST, sent as written. */
    private fun post(
        path: String = "/mcp",
        body: String = list,
        host: String = "127.0.0.1:$port",
        vararg headers: Pair<String, String>,
    ): Int =
        Socket("127.0.0.1", port).use { s ->
            s.soTimeout = 5_000
            val bytes = body.toByteArray()
            val head =
                buildString {
                    append("POST $path HTTP/1.1\r\nHost: $host\r\nContent-Type: application/json\r\n")
                    append(
                        "Accept: application/json, text/event-stream\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n",
                    )
                    headers.forEach { (k, v) -> append("$k: $v\r\n") }
                    append("\r\n")
                }
            s.getOutputStream().write(head.toByteArray() + bytes)
            s
                .getInputStream()
                .bufferedReader()
                .readLine()
                .split(' ')[1]
                .toInt()
        }

    private val bearer = "Authorization" to "Bearer $token"

    @Test
    fun `with the token the handshake is answered`() {
        assertEquals(200, post(body = initialize, headers = arrayOf(bearer)))
    }

    @Test
    fun `without the right token every request is refused, on every path that reaches the transport`() {
        assertEquals(401, post())
        assertEquals(401, post(headers = arrayOf("Authorization" to "Bearer nope")))
        assertEquals(401, post(headers = arrayOf("Authorization" to token)))
        for (path in listOf("//mcp", "/%6Dcp", "/mcp/", "/./mcp", "/MCP")) {
            val status = post(path = path)
            assertTrue(status in setOf(400, 401, 404), "$path answered $status")
        }
    }

    @Test
    fun `a browser's Origin is refused with the token, whatever the origin`() {
        for (origin in listOf("http://evil.example", "http://localhost:3000", "null")) {
            assertEquals(403, post(headers = arrayOf(bearer, "Origin" to origin)), origin)
        }
    }

    @Test
    fun `a Host that is not loopback is refused with the token`() {
        assertEquals(400, post(host = "evil.example", headers = arrayOf(bearer)))
    }

    @Test
    fun `a port another program holds is an IOException, not a cancelled coroutine`() {
        java.net.ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1")).use { taken ->
            val second = PisarMcpServer(PisarTools(store), token, port = taken.localPort)
            val e = assertFailsWith<IOException> { second.start() }
            assertTrue("${taken.localPort}" in e.message.orEmpty(), e.message)
        }
    }

    @Test
    fun `a port another program holds leaves no uncaught exception behind`() {
        // B-37: the engine's own coroutine used to throw the bind failure again, to the global handler —
        // a stack trace in the app, and in a test JVM the next coroutine test's failure.
        val uncaught = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        val err = System.err
        val printed = java.io.ByteArrayOutputStream()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        System.setErr(java.io.PrintStream(printed, true))
        try {
            java.net.ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1")).use { taken ->
                assertFailsWith<IOException> {
                    PisarMcpServer(
                        PisarTools(store),
                        token,
                        port = taken.localPort,
                    ).start()
                }
            }
            Thread.sleep(1_000)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
            System.setErr(err)
        }
        assertEquals(emptyList(), uncaught.map { "${it::class.simpleName}: ${it.message}" })
        // The bind failure is start's IOException alone: the engine's handler adds nothing to it.
        assertEquals(
            "",
            printed
                .toString()
                .lines()
                .filter { "pisar" in it }
                .joinToString("\n"),
        )
    }

    @Test
    fun `a peer that is not loopback cannot connect at all`() {
        val lan =
            NetworkInterface
                .networkInterfaces()
                .toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address }
                ?: return // a machine with no network has nothing to refuse
        // Refused, or dropped by a firewall until the timeout: either way no HTTP begins.
        assertFailsWith<IOException> { Socket().use { it.connect(InetSocketAddress(lan, port), 2_000) } }
    }
}
