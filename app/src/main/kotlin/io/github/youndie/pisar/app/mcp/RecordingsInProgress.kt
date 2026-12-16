package io.github.youndie.pisar.app.mcp

import io.github.youndie.pisar.mcp.LiveMeeting
import io.github.youndie.pisar.mcp.LiveMeetings
import io.github.youndie.pisar.mcp.LiveText
import io.github.youndie.pisar.mcp.LiveTranscript
import io.github.youndie.pisar.pipeline.Channel
import io.github.youndie.pisar.pipeline.LiveLines
import io.github.youndie.pisar.pipeline.LivePiece
import io.github.youndie.pisar.pipeline.LiveProgress
import io.github.youndie.pisar.store.MeetingStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant

/**
 * The meetings MCP reads before the store has them (B-79): the recording directory [current] names is
 * being recorded; one that has ended (`end.json`) and is not stored is waiting for processing. Anything else
 * under [recordings] — a recording a crash left — is not listed. A meeting's lines are its `live.jsonl`
 * as [LiveLines] settles it, without the call's echoes and without pieces that hold no words.
 */
class RecordingsInProgress(
    private val recordings: File,
    private val store: MeetingStore,
    private val current: () -> File?,
) : LiveMeetings {
    override fun meetings(): List<LiveMeeting> {
        val stored = store.meetings().map { it.id }.toSet()
        val now = current()
        return recordings
            .listFiles { f -> f.isDirectory && f.name !in stored }
            .orEmpty()
            .mapNotNull { meeting(it, now) }
    }

    override fun transcript(id: String): LiveTranscript? {
        // The id comes from an agent: only a directory name of the recorder's own shape is looked up.
        if (!ID.matches(id) || store.meeting(id) != null) return null
        val directory = recordings.resolve(id)
        val meeting = meeting(directory, current()) ?: return null
        val settled =
            LiveLines.settled(
                LivePiece.read(directory),
                ended = meeting.state != LiveMeeting.RECORDING,
                callDone = LiveProgress.read(directory)?.call ?: 0.0,
            )
        val lines =
            settled
                .filter { !it.echo && it.piece.text.isNotBlank() }
                .map {
                    LiveText(
                        it.index,
                        it.piece.start,
                        it.piece.end,
                        if (it.piece.channel == Channel.Microphone) "me" else "unattributed",
                        it.piece.text,
                    )
                }
        return LiveTranscript(meeting, lines, settled.lastOrNull()?.index)
    }

    private fun meeting(
        directory: File,
        now: File?,
    ): LiveMeeting? {
        val state =
            when {
                now != null && directory.canonicalFile == now.canonicalFile -> LiveMeeting.RECORDING
                directory.resolve("end.json").isFile -> LiveMeeting.PROCESSING
                else -> return null
            }
        val meta =
            runCatching { Json.parseToJsonElement(directory.resolve("meta.json").readText()).jsonObject }.getOrNull()
        val title = meta?.get("title")?.jsonPrimitive?.contentOrNull ?: directory.name
        val started =
            meta
                ?.get("startedAt")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.let { runCatching { Instant.parse(it) }.getOrNull() }
        return LiveMeeting(directory.name, title, started, state)
    }

    private companion object {
        /** `<UTC yyyyMMdd-HHmmss>-<8 hex>`, as the recorder names a recording's directory. */
        val ID = Regex("[0-9]{8}-[0-9]{6}-[0-9a-f]{8}")
    }
}
