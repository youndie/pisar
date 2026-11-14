package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.ProtocolVersion
import io.github.youndie.pisar.app.companion.WireFrame
import io.github.youndie.pisar.app.companion.WireReader
import io.github.youndie.pisar.app.companion.encoded
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The data size the header claims, and the bytes after the header. */
private fun wav(file: File): Pair<Int, Long> {
    val header = ByteBuffer.wrap(file.readBytes(), 0, 44).order(ByteOrder.LITTLE_ENDIAN)
    return header.getInt(40) to (file.length() - 44)
}

class RecorderTest {
    private val root: File = Files.createTempDirectory("pisar-recorder").toFile()

    @Test
    fun `each channel's first host time goes into end_json, so the pipeline can line them up`() {
        val companion =
            FakeCompanion(
                listOf(
                    frame(AudioFrame.Channel.Call, 0, 160),
                    frame(AudioFrame.Channel.Microphone, 1600, 160),
                    frame(AudioFrame.Channel.Call, 160, 160),
                ),
            )
        val end = Recorder(root, { companion }).start("system", "Clocks").also { Thread.sleep(200) }.stop()
        assertTrue(
            end.directory
                .resolve("end.json")
                .readText()
                .contains("\"firstHostTimeNanos\":{\"call\":0,\"microphone\":100000000}"),
        )
    }

    @Test
    fun `a recording writes both channels and says it was stopped`() {
        val companion =
            FakeCompanion(
                listOf(
                    frame(AudioFrame.Channel.Call, 0, 160, channels = 2),
                    frame(AudioFrame.Channel.Microphone, 0, 160),
                    frame(AudioFrame.Channel.Call, 160, 160, channels = 2),
                ),
            )
        val recording =
            Recorder(
                root,
                { companion },
            ).start("app:us.zoom.xos", "Release sync", participants = listOf("Аня", "Борис"))
        Thread.sleep(200)
        val end = recording.stop()

        assertEquals("stopped", end.reason)
        assertEquals(320, end.callFrames)
        assertEquals(160, end.microphoneFrames)
        assertEquals(0, end.gaps)
        assertEquals(320 * 2 * 2 to 320L * 2 * 2, wav(end.directory.resolve("call.wav")))
        assertEquals(160 * 2 to 160L * 2, wav(end.directory.resolve("mic.wav")))
        assertTrue(
            end.directory
                .resolve("meta.json")
                .readText()
                .contains("\"title\":\"Release sync\""),
        )
        assertTrue(
            end.directory
                .resolve("meta.json")
                .readText()
                .contains("\"participants\":[\"Аня\",\"Борис\"]"),
        )
        assertTrue(
            end.directory
                .resolve("end.json")
                .readText()
                .contains("\"reason\":\"stopped\""),
        )
    }

    @Test
    fun `a gap is kept as silence of its length and listed`() {
        val companion =
            FakeCompanion(
                listOf(
                    frame(AudioFrame.Channel.Call, 0, 160),
                    frame(AudioFrame.Channel.Call, 960, 160), // 800 frames missing: 50 ms at 16 kHz
                ),
            )
        val end = Recorder(root, { companion }).start("system", "Gappy").also { Thread.sleep(200) }.stop()

        assertEquals(1, end.gaps)
        assertEquals(160 + 800 + 160L, end.callFrames)
        val gap =
            end.directory
                .resolve("gaps.jsonl")
                .readLines()
                .single()
        assertTrue(
            gap.contains("\"atSample\":160") && gap.contains("\"missingFrames\":800") &&
                gap.contains("\"missingMs\":50.0"),
            gap,
        )
    }

    @Test
    fun `a companion that dies leaves playable files and the reason`() {
        val companion = FakeCompanion(listOf(frame(AudioFrame.Channel.Call, 0, 160)), dieAfterFrames = true)
        val recording = Recorder(root, { companion }).start("system", "Crash")
        val end = recording.ended.get(5, TimeUnit.SECONDS)

        assertEquals("companion_exited", end.reason)
        assertEquals(160 * 2 to 160L * 2, wav(end.directory.resolve("call.wav")))
        assertTrue(companion.destroyed)
    }

    @Test
    fun `a refused start leaves no recording behind`() {
        val companion = FakeCompanion(emptyList(), refuseStart = true)
        val error = assertFailsWith<CompanionException> { Recorder(root, { companion }).start("system", "Refused") }
        assertEquals("capture_failed", error.code)
        assertFalse(
            root
                .resolve("recordings")
                .listFiles()
                .orEmpty()
                .any(),
        )
    }

    @Test
    fun `a companion of another major version is refused`() {
        val companion = FakeCompanion(emptyList(), version = ProtocolVersion(ProtocolVersion.CURRENT.major + 1, 0))
        val error = assertFailsWith<CompanionException> { Recorder(root, { companion }).start("system", "Old") }
        assertEquals("version", error.code)
    }

    @Test
    fun `the companion's events are kept with the recording`() {
        val companion =
            FakeCompanion(
                listOf(frame(AudioFrame.Channel.Call, 0, 160, level = 0f), frame(AudioFrame.Channel.Call, 160, 160)),
                events = listOf(ControlMessage.silent("call", 10_000_000_000)),
            )
        val end = Recorder(root, { companion }).start("system", "Quiet").also { Thread.sleep(200) }.stop()
        val event =
            end.directory
                .resolve("events.jsonl")
                .readLines()
                .single()
        assertTrue(
            event.startsWith("{\"at\":") && event.contains("\"type\":\"silent\"") &&
                event.contains("\"channel\":\"call\""),
            event,
        )
    }

