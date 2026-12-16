package io.github.youndie.pisar.app.mcp

import io.github.youndie.pisar.mcp.LiveMeeting
import io.github.youndie.pisar.pipeline.Channel
import io.github.youndie.pisar.pipeline.LivePiece
import io.github.youndie.pisar.pipeline.LiveProgress
import io.github.youndie.pisar.store.MeetingStore
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecordingsInProgressTest {
    private val root: File = Files.createTempDirectory("pisar-in-progress").toFile()
    private val recordings = root.resolve("recordings")
    private val store = MeetingStore.open(root.resolve("pisar.db"))
    private val id = "20261216-090000-0a1b2c3d"
    private val directory = recordings.resolve(id).apply { mkdirs() }

    private fun piece(
        channel: Channel,
        start: Double,
        end: Double,
        text: String,
    ) = Json.encodeToString(LivePiece.serializer(), LivePiece(channel, 0, 0, start, end, text, "m")) + "\n"

    init {
        directory.resolve("meta.json").writeText("""{"title":"Стендап","startedAt":"2026-12-16T09:00:00Z"}""")
        directory.resolve(LivePiece.FILE).writeText(
            piece(Channel.Call, 1.0, 3.0, "Давайте обсудим релиз.") +
                piece(Channel.Microphone, 1.2, 3.2, "давайте обсудим релиз") +
                piece(Channel.Microphone, 6.0, 7.0, "Я против.") +
                piece(Channel.Call, 9.5, 10.0, " ") +
                piece(Channel.Call, 11.0, 12.0, "Почему?"),
        )
        // What a crash left before this recording: not listed, not read.
        recordings.resolve("20261215-080000-deadbeef").mkdirs()
    }

    @Test
    fun `the recording in progress is listed and read without the call's echo or empty pieces`() {
        val live = RecordingsInProgress(recordings, store) { directory }
        val listed = live.meetings().single()
        assertEquals(
            LiveMeeting(id, "Стендап", java.time.Instant.parse("2026-12-16T09:00:00Z"), LiveMeeting.RECORDING),
            listed,
        )

        val transcript = live.transcript(id)!!
        assertEquals(listOf(0, 2, 4), transcript.lines.map { it.index })
        assertEquals(listOf("unattributed", "me", "unattributed"), transcript.lines.map { it.speakerId })
        assertEquals(4, transcript.lastIndex)
    }

    @Test
    fun `the owner's last line is given once the live layer says the call is done past it`() {
        directory.resolve(LivePiece.FILE).writeText(
            piece(Channel.Call, 1.0, 3.0, "Что скажешь?") + piece(Channel.Microphone, 4.0, 5.0, "Я за."),
        )
        val live = RecordingsInProgress(recordings, store) { directory }
        assertEquals(listOf(0), live.transcript(id)!!.lines.map { it.index })
        directory.resolve(LiveProgress.FILE).writeText("""{"call":7.1,"microphone":5.2}""")
        assertEquals(listOf(0, 1), live.transcript(id)!!.lines.map { it.index })
    }

    @Test
    fun `an ended recording waits as processing, and an id that is not the recorder's shape is never looked up`() {
        directory.resolve("end.json").writeText("{}")
        val live = RecordingsInProgress(recordings, store) { null }
        assertEquals(LiveMeeting.PROCESSING, live.meetings().single().state)
        assertNull(live.transcript("../$id"))
        assertNull(live.transcript("20261215-080000-deadbeef"))
    }
}
