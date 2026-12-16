package io.github.youndie.pisar.mcp

import io.github.youndie.pisar.store.MeetingStore
import io.github.youndie.pisar.store.Segment
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.types.CallToolRequest
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolAnnotations
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.concurrent.TimeUnit

/** A tool's refusal: the text an agent reads, sent as an error result rather than a protocol error. */
public class ToolRefusal(
    message: String,
) : Exception(message)

/**
 * The read-only tools (B-23; endpoint-mcp-tools): what the store holds, as JSON an agent reads. Every
 * segment is `meeting_id`, `start`, `end`, `speaker_id`, `speaker` — the name, or `unnamed` — and `text`:
 * attribution is the product. Nothing here writes.
 */
public class PisarTools(
    private val store: MeetingStore,
    /** The meetings not stored yet, with their live lines (B-79). */
    private val live: LiveMeetings = LiveMeetings.None,
    /** How often wait_for_lines looks at the live file again while it waits (B-81). */
    private val waitPollMillis: Long = 250,
    /** Told each tool's name as it is called — what `Settings_McpOn`'s "last request" will show. */
    private val onCall: (tool: String) -> Unit = {},
) {
    /**
     * The meetings newest first: those in progress (B-79) ahead of the stored ones, each with its `state`.
     * A meeting in progress has no length yet, and no participants until it is stored.
     */
    public fun listMeetings(limit: Int = DEFAULT_MEETINGS): JsonArray {
        val n = limit.coerceIn(1, MAX_LIMIT)
        val stored = store.meetings().map { it.id }.toSet()
        val running = live.meetings().filter { it.id !in stored }.sortedByDescending { it.startedAt }
        return buildJsonArray {
            running.take(n).forEach { m ->
                add(
                    buildJsonObject {
                        put("id", m.id)
                        put("title", m.title)
                        put("started_at", m.startedAt?.toString())
                        put("duration_seconds", JsonNull)
                        putJsonArray("participants") {}
                        put("state", m.state)
                    },
                )
            }
            store.meetings().take(n - minOf(n, running.size)).forEach { m ->
                add(
                    buildJsonObject {
                        put("id", m.id)
                        put("title", m.title)
                        put("started_at", m.startedAt.toString())
                        put("duration_seconds", m.durationSeconds)
                        putJsonArray("participants") { m.participants.forEach { add(it) } }
                        put("state", LiveMeeting.DONE)
                    },
                )
            }
        }
    }

    /**
     * A meeting in progress, line by line from a cursor (B-79): the lines after [since], the index of the
     * last line the agent has (-1, the default, for all of them). `last_index` is what to pass next time;
     * it moves past lines that are not given — an echo of the call, a piece with no words — so each
     * line is given once. A meeting that has been stored reads `state: done` with no lines: get_transcript
     * has it, with its speakers.
     */
    public fun getLiveTranscript(
        id: String,
        since: Int = -1,
    ): JsonObject {
        val running = live.transcript(id)
        if (running == null) {
            if (store.meeting(id) == null) throw ToolRefusal("no meeting $id; list_meetings gives the ids")
            return buildJsonObject {
                put("meeting_id", id)
                put("state", LiveMeeting.DONE)
                put("lines", JsonArray(emptyList()))
                put("last_index", JsonNull)
                put("note", "processed: get_transcript has this meeting with its speakers")
            }
        }
        return buildJsonObject {
            put("meeting_id", id)
            put("state", running.meeting.state)
            put(
                "lines",
                buildJsonArray {
                    running.lines.filter { it.index > since }.forEach { l ->
                        add(
                            buildJsonObject {
                                put("index", l.index)
                                put("start", l.start)
                                put("end", l.end)
                                put("speaker_id", l.speakerId)
                                put("speaker", if (l.speakerId == ME) ME else Segment.UNNAMED)
                                put("text", l.text)
                            },
                        )
                    }
                },
            )
            put("last_index", running.lastIndex?.let { maxOf(it, since) } ?: since.takeIf { it >= 0 })
        }
    }

    /**
     * [getLiveTranscript], held until there is a line after [since] (B-81): it answers at once when there
     * are lines already or the meeting is no longer being recorded, and otherwise looks again every
     * [waitPollMillis] for at most [timeoutSeconds] — seconds, never minutes, so an agent's request is not
     * held past what its client waits. An answer with no lines and `state: recording` means nobody spoke
     * in that time; `last_index` may still have moved past lines that are not given.
     */
    public suspend fun waitForLines(
        id: String,
        since: Int = -1,
        timeoutSeconds: Int = DEFAULT_WAIT,
    ): JsonObject {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds.coerceIn(1, MAX_WAIT).toLong())
        while (true) {
            val now = withContext(Dispatchers.IO) { getLiveTranscript(id, since) }
            val recording = now["state"]?.jsonPrimitive?.contentOrNull == LiveMeeting.RECORDING
            val left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())
            if (!recording || (now["lines"] as JsonArray).isNotEmpty() || left <= 0) return now
            delay(minOf(waitPollMillis, left))
        }
    }

    public fun getMeeting(id: String): JsonObject {
        val m = store.meeting(id) ?: throw ToolRefusal("no meeting $id; list_meetings gives the ids")
        return buildJsonObject {
            put("id", m.id)
            put("title", m.title)
            put("started_at", m.startedAt.toString())
            put("duration_seconds", m.durationSeconds)
            put("source", m.source)
            putJsonArray("participants") { m.participants.forEach { add(it) } }
            put("speakers", listSpeakers(id))
            put("segments", store.segments(id).size)
            // The channels whose audio is still kept; empty once it is deleted or expired (B-22).
            putJsonArray("audio") { store.audio(id).forEach { add(it.channel) } }
            put("transcript_model", m.transcriptModel)
            m.diarizer?.let { put("diarizer", it) }
        }
    }

    /**
     * One page of a meeting's segments, in order: a two-hour call is some 1,500 of them, more than a
     * client takes in one tool result — Claude Code saved a 319-segment answer to a file rather than read
     * it (B-23). [offset] counts segments; `next_offset` is null on the last page.
     */
    public fun getTranscript(
        id: String,
        offset: Int = 0,
        limit: Int = DEFAULT_PAGE,
    ): JsonObject {
        if (store.meeting(id) == null) throw ToolRefusal("no meeting $id; list_meetings gives the ids")
        val all = store.segments(id)
        val from = offset.coerceIn(0, all.size)
        val page = all.drop(from).take(limit.coerceIn(1, MAX_PAGE))
        val next = from + page.size
        return buildJsonObject {
            put("meeting_id", id)
            put("total", all.size)
            put("offset", from)
            put("segments", buildJsonArray { page.forEach { add(segment(it)) } })
            put(
                "next_offset",
                if (next <
                    all.size
                ) {
                    kotlinx.serialization.json.JsonPrimitive(next)
                } else {
                    kotlinx.serialization.json.JsonNull
                },
            )
        }
    }

    public fun searchTranscripts(
        query: String,
        limit: Int = DEFAULT_HITS,
    ): JsonArray =
        buildJsonArray {
            store.search(query, limit.coerceIn(1, MAX_LIMIT)).forEach { hit ->
                add(
                    JsonObject(
                        segment(hit.segment) +
                            mapOf(
                                "meeting_title" to kotlinx.serialization.json.JsonPrimitive(hit.meetingTitle),
                                "meeting_started_at" to
                                    kotlinx.serialization.json.JsonPrimitive(hit.meetingStartedAt.toString()),
                            ),
                    ),
                )
            }
        }

    public fun listSpeakers(id: String): JsonArray {
        if (store.meeting(id) == null) throw ToolRefusal("no meeting $id; list_meetings gives the ids")
        return buildJsonArray {
            store.speakers(id).forEach { s ->
                add(
                    buildJsonObject {
                        put("id", s.id)
                        put("speaker", s.name ?: Segment.UNNAMED)
                        put("named", s.name != null)
                        // Named by a voice profile, not by a person: a guess the owner may undo (B-19).
                        put("auto_named", s.autoNamed)
                        put("seconds", s.seconds)
                    },
                )
            }
        }
    }

    /** Registers every tool on [server], each marked read-only. */
    internal fun addTo(server: Server) {
        val readOnly = ToolAnnotations(readOnlyHint = true)
        server.addTool(
            name = McpTool.ListMeetings.wireName,
            description =
                "Lists the meetings, newest first: id, title, start time (UTC), length in seconds, the " +
                    "participants the owner expected, and state — 'recording' or 'processing' for a meeting not " +
                    "stored yet (get_live_transcript reads it), 'done' for one get_transcript reads.",
            inputSchema = schema(integer("limit", "How many meetings, newest first; default $DEFAULT_MEETINGS")),
            toolAnnotations = readOnly,
        ) { call(it) { r -> listMeetings(r.int("limit") ?: DEFAULT_MEETINGS) } }
        server.addTool(
            name = McpTool.GetMeeting.wireName,
            description =
                "One meeting: title, start, length, source, expected participants, its speakers, and how many " +
                    "segments it has.",
            inputSchema = schema(meetingId(), required = listOf(MEETING_ID)),
            toolAnnotations = readOnly,
        ) { call(it) { r -> getMeeting(r.string(MEETING_ID)) } }
        server.addTool(
            name = McpTool.GetTranscript.wireName,
            description =
                "One meeting's segments in order, a page at a time: start and end in seconds from the start of " +
                    "the call, the speaker's id and name ('me' is the owner, 'unnamed' a voice nobody named), and " +
                    "the text. 'total' is how many there are; ask again from 'next_offset' until it is null.",
            inputSchema =
                schema(
                    meetingId(),
                    integer("offset", "The first segment to return, counted from 0; default 0"),
                    integer("limit", "How many segments; default $DEFAULT_PAGE, at most $MAX_PAGE"),
                    required = listOf(MEETING_ID),
                ),
            toolAnnotations = readOnly,
        ) {
            call(
                it,
            ) { r -> getTranscript(r.string(MEETING_ID), r.int("offset") ?: 0, r.int("limit") ?: DEFAULT_PAGE) }
        }
        server.addTool(
            name = McpTool.SearchTranscripts.wireName,
            description =
                "Finds the segments, in any meeting, that contain every word of the query in any of its forms " +
                    "(Russian or English), best first, each with its meeting's title and start.",
            inputSchema =
                schema(
                    string("query", "Words to find; their inflected forms match too"),
                    integer("limit", "How many segments; default $DEFAULT_HITS"),
                    required = listOf("query"),
                ),
            toolAnnotations = readOnly,
        ) { call(it) { r -> searchTranscripts(r.string("query"), r.int("limit") ?: DEFAULT_HITS) } }
        server.addTool(
            name = McpTool.GetLiveTranscript.wireName,
            description =
                "A meeting while it is being recorded, line by line: each line's index, start and end in seconds " +
                    "from the start of the call, speaker ('me' is the owner, 'unattributed' the call, whose voices " +
                    "are told apart only after the call), and text. Pass the 'last_index' you got as 'since' to " +
                    "get only newer lines. 'state' is recording, processing, or done, when get_transcript has it. To " +
                    "follow a call as it goes, use wait_for_lines: it answers when the next line comes, so you do " +
                    "not ask again and again.",
            inputSchema =
                schema(
                    meetingId(),
                    integer("since", "The index of the last line you have; -1, the default, for all of them"),
                    required = listOf(MEETING_ID),
                ),
            toolAnnotations = readOnly,
        ) { call(it) { r -> getLiveTranscript(r.string(MEETING_ID), r.int("since") ?: -1) } }
        server.addTool(
            name = McpTool.WaitForLines.wireName,
            description =
                "Follows a meeting being recorded without asking again and again: waits until there is a line " +
                    "after 'since', for at most 'timeout_seconds', then answers as get_live_transcript does. It " +
                    "answers at once when there are newer lines already or the meeting is no longer recording. " +
                    "No lines with state 'recording' means nobody spoke in that time: call it again with the " +
                    "'last_index' you got.",
            inputSchema =
                schema(
                    meetingId(),
                    integer("since", "The index of the last line you have; -1, the default, for all of them"),
                    integer(
                        "timeout_seconds",
                        "How long to wait for a line; default $DEFAULT_WAIT, at most $MAX_WAIT",
                    ),
                    required = listOf(MEETING_ID),
                ),
            toolAnnotations = readOnly,
        ) {
            call(it) { r ->
                waitForLines(r.string(MEETING_ID), r.int("since") ?: -1, r.int("timeout_seconds") ?: DEFAULT_WAIT)
            }
        }
        server.addTool(
            name = McpTool.ListSpeakers.wireName,
            description =
                "The speakers of one meeting: id, name or 'unnamed', whether they are named, whether the name " +
                    "came from a known voice rather than a person ('auto_named'), and how many seconds they spoke. " +
                    "'me' is the owner; 'unattributed' is call speech with no voice.",
            inputSchema = schema(meetingId(), required = listOf(MEETING_ID)),
            toolAnnotations = readOnly,
        ) { call(it) { r -> listSpeakers(r.string(MEETING_ID)) } }
    }

    private suspend fun call(
        request: CallToolRequest,
        body: suspend (CallToolRequest) -> JsonElement,
    ): CallToolResult =
        try {
            onCall(request.params.name)
            CallToolResult(content = listOf(TextContent(body(request).toString())))
        } catch (e: ToolRefusal) {
            CallToolResult(content = listOf(TextContent(e.message ?: "refused")), isError = true)
        }

    private fun CallToolRequest.string(name: String): String =
        arguments
            ?.get(name)
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: throw ToolRefusal("$name is required")

    private fun CallToolRequest.int(name: String): Int? = arguments?.get(name)?.jsonPrimitive?.intOrNull

    private fun schema(
        vararg properties: Pair<String, JsonObject>,
        required: List<String> = emptyList(),
    ) = ToolSchema(properties = JsonObject(properties.toMap()), required = required)

    private fun meetingId() = string(MEETING_ID, "A meeting's id, from list_meetings or search_transcripts")

    private fun string(
        name: String,
        description: String,
    ) = name to
        buildJsonObject {
            put("type", "string")
            put("description", description)
        }

    private fun integer(
        name: String,
        description: String,
    ) = name to
        buildJsonObject {
            put("type", "integer")
            put("description", description)
        }

    private fun segment(s: Segment): JsonObject =
        buildJsonObject {
            put("meeting_id", s.meetingId)
            put("start", s.startSeconds)
            put("end", s.endSeconds)
            put("speaker_id", s.speakerId)
            put("speaker", s.speakerLabel)
            put("text", s.text)
        }

    private companion object {
        const val MEETING_ID = "meeting_id"
        const val ME = "me"
        const val DEFAULT_MEETINGS = 50
        const val DEFAULT_HITS = 20
        const val MAX_LIMIT = 200
        const val DEFAULT_PAGE = 100
        const val MAX_PAGE = 500
        const val DEFAULT_WAIT = 20
        const val MAX_WAIT = 30
    }
}
