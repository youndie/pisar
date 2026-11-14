package io.github.youndie.pisar.pipeline

import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Answers each piece "piece <n>", two words 0.1 s and 0.4 s into it, 0.2 s each; with nothing on the
 * rates in [deafTo]; with [always] instead, when given — the same words everywhere, as an echo.
 */
private class FakeRecognizer(
    private val deafTo: Set<Int> = emptySet(),
    private val always: String? = null,
) : Recognizer {
    override val model = "fake"
    val heard = mutableListOf<Pair<Int, Int>>()

    override fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ): Recognized {
        heard += sampleRate to samples.size
        if (sampleRate in deafTo) return Recognized("  ")
        val words = (always ?: "piece ${heard.size}").split(' ')
        return Recognized(
            text = words.joinToString(" "),
            tokens = words.map { " $it" },
            tokenStarts = words.indices.map { 0.1f + 0.3f * it },
            tokenDurations = words.map { 0.2f },
        )
    }

    override fun close() = Unit
}

/**
 * Speaker 7 until 2.5 s, speaker 2 after; an embedding that is the number of samples it was given, on an
 * axis of its own for each speaker's length, so that the two do not sound alike and stay apart.
 */
private class FakeDiarizer : Diarizer {
    override val model = "fake-diarizer"
    var samples = 0
    var speakers: Int? = -1

    override fun diarize(
        samples: FloatArray,
        speakers: Int?,
        progress: (Double) -> Unit,
    ): List<Turn> {
        this.samples = samples.size
        this.speakers = speakers
        progress(0.5)
        return listOf(Turn(2.5, 6.0, 2), Turn(0.0, 2.5, 7))
    }

    override fun embed(samples: FloatArray) =
        samples.size.toFloat().let { if (samples.size <= 40_000) floatArrayOf(it, 0f) else floatArrayOf(0f, it) }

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
        // Speech from 1.0 s, kept 0.2 s ahead, the first word 0.1 s into the piece and the last ending 0.6 s in.
        assertTrue(first.start in 0.85..1.0, "$first")
        assertTrue(first.end in 1.35..1.5, "$first")
        assertTrue(second.start in 2.85..3.0, "$second")
        // The microphone's 2.0 s is 2.5 s on the call's clock: it started half a second later.
        assertTrue(mic.start in 2.35..2.5, "$mic")
        assertTrue(mic.end in 2.85..3.0, "$mic")
        // The microphone is the owner; without a diarizer the call's voices are nobody's yet.
        assertEquals(listOf(null, TranscriptSegment.ME, null), transcript.segments.map { it.speaker })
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
    fun `the call's voices come from the diarizer, which is not told the participants' count`() {
        record()
        recording.resolve("meta.json").writeText("{\"title\":\"t\",\"participants\":[\"Аня\",\"Борис\"]}")
        val diarizer = FakeDiarizer()
        val stages = mutableListOf<Pair<PipelineStage, Double>>()
        val transcript =
            TranscriptionPipeline(FakeRecognizer(), diarizer).transcribe(recording) { s, f ->
                stages +=
                    s to f
            }

        // Told two, the clusterer gave a place to a crumb and merged host and guest (B-06): never told.
        assertEquals(null, diarizer.speakers)
        assertEquals(6 * 16_000, diarizer.samples) // the 48 kHz call, at the diarizer's 16 kHz
        assertEquals(listOf("voice-1", TranscriptSegment.ME, "voice-2"), transcript.segments.map { it.speaker })
        assertEquals(listOf("voice-1" to 2.5, "voice-2" to 3.5), transcript.voices.map { it.id to it.seconds })
        assertEquals(listOf(listOf(40_000f, 0f), listOf(0f, 56_000f)), transcript.voices.map { it.embedding })
        assertEquals("fake-diarizer", transcript.diarizer)
        assertEquals(
            listOf(Progress.UNMEASURED, 0.5, 1.0),
            stages
                .filter {
                    it.first == PipelineStage.Diarization
                }.map { it.second },
        )
        assertTrue(PipelineStage.Diarization in transcript.stageSeconds)
    }

    @Test
    fun `with no participants expected the diarizer finds the number of voices itself`() {
        record()
        val diarizer = FakeDiarizer()
        TranscriptionPipeline(FakeRecognizer(), diarizer).transcribe(recording)
        assertEquals(null, diarizer.speakers)
    }

    @Test
    fun `the microphone's echo of the call is no segment of the owner's`() {
        record()
        val transcript = TranscriptionPipeline(FakeRecognizer(always = "we ship it")).transcribe(recording)
        assertEquals(1, transcript.echoDropped)
        assertTrue(transcript.segments.none { it.channel == Channel.Microphone })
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
