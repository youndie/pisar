package io.github.youndie.pisar.app.mcp

import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class McpAccessTest {
    private val data: File = Files.createTempDirectory("pisar-mcp-access").toFile()
    private val store = MeetingStore.open(data.resolve("pisar.db"))
    private val opened = mutableListOf<McpAccess>()
    private val http = HttpClient.newHttpClient()
    private val clock = { Instant.parse("2026-11-13T12:00:00Z") }

    private fun access() = McpAccess(data, store, port = 0, now = clock).also { opened += it }

    /**
     * `rw-------` where the file system is POSIX; on Windows the ACL is one allow entry, the user the tests
     * run as. The ACL lists inherited entries too, so one entry means none was inherited (B-62).
     */
    private fun assertOwnersAlone(file: Path) {
        if ("posix" in file.fileSystem.supportedFileAttributeViews()) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
            return
        }
        val acl = Files.getFileAttributeView(file, AclFileAttributeView::class.java).acl
        val user = file.fileSystem.userPrincipalLookupService.lookupPrincipalByName(System.getProperty("user.name"))
        assertEquals(listOf(AclEntryType.ALLOW to user), acl.map { it.type() to it.principal() })
    }

    @AfterTest
    fun close() {
        opened.forEach { it.close() }
        store.close()
    }

    private fun post(
        state: McpState.On,
        body: String,
        token: String = state.token,
        session: String? = null,
    ): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI(state.url))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .header("Authorization", "Bearer $token")
                .apply { session?.let { header("Mcp-Session-Id", it) } }
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    private val initialize =
        """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25",""" +
            """"capabilities":{},"clientInfo":{"name":"test","version":"0"}}}"""

    @Test
    fun `off until turned on, then on with its address and token`() {
        val access = access()
        access.restore()
        assertEquals(McpState.Off(), access.state.value)
        access.turnOn()
        val on = assertIs<McpState.On>(access.state.value)
        assertTrue(on.url.startsWith("http://127.0.0.1:") && on.url.endsWith("/mcp"), on.url)
        assertEquals(200, post(on, initialize).statusCode())
        assertNull(on.lastCallAt)
    }

    @Test
    fun `the token and being on outlive the app, and the token is the owner's alone to read`() {
        val first = access()
        first.turnOn()
        val token = assertIs<McpState.On>(first.state.value).token
        first.close()

        val second = access()
        second.restore()
        assertEquals(token, assertIs<McpState.On>(second.state.value).token)
        assertOwnersAlone(data.resolve("mcp-token").toPath())

        second.turnOff()
        val third = access()
        third.restore()
        assertIs<McpState.Off>(third.state.value)
    }

    @Test
    fun `a new token replaces the old, which is refused from then on`() {
        val access = access()
        access.turnOn()
        val old = assertIs<McpState.On>(access.state.value)
        access.newToken()
        val new = assertIs<McpState.On>(access.state.value)
        assertNotEquals(old.token, new.token)
        assertEquals(401, post(new, initialize, token = old.token).statusCode())
        assertEquals(200, post(new, initialize).statusCode())
    }

    @Test
    fun `a port another program holds leaves it off, saying so`() {
        val err = System.err
        val printed = java.io.ByteArrayOutputStream()
        ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1")).use { taken ->
            val access = McpAccess(data, store, port = taken.localPort).also { opened += it }
            System.setErr(java.io.PrintStream(printed, true))
            try {
                access.turnOn()
            } finally {
                System.setErr(err)
            }
            val off = assertIs<McpState.Off>(access.state.value)
            assertTrue(off.reason!!.contains("${taken.localPort}"), off.reason)
            // One line for a person reading stderr, not the engine's stack trace (B-37).
            val lines = printed.toString().lines().filter { it.isNotBlank() && "SLF4J" !in it }
            assertEquals(1, lines.size, "$lines")
            assertTrue(
                lines.single().startsWith("pisar: MCP is off,") && "${taken.localPort}" in lines.single(),
                lines.single(),
            )
        }
    }

    @Test
    fun `a tool called is the last request`() {
        val access = access()
        access.turnOn()
        val on = assertIs<McpState.On>(access.state.value)
        val session = post(on, initialize).headers().firstValue("mcp-session-id").orElse(null)
        post(on, """{"jsonrpc":"2.0","method":"notifications/initialized"}""", session = session)
        val call = """{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"list_meetings","arguments":{}}}"""
        assertEquals(200, post(on, call, session = session).statusCode())
        assertNotNull(assertIs<McpState.On>(access.state.value).lastCallAt)
    }

    @Test
    fun `the snippets name the address and the token`() {
        val url = "http://127.0.0.1:54329/mcp"
        assertEquals(
            "claude mcp add --transport http pisar $url --header \"Authorization: Bearer t0k\"",
            McpSnippets.claudeCode(url, "t0k"),
        )
        val json = McpSnippets.json(url, "t0k")
        assertTrue(
            "\"type\": \"http\"" in json && "\"url\": \"$url\"" in json && "\"Authorization\": \"Bearer t0k\"" in json,
            json,
        )
    }
}
