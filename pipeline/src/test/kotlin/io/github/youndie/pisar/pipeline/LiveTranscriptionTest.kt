package io.github.youndie.pisar.pipeline

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Answers with words made from the samples themselves: the same samples, the same text, wherever heard. */
private class SampleRecognizer : Recognizer {
    override val model = "samples"
    var calls = 0

    override fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ): Recognized {
        calls++
        val sum = samples.sumOf { it.toDouble() * it }
        val words = listOf("n${samples.size}", "e${(sum * 1000).toLong()}")
        return Recognized(
            words.joinToString(" "),
            words.map { " $it" },
            listOf(0.1f, 0.3f),
            listOf(0.1f, 0.1f),
        )
    }

    override fun close() = Unit
}

/** A WAV written as the recorder writes it (B-14): a header that claims no data, then frames as they come. */
private class GrowingWav(
    file: File,
    private val rate: Int,
    private val channels: Int,
) : AutoCloseable {
    private val out = RandomAccessFile(file, "rw")

    init {
        out.setLength(0)
        out.write(
            ByteBuffer
                .allocate(44)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray())
                .putInt(36)
                .put("WAVE".toByteArray())
                .put("fmt ".toByteArray())
                .putInt(16)
                .putShort(1)
                .putShort(channels.toShort())
                .putInt(rate)
                .putInt(rate * channels * 2)
                .putShort((channels * 2).toShort())
                .putShort(16)
                .put("data".toByteArray())
                .putInt(0)
                .array(),
        )
    }

    fun write(
        from: Int,
        count: Int,
        sample: (Int, Int) -> Float,
    ) {
        val b = ByteBuffer.allocate(count * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (f in from until from + count) {
            for (c in 0 until channels) b.putShort((sample(f, c).coerceIn(-1f, 1f) * 32767).toInt().toShort())
        }
        out.write(b.array())
    }

    override fun close() = out.close()
}

class LiveTranscriptionTest {
    private val recording: File = Files.createTempDirectory("pisar-live").toFile()
    private val callRate = 48_000
    private val micRate = 16_000
    private val seconds = 12
    private val call = bursts(callRate, 1.0..2.0, 3.0..4.0, 6.0..9.5)
    private val mic = bursts(micRate, 4.5..5.5, 10.0..11.0)

    /** Writes both channels in tenths of a second, at [pace] times real time, while [live] reads them. */
    private fun record(live: LiveTranscription?) {
        live?.start()
        GrowingWav(recording.resolve("call.wav"), callRate, 2).use { c ->
            GrowingWav(recording.resolve("mic.wav"), micRate, 1).use { m ->
                for (tenth in 0 until seconds * 10) {
                    c.write(tenth * callRate / 10, callRate / 10, call)
                    m.write(tenth * micRate / 10, micRate / 10, mic)
                    if (live != null) Thread.sleep(5)
                }
            }
        }
        recording
            .resolve("end.json")
            .writeText(
                "{\"reason\":\"stopped\",\"firstHostTimeNanos\":{\"call\":1000000000,\"microphone\":1250000000}}",
            )
    }

    @Test
    fun `pieces recognized during the call are kept after stop, and the transcript is the one made without them`() {
        val heard = CopyOnWriteArrayList<LivePiece>()
        val liveRecognizer = SampleRecognizer()
        val live =
            LiveTranscription(
                recording,
                { liveRecognizer },
                offset = { if (it == Channel.Microphone) 0.25 else 0.0 },
                onPiece = { heard += it },
                pollMillis = 20,
            )
        record(live)
        assertTrue(live.finish(30_000), "the live layer finished: ${live.failed}")

        // Five regions: three on the call, two on the microphone, each recognized once, during the call.
        assertEquals(5, heard.size, "$heard")
        assertEquals(5, liveRecognizer.calls)
        assertEquals(heard.toList(), LivePiece.read(recording))
        val log = recording.resolve(LivePiece.LOG).readLines()
        assertEquals(5, log.size)
        val words = heard.flatMap { it.text.split(' ') }
        assertTrue(log.none { line -> "\"text\"" in line || words.any { it in line } }, "no text in the log")
        // The microphone's 4.5 s is 4.75 s on the call's clock.
        val micFirst = heard.filter { it.channel == Channel.Microphone }.minBy { it.start }
        assertTrue(micFirst.start in 4.5..4.75, "$micFirst")

        val after = SampleRecognizer()
        val withLive = TranscriptionPipeline(after).transcribe(recording)
        assertEquals(0, after.calls, "every region was taken from the live layer")
        assertEquals(5, withLive.liveReused)

        recording.resolve(LivePiece.FILE).delete()
        val without = TranscriptionPipeline(SampleRecognizer()).transcribe(recording)
        assertEquals(without.segments, withLive.segments)
        assertEquals(0, without.liveReused)
    }