    @Test
    fun `a call that never had a level stores no meeting`() {
        val companion =
            FakeCompanion(
                listOf(
                    frame(AudioFrame.Channel.Call, 0, 160, level = 0f),
                    frame(AudioFrame.Channel.Microphone, 0, 160),
                ),
            )
        val end = Recorder(root, { companion }).start("system", "Denied").also { Thread.sleep(200) }.stop()
        assertEquals(RecordingEnd.DISCARDED_SILENT, end.reason)
        assertFalse(end.stored)
        assertFalse(end.directory.exists())
    }

    @Test
    fun `a discarded call still leaves its line in the journal, with the source and a call peak of zero`() {
        val companion =
            FakeCompanion(
                listOf(
                    frame(AudioFrame.Channel.Call, 0, 160, level = 0f),
                    frame(AudioFrame.Channel.Microphone, 0, 160),
                ),
            )
        Recorder(root, { companion }).start("app:com.google.Chrome.helper", "Denied").also { Thread.sleep(200) }.stop()
        val line = root.resolve(JOURNAL).readLines().single()
        assertTrue(
            line.contains("\"source\":\"app:com.google.Chrome.helper\"") && line.contains("\"stored\":false") &&
                line.contains("\"callPeak\":0.0") && line.contains("\"callFrames\":160") &&
                !line.contains("\"microphonePeak\":0.0"),
            line,
        )
    }

    @Test
    fun `one audible buffer keeps the meeting`() {
        val companion =
            FakeCompanion(
                listOf(
                    frame(AudioFrame.Channel.Call, 0, 160, level = 0f),
                    frame(AudioFrame.Channel.Call, 160, 160, level = 0.001f),
                ),
            )
        val end = Recorder(root, { companion }).start("system", "Faint").also { Thread.sleep(200) }.stop()
        assertEquals("stopped", end.reason)
        assertTrue(end.directory.resolve("call.wav").exists())
    }

    @Test
    fun `both levels follow their channel's frames and fall when the sound stops`() {
        // 10 ms frames: the call loud for 150 ms, then flat; the microphone at a quarter throughout.
        val call =
            (0 until 40).map {
                frame(
                    AudioFrame.Channel.Call,
                    it * 160L,
                    160,
                    level =
                        if (it <
                            15
                        ) {
                            0.5f
                        } else {
                            0f
                        },
                )
            }
        val mic = (0 until 40).map { frame(AudioFrame.Channel.Microphone, it * 160L, 160, level = 0.25f) }
        val companion = FakeCompanion(call.zip(mic).flatMap { (c, m) -> listOf(c, m) })
        val levels = java.util.concurrent.CopyOnWriteArrayList<Levels>()
        val recording = Recorder(root, { companion }).start("system", "Levels", onLevel = { levels += it })
        Thread.sleep(200)
        recording.stop()
        // Each reading carries both channels, the other one as last measured.
        val calls = levels.mapNotNull { it.call }
        assertEquals(0.5f, calls.first(), "$levels")
        assertEquals(0f, calls.last(), "$levels")
        assertEquals(setOf(0.25f), levels.mapNotNull { it.microphone }.toSet())
    }

    @Test
    fun `a title edited while recording is meta_json's title when it ends`() {
        val companion = FakeCompanion(listOf(frame(AudioFrame.Channel.Call, 0, 160)))
        val recording = Recorder(root, { companion }).start("app:us.zoom.xos", "Созвон 13 ноя, 10:00")
        val before = WireFrame.json.parseToJsonElement(recording.directory.resolve("meta.json").readText()).jsonObject
        recording.describe("Планёрка", listOf("Аня", "Борис"))
        val end = recording.stop()
        val meta = WireFrame.json.parseToJsonElement(end.directory.resolve("meta.json").readText()).jsonObject
        assertEquals("\"Планёрка\"", meta["title"].toString())
        assertEquals("[\"Аня\",\"Борис\"]", meta["participants"].toString())
        assertEquals(before - "title" - "participants", meta - "title" - "participants")
        assertEquals(listOf("meta.json"), end.directory.list()!!.filter { it.contains("meta") })
    }

    @Test
    fun `an edit after the end changes nothing, and brings back no discarded directory`() {
        val heard =
            Recorder(
                root,
                { FakeCompanion(listOf(frame(AudioFrame.Channel.Call, 0, 160))) },
            ).start("system", "Kept")
        val kept = heard.stop()
        val text = kept.directory.resolve("meta.json").readText()
        heard.describe("Late", emptyList())
        assertEquals(text, kept.directory.resolve("meta.json").readText())

        val flat =
            Recorder(root, {
                FakeCompanion(listOf(frame(AudioFrame.Channel.Call, 0, 160, level = 0f)))
            }).start("system", "Flat")
        val gone = flat.stop()
        assertEquals(RecordingEnd.DISCARDED_SILENT, gone.reason)
        flat.describe("Late", emptyList())
        assertFalse(gone.directory.exists())
    }
}
