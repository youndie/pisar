package io.github.youndie.pisar.mcp

import io.github.youndie.pisar.store.MeetingStore
import io.github.youndie.pisar.store.Segment
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.types.CallToolRequest
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolAnnotations
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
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
    /** Told each tool's name as it is called — what `Settings_McpOn`'s "last request" will show. */
    private val onCall: (tool: String) -> Unit = {},
) {
    public fun listMeetings(limit: Int = DEFAULT_MEETINGS): JsonArray =
        buildJsonArray {
            store.meetings().take(limit.coerceIn(1, MAX_LIMIT)).forEach { m ->
                add(
                    buildJsonObject {
                        put("id", m.id)
                        put("title", m.title)
                        put("started_at", m.startedAt.toString())
                        put("duration_seconds", m.durationSeconds)
                        putJsonArray("participants") { m.participants.forEach { add(it) } }
                    },
                )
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
                "Lists the recorded meetings, newest first: id, title, start time (UTC), length in seconds, " +
                    "and the participants the owner expected.",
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
            name = McpTool.ListSpeakers.wireName,
            description =
                "The speakers of one meeting: id, name or 'unnamed', whether they are named, whether the name " +
                    "came from a known voice rather than a person ('auto_named'), and how many seconds they spoke. " +
                    "'me' is the owner; 'unattributed' is call speech with no voice.",
            inputSchema = schema(meetingId(), required = listOf(MEETING_ID)),
            toolAnnotations = readOnly,
        ) { call(it) { r -> listSpeakers(r.string(MEETING_ID)) } }
    }

    private fun call(
        request: CallToolRequest,
        body: (CallToolRequest) -> JsonElement,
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
        const val DEFAULT_MEETINGS = 50
        const val DEFAULT_HITS = 20
        const val MAX_LIMIT = 200
        const val DEFAULT_PAGE = 100
        const val MAX_PAGE = 500
    }
}