    @Test
    fun `the progress file never runs ahead of a piece still to be written, and ends at the recording's end`() {
        val slow =
            object : Recognizer by SampleRecognizer() {
                override fun recognize(
                    samples: FloatArray,
                    sampleRate: Int,
                ): Recognized {
                    Thread.sleep(60)
                    return SampleRecognizer().recognize(samples, sampleRate)
                }
            }
        val live = LiveTranscription(recording, { slow }, pollMillis = 5)
        // What a reader sees: the progress first, then the pieces, so the pieces are never older than it.
        val seen = CopyOnWriteArrayList<Pair<LiveProgress, List<LivePiece>>>()
        val watching = AtomicBoolean(true)
        val watcher =
            Thread {
                while (watching.get()) {
                    LiveProgress.read(recording)?.let { seen += it to LivePiece.read(recording) }
                    Thread.sleep(1)
                }
            }.apply { start() }
        record(live)
        assertTrue(live.finish(30_000), "the live layer finished: ${live.failed}")
        watching.set(false)
        watcher.join()

        val pieces = LivePiece.read(recording)
        assertEquals(5, pieces.size)
        assertTrue(seen.size > 10, "the watcher saw the progress move: ${seen.size}")
        for ((progress, read) in seen) {
            for (channel in Channel.entries) {
                val done = if (channel == Channel.Call) progress.call else progress.microphone
                val missing = pieces.filter { it.channel == channel && it.start < done && it !in read }
                assertEquals(listOf(), missing, "$channel done to $done before these were written")
            }
        }
        assertTrue(seen.any { it.first.call in 1.0..11.0 }, "progress moved during the recording")
        val last = LiveProgress.read(recording)
        assertEquals(seconds.toDouble(), last?.call ?: 0.0, 0.05)
        assertEquals(seconds.toDouble(), last?.microphone ?: 0.0, 0.05)
    }

    @Test
    fun `a region the live layer cut differently, or another model's text, is recognized again`() {
        val live = LiveTranscription(recording, { SampleRecognizer() }, pollMillis = 20)
        record(live)
        assertTrue(live.finish(30_000))
        val pieces = LivePiece.read(recording)
        val file = recording.resolve(LivePiece.FILE)
        file.writeText(
            pieces
                .mapIndexed { i, p ->
                    when (i) {
                        0 -> p.copy(firstFrame = p.firstFrame + 1, text = "wrong")
                        1 -> p.copy(model = "parakeet", text = "wrong")
                        else -> p
                    }
                }.joinToString(
                    "",
                ) {
                    kotlinx.serialization.json.Json
                        .encodeToString(LivePiece.serializer(), it) + "\n"
                } +
                // What a crash leaves: a line cut short.
                "{\"channel\":\"call\",\"firstFr",
        )
        assertEquals(pieces.size, LivePiece.read(recording).size)

        val again = SampleRecognizer()
        val transcript = TranscriptionPipeline(again).transcribe(recording)
        assertEquals(2, again.calls)
        assertEquals(pieces.size - 2, transcript.liveReused)
        file.delete()
        assertEquals(TranscriptionPipeline(SampleRecognizer()).transcribe(recording).segments, transcript.segments)
        assertTrue(transcript.segments.none { "wrong" in it.text })
    }
}
