package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.pipeline.LivePiece
import io.github.youndie.pisar.pipeline.LiveTranscription
import io.github.youndie.pisar.pipeline.Recognized
import io.github.youndie.pisar.pipeline.Recognizer
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

private class Words : Recognizer {
    override val model = "words"

    @Volatile
    var closed = false

    override fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ) = Recognized("слово")

    override fun close() {
        closed = true
    }
}

/** A recording that writes one second of tone between two of silence into `call.wav`, as the recorder does. */
private class OneWord(
    override val directory: File,
) : RecordingHandle {
    private val rate = 16_000
    private val writer = WavWriter(directory.resolve("call.wav"), rate, 1)
    override val ended = CompletableFuture<RecordingEnd>()

    init {
        writer.write(FloatArray(rate))
        writer.write(FloatArray(rate) { (0.3 * sin(2 * PI * 440 * it / rate)).toFloat() })
        writer.write(FloatArray(rate))
    }

    override fun stop(): RecordingEnd {
        writer.close()
        return RecordingEnd(directory, "stopped", writer.frames, 0, 0).also(ended::complete)
    }

    override fun describe(
        title: String,
        participants: List<String>,
    ) = Unit
}

private class OneWordStarter(
    private val directory: File,
) : RecordingStarter {
    var handle: OneWord? = null

    override fun start(
        source: String,
        title: String,
        microphone: String,
        participants: List<String>,
        onEvent: (ControlMessage) -> Unit,
        onLevel: (Levels) -> Unit,
    ): RecordingHandle = OneWord(directory).also { handle = it }
}

class LiveRecordingTest {
    private val directory: File = Files.createTempDirectory("pisar-live-recording").toFile()

    @Test
    fun `with the setting off the recording is the recorder's own, and no model is made`() {
        val recorder = OneWordStarter(directory)
        var made = 0
        val starter =
            LiveRecordingStarter(recorder, { false }) {
                made++
                null
            }
        val handle = starter.start("zoom", "Созвон")
        assertSame<RecordingHandle?>(recorder.handle, handle)
        handle.stop()
        assertEquals(0, made)
        assertFalse(directory.resolve(LivePiece.FILE).exists())
    }

    @Test
    fun `with it on, the recording ends only after its last piece is on disk and the model is released`() {
        val words = Words()
        val starter =
            LiveRecordingStarter(OneWordStarter(directory), { true }) {
                LiveTranscription(it.directory, { words }, LiveRecordingStarter.offset(it), pollMillis = 20)
            }
        val handle = starter.start("zoom", "Созвон")
        val end = handle.stop()

        assertEquals("stopped", end.reason)
        assertTrue(words.closed, "the model is released before stop returns")
        assertEquals(listOf("слово"), LivePiece.read(directory).map { it.text })
        assertSame<RecordingEnd>(end, handle.ended.get(5, TimeUnit.SECONDS))
    }
}
