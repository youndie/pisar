package io.github.youndie.pisar.pipeline

import java.io.File
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The diarizer's models on a public meeting, when both are there: the AMI meeting `ES2004a` and its
 * reference from the B-34 pre-run, in the research cache. Skipped without them.
 */
class WeSpeakerTest {
    private val cache = File(System.getProperty("user.home"), ".cache/pisar-research")
    private val models = ModelStore(System.getenv("PISAR_MODELS")?.let(::File) ?: cache.resolve("models"))
    private val meeting = cache.resolve("ami/ES2004a.wav")
    private val reference = cache.resolve("ami/ES2004a.rttm")

    private fun ready() =
        models.isInstalled(ModelManifest.pyannoteSegmentation) && models.isInstalled(ModelManifest.wespeaker) &&
            meeting.isFile && reference.isFile

    private fun diarizer() =
        SherpaDiarizer(
            models.file(ModelManifest.pyannoteSegmentation, "model.int8.onnx"),
            models.file(
                ModelManifest.wespeaker,
                ModelManifest.wespeaker.files
                    .single()
                    .name,
            ),
            ModelManifest.wespeaker,
            threshold = WESPEAKER_THRESHOLD,
        )

    /** The reference's turns of one speaker, longest first. */
    private fun turns(speaker: String) =
        reference
            .readLines()
            .map { it.split(' ') }
            .filter { it[7] == speaker }
            .map { it[3].toDouble() to it[3].toDouble() + it[4].toDouble() }
            .sortedByDescending { it.second - it.first }

    private fun cosine(
        a: FloatArray,
        b: FloatArray,
    ): Double {
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        return dot / sqrt(na * nb)
    }

    @Test
    fun `one speaker's two turns are nearer each other than another speaker's`() {
        if (!ready()) return
        val audio = PcmWav(meeting).use { it.mono(0, it.frames.toInt()) }

        fun clip(turn: Pair<Double, Double>) =
            audio.copyOfRange((turn.first * 16_000).toInt(), (turn.second * 16_000).toInt())
        diarizer().use { d ->
            val (a1, a2) = turns("MEO015").take(2).map { d.embed(clip(it)) }
            val b = d.embed(clip(turns("FEE013").first()))
            assertTrue(cosine(a1, a2) > cosine(a1, b), "same ${cosine(a1, a2)}, other ${cosine(a1, b)}")
        }
    }

    @Test
    fun `the first ninety seconds are diarized into turns inside them`() {
        if (!ready()) return
        val audio = PcmWav(meeting).use { it.mono(0, 90 * 16_000) }
        val turns = diarizer().use { it.diarize(audio, speakers = null) }
        assertTrue(turns.isNotEmpty())
        assertTrue(turns.all { it.start >= 0 && it.end <= 90.5 && it.end > it.start })
    }

    @Test
    fun `a number of speakers given is the number of voices found`() {
        if (!ready()) return
        val audio = PcmWav(meeting).use { it.mono(0, 90 * 16_000) }
        // Two people speak in the first ninety seconds; one and three are numbers the threshold would not find.
        diarizer().use { d ->
            for (n in listOf(1, 3)) {
                val found = d.diarize(audio, speakers = n).map { it.speaker }.toSet()
                assertTrue(found.size == n, "asked for $n, found $found")
            }
        }
    }
}
