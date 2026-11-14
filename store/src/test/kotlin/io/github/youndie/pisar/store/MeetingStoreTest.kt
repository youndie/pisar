package io.github.youndie.pisar.store

import io.github.youndie.pisar.pipeline.Diarizer
import io.github.youndie.pisar.pipeline.Recognized
import io.github.youndie.pisar.pipeline.Recognizer
import io.github.youndie.pisar.pipeline.TranscriptionPipeline
import io.github.youndie.pisar.pipeline.Turn
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Instant
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A 16 kHz mono WAV with a tone in each of [speech] (seconds). */
private fun wav(
    file: File,
    seconds: Int,
    vararg speech: ClosedFloatingPointRange<Double>,
) {
    val frames = seconds * 16_000
    val b = ByteBuffer.allocate(44 + frames * 2).order(ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(36 + frames * 2).put("WAVE".toByteArray())
    b
        .put(
            "fmt ".toByteArray(),
        ).putInt(16)
        .putShort(1)
        .putShort(1)
        .putInt(16_000)
        .putInt(32_000)
        .putShort(2)
        .putShort(16)
    b.put("data".toByteArray()).putInt(frames * 2)
    for (f in 0 until frames) {
        val t = f / 16_000.0
        b.putShort(if (speech.any { t in it }) (0.3 * sin(2 * PI * 440 * t) * 32767).toInt().toShort() else 0)
    }
    file.writeBytes(b.array())
}

/** Says "<channel> piece" with word times, so the pipeline can split and place it. */
private class Words : Recognizer {
    override val model = "test-recognizer"
    private var n = 0

    override fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ): Recognized {
        n++
        val words = listOf("piece", "$n")
        return Recognized(words.joinToString(" "), words.map { " $it" }, listOf(0.1f, 0.4f), listOf(0.2f, 0.2f))
    }

    override fun close() = Unit
}

/**
 * Speaker 0 until 2.5 s, speaker 1 after; an embedding of four numbers, the length of the audio on an axis
 * of its own for each speaker, so that the pipeline does not merge the two as one person.
 */
private class TwoVoices : Diarizer {
    override val model = "test-diarizer"

    override fun diarize(
        samples: FloatArray,
        speakers: Int?,
        progress: (Double) -> Unit,
    ) = listOf(Turn(0.0, 2.5, 0), Turn(2.5, 6.0, 1))

    override fun embed(samples: FloatArray) =
        samples.size.toFloat().let {
            if (samples.size <=
                40_000
            ) {
                floatArrayOf(1f, 2f, it, 0f)
            } else {
                floatArrayOf(1f, 2f, 0f, it)
            }
        }

    override fun close() = Unit
}

class MeetingStoreTest {
    private val root: File = Files.createTempDirectory("pisar-store").toFile()
    private val database = root.resolve("pisar.db")
    private val recording = root.resolve("recordings/20261113-101500-abcd1234")
    private val clock = { Instant.parse("2026-11-13T10:30:00Z") }

    /** A recording as the app and the pipeline leave it: meta, audio, and a transcript the pipeline wrote. */
    private fun processed(): File {
        recording.mkdirs()
        recording
            .resolve("meta.json")
            .writeText(
                """{"title":"Созвон 13 ноя, 13:15","source":"app:us.zoom.xos","microphone":"default",""" +
                    """"participants":["Аня","Борис"],"startedAt":"2026-11-13T10:15:00Z","companionProtocol":"0.1"}""",
            )
        wav(recording.resolve("call.wav"), 6, 1.0..2.0, 3.0..4.0)
        wav(recording.resolve("mic.wav"), 6, 4.6..5.2)
        TranscriptionPipeline(Words(), TwoVoices()).transcribe(recording)
        return recording
    }

    @Test
    fun `a processed meeting survives a restart and reads back segment for segment`() {
        processed()
        val written = io.github.youndie.pisar.pipeline.TranscriptionPipeline.TRANSCRIPT
        val transcript =
            kotlinx.serialization.json.Json.decodeFromString(
                io.github.youndie.pisar.pipeline.Transcript
                    .serializer(),
                recording.resolve(written).readText(),
            )
        MeetingStore.open(database, clock).use { it.import(recording) }

        MeetingStore.open(database, clock).use { store ->
            val id = recording.name
            val segments = store.segments(id)
            assertEquals(transcript.segments.size, segments.size)
            for ((stored, made) in segments.zip(transcript.segments)) {
                assertEquals(id, stored.meetingId)
                assertEquals(made.start, stored.startSeconds)
                assertEquals(made.end, stored.endSeconds)
                assertEquals(made.speaker ?: Speaker.UNATTRIBUTED, stored.speakerId)
                assertEquals(made.text, stored.text)
            }
            assertEquals(listOf("voice-1", "voice-2", "me"), segments.map { it.speakerId })
            // The owner reads as "me"; a voice nobody named reads as "unnamed".
            assertEquals(listOf("unnamed", "unnamed", "me"), segments.map { it.speakerLabel })

            val meeting = store.meeting(id)!!
            assertEquals("Созвон 13 ноя, 13:15", meeting.title)
            assertEquals(Instant.parse("2026-11-13T10:15:00Z"), meeting.startedAt)
            assertEquals(listOf("Аня", "Борис"), meeting.participants)
            assertEquals(6.0, meeting.durationSeconds, 0.01)
            assertEquals("test-recognizer", meeting.transcriptModel)
            assertEquals("test-diarizer", meeting.diarizer)
            assertEquals(listOf(meeting), store.meetings())
        }
    }

