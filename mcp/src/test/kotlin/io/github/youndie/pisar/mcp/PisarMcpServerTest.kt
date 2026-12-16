package io.github.youndie.pisar.mcp

import io.github.youndie.pisar.store.MeetingStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.client.StreamableHttpClientTransport
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A meeting being recorded, whose lines the test adds as the call would, from any thread. */
private class FakeLive : LiveMeetings {
    @Volatile
    var meeting =
        LiveMeeting("20261216-090000-bbbb0002", "Стендап", Instant.parse("2026-12-16T09:00:00Z"), LiveMeeting.RECORDING)

    @Volatile
    var lines: List<LiveText> = emptyList()

    @Volatile
    var lastIndex: Int? = null

    override fun meetings() = listOf(meeting)

    override fun transcript(id: String) =
        if (id ==
            meeting.id
        ) {
            LiveTranscript(meeting, lines, lastIndex)
        } else {
            null
        }
}

/**
 * The shipped server, on loopback, called by a real MCP client — the SDK's own, over streamable HTTP
 * (B-23). The store holds the brief's meeting: Anna moving the release.
 */

class PisarMcpServerTest {
    private val live = FakeLive()
    private val root: File = Files.createTempDirectory("pisar-mcp").toFile()
    private val token = "a-test-token-of-the-right-shape"
    private lateinit var store: MeetingStore
    private lateinit var server: PisarMcpServer
    private var port = 0
    private val meetingId = "20261106-140000-aaaa0001"
    private val called = mutableListOf<String>()

    @BeforeTest
    fun start() {
        val dir = root.resolve("recordings/$meetingId").apply { mkdirs() }
        dir.resolve("meta.json").writeText(
            """{"title":"Release sync","source":"app:us.zoom.xos","startedAt":"2026-11-06T14:00:00Z","participants":["Анна","Олег"]}""",
        )
        dir.resolve("transcript.json").writeText(
            """{"model":"m","audioSeconds":1800.0,"segments":[""" +
                """{"channel":"microphone","start":3.0,"end":5.0,"text":"Давайте решим по срокам.","speaker":"me"},""" +
                """{"channel":"call","start":12.5,"end":15.9,""" +
                """"text":"Переносим релиз на пятницу.","speaker":"voice-2"},""" +
                """{"channel":"call","start":16.2,"end":19.0,""" +
                """"text":"А миграцию кто проверяет?","speaker":"voice-1"}],""" +
                """"voices":[{"id":"voice-1","seconds":2.8},{"id":"voice-2","seconds":3.4}]}""",
        )
        store = MeetingStore.open(root.resolve("pisar.db")) { Instant.parse("2026-11-13T12:00:00Z") }
        store.import(dir)
        store.nameSpeaker(meetingId, "voice-2", "Анна")
        server = PisarMcpServer(PisarTools(store, live) { called += it }, token, port = 0)
        port = server.start()
    }

    @AfterTest
    fun stop() {
        server.close()
        store.close()
    }

    private fun <T> withClient(block: suspend (Client) -> T): T =
        runBlocking {
            val http = HttpClient(CIO) { install(SSE) }
            val client = Client(Implementation("pisar-test", "1"))
            try {
                client.connect(
                    StreamableHttpClientTransport(http, "http://127.0.0.1:$port/mcp", requestBuilder = {
                        header("Authorization", "Bearer $token")
                    }),
                )
                block(client)
            } finally {
                client.close()
                http.close()
            }
        }

    private fun CallToolResult.text() = (content.single() as TextContent).text

    private fun CallToolResult.json() = Json.parseToJsonElement(text())

    @Test
    fun `the read-only tools are listed, each marked read-only`() {
        val tools = withClient { it.listTools().tools }
        assertEquals(McpTool.entries.map { it.wireName }.sorted(), tools.map { it.name }.sorted())
        assertTrue(tools.all { it.annotations?.readOnlyHint == true })
    }

    @Test
    fun `list_meetings and get_meeting describe the meeting`() {
        withClient { client ->
            val meetings = client.callTool("list_meetings", emptyMap()).json().jsonArray
            // The meeting being recorded comes first, with its state; the stored one reads done.
            assertEquals(listOf("recording", "done"), meetings.map { it.jsonObject["state"]!!.jsonPrimitive.content })
            val listed = meetings[1].jsonObject
            assertEquals(meetingId, listed["id"]!!.jsonPrimitive.content)
            assertEquals("2026-11-06T14:00:00Z", listed["started_at"]!!.jsonPrimitive.content)
            val meeting = client.callTool("get_meeting", mapOf("meeting_id" to meetingId)).json().jsonObject
            assertEquals("Release sync", meeting["title"]!!.jsonPrimitive.content)
            assertEquals(3, meeting["segments"]!!.jsonPrimitive.content.toInt())
            assertEquals(listOf("Анна", "Олег"), meeting["participants"]!!.jsonArray.map { it.jsonPrimitive.content })
            // The test meeting has no WAV files: its audio reads as deleted.
            assertEquals(emptyList(), meeting["audio"]!!.jsonArray.map { it.jsonPrimitive.content })
        }
    }

