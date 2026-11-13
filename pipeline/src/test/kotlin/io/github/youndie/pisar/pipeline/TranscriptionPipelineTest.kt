package io.github.youndie.pisar.pipeline

import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Answers each piece with its number, or with nothing on the rates in [deafTo]. */
private class FakeRecognizer(
    private val deafTo: Set<Int> = emptySet(),
) : Recognizer {
    override val model = "fake"
    val heard = mutableListOf<Pair<Int, Int>>()

    override fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ): Recognized {
        heard += sampleRate to samples.size
        if (sampleRate in deafTo) return Recognized("  ")
        return Recognized("piece ${heard.size}", tokenStarts = listOf(0.1f, 0.4f))
    }

    override fun close() = Unit
}

class TranscriptionPipelineTest {
    private val recording: File = Files.createTempDirectory("pisar-recording").toFile()

    /** The call at 48 kHz stereo with speech at 1–2 s and 3–4 s; the microphone at 16 kHz with 2–2.5 s. */
    private fun record(micStartsLaterBy: Long = 500_000_000) {
        writeWav(recording.resolve("call.wav"), 48_000, 2, 6 * 48_000, sample = bursts(48_000, 1.0..2.0, 3.0..4.0))
        writeWav(recording.resolve("mic.wav"), 16_000, 1, 6 * 16_000, sample = bursts(16_000, 2.0..2.5))
        recording
            .resolve("end.json")
            .writeText(
                "{\"reason\":\"stopped\",\"firstHostTimeNanos\":{\"call\":1000000000,\"microphone\":${1_000_000_000 + micStartsLaterBy}}}",
            )
    }

    @Test
    fun `each channel's speech becomes segments on the call's clock, and the transcript is written beside the audio`() {
        record()
        val recognizer = FakeRecognizer()
        val reported = mutableListOf<Double>()
        val transcript =
            TranscriptionPipeline(recognizer).transcribe(recording) { stage, f ->
                assertEquals(PipelineStage.Transcription, stage)
                reported += f
            }

        assertEquals(listOf(Channel.Call, Channel.Microphone, Channel.Call), transcript.segments.map { it.channel })
        val (first, mic, second) = transcript.segments
        // Speech from 1.0 s, kept 0.2 s ahead, and the first token 0.1 s into the piece.
        assertTrue(first.start in 0.85..1.0, "$first")
        assertTrue(first.end in 2.0..2.3, "$first")
        assertTrue(second.start in 2.85..3.0, "$second")
        // The microphone's 2.0 s is 2.5 s on the call's clock: it started half a second later.
        assertTrue(mic.start in 2.35..2.5, "$mic")
        assertTrue(mic.end in 3.0..3.3, "$mic")
        assertEquals(listOf(48_000, 16_000, 48_000).sorted(), recognizer.heard.map { it.first }.sorted())
        assertEquals(6.0, transcript.audioSeconds, 0.01)
        assertEquals("fake", transcript.model)

        assertEquals(0.0, reported.first())
        assertEquals(1.0, reported.last())
        assertTrue(reported.zipWithNext().all { (a, b) -> b >= a })

        val written = Json.decodeFromString(Transcript.serializer(), recording.resolve("transcript.json").readText())
        assertEquals(transcript, written)
    }

    @Test
    fun `a piece the recognizer hears nothing in is no segment`() {
        record()
        val transcript = TranscriptionPipeline(FakeRecognizer(deafTo = setOf(16_000))).transcribe(recording)
        assertEquals(listOf(Channel.Call, Channel.Call), transcript.segments.map { it.channel })
    }

    @Test
    fun `a recording with no host times takes its channels as starting together`() {
        record()
        recording.resolve("end.json").delete()
        val mic =
            TranscriptionPipeline(FakeRecognizer()).transcribe(recording).segments.single {
                it.channel ==
                    Channel.Microphone
            }
        assertTrue(mic.start in 1.85..2.0, "$mic")
    }

    @Test
    fun `a silent recording is an empty transcript`() {
        writeWav(recording.resolve("call.wav"), 48_000, 2, 48_000) { _, _ -> 0f }
        val recognizer = FakeRecognizer()
        val transcript = TranscriptionPipeline(recognizer).transcribe(recording)
        assertTrue(transcript.segments.isEmpty())
        assertTrue(recognizer.heard.isEmpty())
    }
}
