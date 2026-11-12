package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.ProtocolVersion
import io.github.youndie.pisar.app.companion.WireFrame
import io.github.youndie.pisar.app.companion.WireReader
import io.github.youndie.pisar.app.companion.encoded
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

/**
 * A companion in a thread, speaking the protocol over pipes: on `start` it answers `started` and
 * sends [frames]; on `stop`, `stopped`. [dieAfterFrames] makes it close its stdout instead, as a crash.
 */
private class FakeCompanion(
    private val frames: List<AudioFrame>,
    private val version: ProtocolVersion = ProtocolVersion.CURRENT,
    private val refuseStart: Boolean = false,
    private val dieAfterFrames: Boolean = false,
    private val events: List<ControlMessage> = emptyList(),
) : CompanionProcess {
    private val appToCompanion = PipedInputStream(1 shl 20)
    private val companionToApp = PipedOutputStream()
    override val stdin: OutputStream = PipedOutputStream(appToCompanion)
    override val stdout: InputStream = PipedInputStream(companionToApp, 1 shl 20)
    var destroyed = false

    init {
        thread(isDaemon = true) {
            val reader = WireReader()
            val buffer = ByteArray(4096)

            fun send(frame: WireFrame) = companionToApp.write(frame.encoded())
            while (true) {
                val n =
                    try {
                        appToCompanion.read(buffer)
                    } catch (e: java.io.IOException) {
                        -1 // the app closed its end: a fake companion just stops
                    }
                if (n < 0) break
                for (frame in reader.feed(buffer.copyOf(n))) {
                    val m = (frame as WireFrame.Control).message
                    when (m.type) {
                        "hello" -> {
                            send(WireFrame.Control(ControlMessage.companionHello(version)))
                        }

                        "start" -> {
                            if (refuseStart) {
                                send(
                                    WireFrame.Control(
                                        ControlMessage.error("capture_failed", "no permission", id = m.id),
                                    ),
                                )
                            } else {
                                send(WireFrame.Control(ControlMessage.started(m.id!!)))
                                frames.forEach { send(WireFrame.Audio(it)) }
                                events.forEach { send(WireFrame.Control(it)) }
                                if (dieAfterFrames) {
                                    companionToApp.close()
                                    return@thread
                                }
                            }
                        }

                        "stop" -> {
                            send(WireFrame.Control(ControlMessage.stopped(m.id!!)))
                        }
                    }
                }
            }
            companionToApp.close()
        }
    }

    override fun destroy() {
        destroyed = true
    }
}

private fun frame(
    channel: AudioFrame.Channel,
    first: Long,
    frames: Int,
    channels: Int = 1,
    level: Float = 0.5f,
) = AudioFrame(channel, 16_000, channels, first, first * 62_500, FloatArray(frames * channels) { level })

/** The data size the header claims, and the bytes after the header. */
private fun wav(file: File): Pair<Int, Long> {
    val header = ByteBuffer.wrap(file.readBytes(), 0, 44).order(ByteOrder.LITTLE_ENDIAN)
    return header.getInt(40) to (file.length() - 44)
}

class RecorderTest {
    private val root: File = Files.createTempDirectory("pisar-recorder").toFile()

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
        val recording = Recorder(root, { companion }).start("app:us.zoom.xos", "Release sync")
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
                listOf(frame(AudioFrame.Channel.Call, 0, 160, level = 0f)),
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
}