    @Test
    fun `get_transcript returns every segment in the store's shape`() {
        val page = withClient { it.callTool("get_transcript", mapOf("meeting_id" to meetingId)).json().jsonObject }
        assertEquals(3, page["total"]!!.jsonPrimitive.content.toInt())
        assertEquals(kotlinx.serialization.json.JsonNull, page["next_offset"])
        val segments = page["segments"]!!.jsonArray
        assertEquals(3, segments.size)
        segments.forEach { s ->
            assertEquals(setOf("meeting_id", "start", "end", "speaker_id", "speaker", "text"), s.jsonObject.keys)
        }
        val anna = segments[1].jsonObject
        assertEquals("Анна", anna["speaker"]!!.jsonPrimitive.content)
        assertEquals("voice-2", anna["speaker_id"]!!.jsonPrimitive.content)
        assertEquals(12.5, anna["start"]!!.jsonPrimitive.content.toDouble())
        assertEquals(listOf("me", "Анна", "unnamed"), segments.map { it.jsonObject["speaker"]!!.jsonPrimitive.content })
        assertEquals(listOf("get_transcript"), called)
    }

    @Test
    fun `a long transcript comes a page at a time, and the pages add up to it`() {
        withClient { client ->
            val first =
                client
                    .callTool(
                        "get_transcript",
                        mapOf("meeting_id" to meetingId, "limit" to 2),
                    ).json()
                    .jsonObject
            assertEquals(2, first["segments"]!!.jsonArray.size)
            assertEquals(2, first["next_offset"]!!.jsonPrimitive.content.toInt())
            val rest =
                client
                    .callTool(
                        "get_transcript",
                        mapOf("meeting_id" to meetingId, "offset" to 2),
                    ).json()
                    .jsonObject
            assertEquals(
                listOf("А миграцию кто проверяет?"),
                rest["segments"]!!.jsonArray.map {
                    it.jsonObject["text"]!!.jsonPrimitive.content
                },
            )
            assertEquals(kotlinx.serialization.json.JsonNull, rest["next_offset"])
        }
    }

    @Test
    fun `search_transcripts finds the release moved, with the meeting it is in`() {
        val hit =
            withClient {
                it
                    .callTool(
                        "search_transcripts",
                        mapOf("query" to "перенос релиза"),
                    ).json()
                    .jsonArray
                    .first()
                    .jsonObject
            }
        assertEquals("Переносим релиз на пятницу.", hit["text"]!!.jsonPrimitive.content)
        assertEquals("Анна", hit["speaker"]!!.jsonPrimitive.content)
        assertEquals(meetingId, hit["meeting_id"]!!.jsonPrimitive.content)
        assertEquals("Release sync", hit["meeting_title"]!!.jsonPrimitive.content)
    }