    @Test
    fun `each voice keeps its embedding, and the audio files are listed with their size`() {
        processed()
        MeetingStore.open(database, clock).use { store ->
            val id = store.import(recording)
            val voices = store.speakers(id).filter { it.id.startsWith("voice-") }
            assertEquals(listOf("voice-1", "voice-2"), voices.map { it.id })
            assertTrue(voices.all { it.embedding!!.take(2) == listOf(1f, 2f) && it.name == null })
            assertEquals(Speaker.ME, store.speakers(id).single { it.id == Speaker.ME }.name)
            val audio = store.audio(id)
            assertEquals(listOf("call", "microphone"), audio.map { it.channel })
            assertEquals(recording.resolve("call.wav").length(), audio.first().bytes)
        }
    }

    @Test
    fun `a channel moved to Ogg Opus is listed at its new path and size`() {
        processed()
        MeetingStore.open(database, clock).use { store ->
            val id = store.import(recording)
            val opus = recording.resolve("call.opus").apply { writeBytes(ByteArray(123)) }
            store.replaceAudio(id, "call", opus)
            val call = store.audio(id).single { it.channel == "call" }
            assertEquals(opus.absolutePath, call.file.absolutePath)
            assertEquals(123, call.bytes)
            assertEquals(
                recording.resolve("mic.wav").absolutePath,
                store
                    .audio(id)
                    .single {
                        it.channel == "microphone"
                    }.file.absolutePath,
            )
        }
    }

    @Test
    fun `a meeting stored once is left as it is unless it is replaced`() {
        processed()
        MeetingStore.open(database, clock).use { store ->
            store.import(recording)
            val transcript = recording.resolve("transcript.json")
            transcript.writeText(transcript.readText().replace("piece 1", "changed"))
            store.import(recording)
            assertEquals("piece 1", store.segments(recording.name).first().text)
            store.import(recording, replace = true)
            assertEquals("changed", store.segments(recording.name).first().text)
            assertEquals(1, store.meetings().size)
        }
    }

    @Test
    fun `a speech segment with no voice is the unattributed speaker`() {
        processed()
        val transcript = recording.resolve("transcript.json")
        transcript.writeText(transcript.readText().replaceFirst("\"speaker\":\"voice-1\"", "\"speaker\":null"))
        MeetingStore.open(database, clock).use { store ->
            val first = store.segments(store.import(recording)).first()
            assertEquals(Speaker.UNATTRIBUTED, first.speakerId)
            assertNull(first.speakerName)
        }
    }

    @Test
    fun `a recording that is not processed yet is refused`() {
        processed()
        recording.resolve("transcript.json").delete()
        MeetingStore.open(database, clock).use { store ->
            assertFailsWith<StoreException> { store.import(recording) }
            assertTrue(store.meetings().isEmpty())
        }
    }

    @Test
    fun `the schema is made once, and a store newer than the app is not opened`() {
        MeetingStore.open(database, clock).use { assertEquals(4, it.schemaVersion) }
        MeetingStore.open(database, clock).use { assertEquals(4, it.schemaVersion) }
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { c ->
            c.createStatement().use { it.execute("PRAGMA user_version = 99") }
        }
        assertFailsWith<IllegalStateException> { MeetingStore.open(database, clock) }
    }

    /** What B-21 and RQ9 build on: the driver's own SQLite has FTS5 (research §1.5). */
    @Test
    fun `the driver's SQLite is built with FTS5`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { c ->
            c.createStatement().use { s ->
                s.execute("CREATE VIRTUAL TABLE t USING fts5(text)")
                s.execute("INSERT INTO t VALUES ('переносим релиз на пятницу')")
                s.executeQuery("SELECT count(*) FROM t WHERE t MATCH 'релиз'").use { assertEquals(1, it.getInt(1)) }
            }
        }
    }
}
