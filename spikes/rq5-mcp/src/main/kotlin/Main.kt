package pisar.rq5

import io.github.youndie.kore.mcp.KoreMcpConfig
import io.github.youndie.kore.mcp.installKoreMcp
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.response.respondText
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.doublereceive.DoubleReceive
import io.ktor.server.request.httpMethod
import io.ktor.server.request.receiveText
import io.ktor.server.request.uri
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolAnnotations
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64

// RQ5's spike (B-07): an MCP server inside a JVM process, bound to 127.0.0.1, mounted with kore-mcp.
//
//   ./gradlew run --args="--port 54329 --state /some/dir"
//
// It writes `<state>/token` (mode 600) and appends one line per request to `<state>/requests.jsonl`:
// the method, the path, the JSON-RPC method and the protocol revision a client asked for. The token
// itself never enters that log. The data is made up; the tools are read-only, as the brief requires.

private val meetings = listOf(
    Meeting("m-0001", "Release sync", "2026-11-10T10:00:00Z",
        listOf(
            Segment(12.4, 15.9, "s-anna", "Anna", "Переносим релиз на пятницу."),
            Segment(16.2, 19.0, "s-oleg", "Oleg", "Okay, then QA gets Thursday."),
            Segment(19.5, 22.1, "s-2", "unnamed", "А миграцию кто проверяет?"),
        )),
    Meeting("m-0002", "Design review", "2026-11-11T15:30:00Z",
        listOf(Segment(3.0, 6.5, "s-me", "me", "Let's keep the reading area calm."))),
)

private data class Segment(val start: Double, val end: Double, val speakerId: String, val speaker: String, val text: String)
private data class Meeting(val id: String, val title: String, val startedAt: String, val segments: List<Segment>)

private class Args(argv: Array<String>) {
    val port: Int = argv.valueOf("--port")?.toInt() ?: 54329
    val state: File = File(argv.valueOf("--state") ?: "build/state").absoluteFile
    private fun Array<String>.valueOf(name: String): String? = indexOf(name).takeIf { it >= 0 }?.let { getOrNull(it + 1) }
}

fun main(argv: Array<String>) {
    val args = Args(argv)
    args.state.mkdirs()
    val token = ByteArray(32).also { SecureRandom().nextBytes(it) }.let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
    File(args.state, "token").apply {
        writeText(token)
        setReadable(false, false); setReadable(true, true)
        setWritable(false, false); setWritable(true, true)
    }
    val requests = File(args.state, "requests.jsonl")

    embeddedServer(CIO, host = "127.0.0.1", port = args.port) {
        // Lets the logger read the body and the transport read it again.
        install(DoubleReceive)
        install(createApplicationPlugin("RequestLog") {
            onCall { call ->
                val body = if (call.request.httpMethod.value == "POST") runCatching { call.receiveText() }.getOrNull() else null
                val rpc = body?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
                val line = buildJsonObject {
                    put("at", Instant.now().toString())
                    put("http", call.request.httpMethod.value)
                    put("uri", call.request.uri)
                    put("host", call.request.headers["Host"])
                    put("origin", call.request.headers["Origin"])
                    put("auth", if (call.request.headers["Authorization"] == "Bearer $token") "valid" else if (call.request.headers["Authorization"] == null) "none" else "other")
                    put("user_agent", call.request.headers["User-Agent"])
                    put("mcp_protocol_version_header", call.request.headers["MCP-Protocol-Version"])
                    put("rpc_method", rpc?.get("method")?.jsonPrimitive?.contentOrNull)
                    put("rpc_protocol_version", (rpc?.get("params") as? JsonObject)?.get("protocolVersion")?.jsonPrimitive?.contentOrNull)
                    put("client_info", (rpc?.get("params") as? JsonObject)?.get("clientInfo")?.toString())
                }
                synchronized(requests) { requests.appendText(line.toString() + "\n") }
            }
        })

        // kore-mcp 0.1.17 hands the SDK custom hosts and no origins, and the SDK then skips the Origin
        // check altogether; given origins, it compares hostnames only, so `http://localhost:3000` —
        // any other local web app — would pass. MCP clients send no Origin; browsers always do. So a
        // request that carries one is refused, on the transport's own route node, like the token
        // guard: `route(path)` returns the existing child, and every path routing resolves to /mcp
        // goes through it.
        if (System.getenv("RQ5_NO_ORIGIN_GUARD") == null) {
            routing {
                route("/mcp") {
                    install(createRouteScopedPlugin("RefuseBrowserOrigins") {
                        onCall { call ->
                            if (call.request.headers["Origin"] != null) {
                                call.respondText("""{"error":"origin refused"}""", ContentType.Application.Json, HttpStatusCode.Forbidden)
                            }
                        }
                    })
                }
            }
        }

        installKoreMcp(
            KoreMcpConfig(token = token, allowedHosts = listOf("127.0.0.1", "localhost")),
            Implementation(name = "pisar-rq5", version = "0.1"),
        ) {
            addTool(
                name = "list_meetings",
                description = "Lists the stored meetings: id, title, start time.",
                toolAnnotations = ToolAnnotations(readOnlyHint = true),
            ) {
                val text = meetings.joinToString("\n") { "${it.id}\t${it.startedAt}\t${it.title}" }
                CallToolResult(content = listOf(TextContent(text)))
            }
            addTool(
                name = "get_transcript",
                description = "Returns every segment of one meeting: start and end in seconds, the speaker's id and name (or 'unnamed'), and the text.",
                inputSchema = ToolSchema(
                    properties = buildJsonObject {
                        putJsonObject("meeting_id") { put("type", "string"); put("description", "An id from list_meetings") }
                    },
                    required = listOf("meeting_id"),
                ),
                toolAnnotations = ToolAnnotations(readOnlyHint = true),
            ) { request ->
                val id = request.arguments?.get("meeting_id")?.jsonPrimitive?.contentOrNull
                val meeting = meetings.firstOrNull { it.id == id }
                    ?: return@addTool CallToolResult(content = listOf(TextContent("no meeting $id")), isError = true)
                val segments = buildJsonArray {
                    meeting.segments.forEach { s ->
                        add(buildJsonObject {
                            put("meeting_id", meeting.id); put("start", s.start); put("end", s.end)
                            put("speaker_id", s.speakerId); put("speaker", s.speaker); put("text", s.text)
                        })
                    }
                }
                CallToolResult(content = listOf(TextContent(segments.toString())))
            }
        }
    }.start(wait = true)
}