    @Test
    fun `list_speakers says who is named and who is not`() {
        val speakers = withClient { it.callTool("list_speakers", mapOf("meeting_id" to meetingId)).json().jsonArray }
        val byId = speakers.associate { it.jsonObject["id"]!!.jsonPrimitive.content to it.jsonObject }
        assertEquals(setOf("me", "voice-1", "voice-2"), byId.keys)
        assertEquals("unnamed", byId["voice-1"]!!["speaker"]!!.jsonPrimitive.content)
        assertEquals("true", byId["voice-2"]!!["named"]!!.jsonPrimitive.content)
        assertEquals("false", byId["voice-2"]!!["auto_named"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a meeting that is not there, or no meeting id, is the tool's error, not the protocol's`() {
        withClient { client ->
            val missing = client.callTool("get_transcript", mapOf("meeting_id" to "nope"))
            assertEquals(true, missing.isError)
            assertTrue("no meeting nope" in missing.text())
            val none = client.callTool("get_meeting", emptyMap())
            assertEquals(true, none.isError)
            assertTrue("meeting_id is required" in none.text())
        }
    }

    @Test
    fun `a request with an Origin is refused, and one without the token too`() {
        runBlocking {
            HttpClient(CIO).use { http ->
                val initialize = """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}"""
                val withOrigin =
                    http.post("http://127.0.0.1:$port/mcp") {
                        header("Authorization", "Bearer $token")
                        header("Origin", "http://localhost:3000")
                        contentType(ContentType.Application.Json)
                        setBody(initialize)
                    }
                assertEquals(403, withOrigin.status.value)
                val noToken =
                    http.post("http://127.0.0.1:$port/mcp") {
                        contentType(ContentType.Application.Json)
                        setBody(initialize)
                    }
                assertEquals(401, noToken.status.value)
            }
        }
    }

    @Test
    fun `the tools' own output is plain JSON an agent can read without the protocol`() {
        val tools = PisarTools(store)
        val array: JsonArray = tools.listMeetings()
        val first: JsonObject = array.first().jsonObject
        assertEquals(meetingId, first["id"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a meeting being recorded is read from a cursor, each line once, and reads done once stored`() {
        withClient { client ->
            suspend fun read(since: Int?) =
                client
                    .callTool(
                        "get_live_transcript",
                        mapOf("meeting_id" to live.meeting.id) + (since?.let { mapOf("since" to it) } ?: emptyMap()),
                    ).json()
                    .jsonObject

            val empty = read(null)
            assertEquals("recording", empty["state"]!!.jsonPrimitive.content)
            assertEquals(0, empty["lines"]!!.jsonArray.size)

            live.lines += LiveText(0, 1.0, 2.5, "unattributed", "Всем привет.")
            live.lines += LiveText(1, 3.0, 4.0, "me", "Привет.")
            // Line 2 was an echo of the call: not given, but counted.
            live.lastIndex = 2
            val first = read(null)
            assertEquals(
                listOf(0, 1),
                first["lines"]!!.jsonArray.map {
                    it.jsonObject["index"]!!
                        .jsonPrimitive.content
                        .toInt()
                },
            )
            assertEquals(
                listOf("unnamed", "me"),
                first["lines"]!!.jsonArray.map {
                    it.jsonObject["speaker"]!!.jsonPrimitive.content
                },
            )
            val cursor = first["last_index"]!!.jsonPrimitive.content.toInt()
            assertEquals(2, cursor)

            live.lines += LiveText(3, 5.0, 6.0, "unattributed", "Начнём с релиза.")
            live.lastIndex = 3
            val next = read(cursor)
            assertEquals(
                listOf("Начнём с релиза."),
                next["lines"]!!.jsonArray.map {
                    it.jsonObject["text"]!!.jsonPrimitive.content
                },
            )
            assertEquals(0, read(next["last_index"]!!.jsonPrimitive.content.toInt())["lines"]!!.jsonArray.size)

            val stored = client.callTool("get_live_transcript", mapOf("meeting_id" to meetingId)).json().jsonObject
            assertEquals("done", stored["state"]!!.jsonPrimitive.content)
            assertTrue(client.callTool("get_live_transcript", mapOf("meeting_id" to "nope")).isError == true)
        }
    }

    private suspend fun Client.waitForLines(
        id: String,
        since: Int,
        timeout: Int,
    ): Pair<JsonObject, Long> {
        val started = System.nanoTime()
        val answer =
            callTool(
                "wait_for_lines",
                mapOf("meeting_id" to id, "since" to since, "timeout_seconds" to timeout),
            ).json().jsonObject
        return answer to (System.nanoTime() - started) / 1_000_000
    }

    private fun JsonObject.texts() = this["lines"]!!.jsonArray.map { it.jsonObject["text"]!!.jsonPrimitive.content }

    @Test
    fun `wait_for_lines holds the request until a line comes, and answers at once when there is one`() {
        withClient { client ->
            Thread {
                Thread.sleep(800)
                live.lines += LiveText(0, 1.0, 2.5, "unattributed", "Всем привет.")
                live.lastIndex = 0
            }.start()
            val (first, waited) = client.waitForLines(live.meeting.id, -1, 10)
            assertEquals(listOf("Всем привет."), first.texts())
            assertEquals(0, first["last_index"]!!.jsonPrimitive.content.toInt())
            assertTrue(waited in 700..5_000, "answered after $waited ms, the line came after 800")

            val (again, at) = client.waitForLines(live.meeting.id, -1, 10)
            assertEquals(listOf("Всем привет."), again.texts())
            assertTrue(at < 700, "a line already there waited $at ms")
        }
    }

    @Test
    fun `wait_for_lines gives up after its timeout, and does not wait on a meeting no longer recorded`() {
        withClient { client ->
            live.lines = listOf(LiveText(0, 1.0, 2.5, "unattributed", "Всем привет."))
            live.lastIndex = 0
            val (quiet, waited) = client.waitForLines(live.meeting.id, 0, 1)
            assertEquals("recording", quiet["state"]!!.jsonPrimitive.content)
            assertEquals(emptyList(), quiet.texts())
            assertEquals(0, quiet["last_index"]!!.jsonPrimitive.content.toInt())
            assertTrue(waited in 900..4_000, "a one-second wait took $waited ms")
            // Zero is not "do not wait at all, forever": it is the shortest wait, one second.
            assertTrue(client.waitForLines(live.meeting.id, 0, 0).second in 900..4_000)

            live.meeting = live.meeting.copy(state = LiveMeeting.PROCESSING)
            val (ended, at) = client.waitForLines(live.meeting.id, 0, 10)
            assertEquals("processing", ended["state"]!!.jsonPrimitive.content)
            assertTrue(at < 700, "a meeting no longer recorded waited $at ms")

            val (stored, storedAt) = client.waitForLines(meetingId, -1, 10)
            assertEquals("done", stored["state"]!!.jsonPrimitive.content)
            assertTrue(storedAt < 700, "a stored meeting waited $storedAt ms")
            assertTrue(client.callTool("wait_for_lines", mapOf("meeting_id" to "nope")).isError == true)
        }
    }
}
