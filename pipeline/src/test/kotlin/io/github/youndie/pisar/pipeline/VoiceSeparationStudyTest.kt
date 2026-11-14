package io.github.youndie.pisar.pipeline

import java.io.File
import kotlin.math.sqrt
import kotlin.test.Test

/**
 * B-06's study of why a two-hour podcast's host and guest came out as one voice, run by hand on the
 * owner's recording, which is not committed:
 * `STUDY_WAV=<excerpt call.wav> STUDY_MODELS=<models dir> ./gradlew :pipeline:test --tests '*VoiceSeparationStudy*'`.
 * The reference is the excerpt's unambiguous stretches, marked from the transcript's text (who asks, who
 * answers), not by ear. Results go to docs/research/rq4/.
 */
class VoiceSeparationStudyTest {
    private val host = listOf(3.4 to 69.8, 321.3 to 322.7)
    private val guest =
        listOf(
            160.7 to 182.9,
            184.5 to 202.1,
            202.2 to 212.5,
            214.6 to 228.6,
            228.7 to 252.3,
            273.7 to 292.1,
            292.2 to 303.7,
            323.1 to 326.4,
            326.6 to 340.2,
            340.8 to 350.4,
            350.9 to 359.2,
        )

    private val embeddings =
        listOf(
            "wespeaker-resnet34-lm/wespeaker_en_voxceleb_resnet34_LM.onnx",
            "3dspeaker_speech_campplus_sv_en_voxceleb_16k.onnx",
            "nemo_en_titanet_small.onnx",
        )

    @Test
    fun study() {
        val wav = File(System.getenv("STUDY_WAV") ?: return)
        val models = File(System.getenv("STUDY_MODELS"))
        val samples = Resampler.toRate(PcmWav(wav))
        val rate = Resampler.DIARIZER_RATE

        fun windows(spans: List<Pair<Double, Double>>) =
            spans.flatMap { (a, b) ->
                generateSequence(a) { it + WINDOW }
                    .takeWhile { it + WINDOW <= b }
                    .map { s ->
                        samples.copyOfRange((s * rate).toInt(), ((s + WINDOW) * rate).toInt())
                    }.toList()
            }
        val h = windows(host)
        val g = windows(guest)
        println("STUDY windows host=${h.size} guest=${g.size} of ${WINDOW}s")
        for (embedding in embeddings) {
            val d =
                SherpaDiarizer(
                    models.resolve("sherpa-onnx-pyannote-segmentation-3-0/model.int8.onnx"),
                    models.resolve(embedding),
                )
            d.use {
                val eh = h.map { w -> norm(it.embed(w)) }
                val eg = g.map { w -> norm(it.embed(w)) }
                val within = (pairs(eh) + pairs(eg)).average()
                val between = eh.flatMap { a -> eg.map { b -> dot(a, b) } }.average()
                // Leave one out: each window to the nearer of the two speakers' mean embeddings.
                val all = eh.map { it to 0 } + eg.map { it to 1 }
                val right =
                    all.indices.count { i ->
                        val rest = all.filterIndexed { j, _ -> j != i }
                        val ch = mean(rest.filter { it.second == 0 }.map { it.first })
                        val cg = mean(rest.filter { it.second == 1 }.map { it.first })
                        val (e, label) = all[i]
                        (if (dot(e, ch) > dot(e, cg)) 0 else 1) == label
                    }
                println(
                    "STUDY ${embedding.substringAfterLast(
                        '/',
                    )}: cosine within ${"%.3f".format(within)}, between ${"%.3f".format(between)}, " +
                        "nearest-mean $right/${all.size}",
                )
            }
        }
    }

    /** The whole diarizer per embedding and threshold, scored on the reference: clusters and accuracy. */
    @Test
    fun diarize() {
        val wav = File(System.getenv("STUDY_DIARIZE_WAV") ?: return)
        val models = File(System.getenv("STUDY_MODELS"))
        val samples = Resampler.toRate(PcmWav(wav))
        val runs =
            listOf(
                embeddings[0] to 0.4f,
                embeddings[0] to 0.3f,
                embeddings[0] to 0.25f,
                embeddings[0] to 0.2f,
                embeddings[2] to 0.6f,
                embeddings[2] to 0.5f,
                embeddings[2] to 0.4f,
            )
        for ((embedding, threshold) in runs) {
            val t0 = System.nanoTime()
            val turns =
                SherpaDiarizer(
                    models.resolve("sherpa-onnx-pyannote-segmentation-3-0/model.int8.onnx"),
                    models.resolve(embedding),
                    threshold = threshold,
                ).use { it.diarize(samples, null) }
            println(
                "STUDY ${embedding.substringAfterLast(
                    '/',
                )} t=$threshold: ${score(turns)} wall ${(System.nanoTime() - t0) / 1_000_000_000}s",
            )
        }
    }

    /**
     * How the [turns] cover the reference: each speaker's reference time per cluster; the clusters mapped
     * host/guest by their larger share; the reference time on the right cluster.
     */
    private fun score(turns: List<Turn>): String {
        fun overlap(
            spans: List<Pair<Double, Double>>,
            speaker: Int,
        ) = spans.sumOf { (a, b) ->
            turns.filter { it.speaker == speaker }.sumOf { t -> maxOf(0.0, minOf(b, t.end) - maxOf(a, t.start)) }
        }
        val clusters = turns.map { it.speaker }.distinct().sorted()
        val share = clusters.associateWith { overlap(host, it) to overlap(guest, it) }
        val right = share.values.sumOf { (h, g) -> maxOf(h, g) }
        val total = host.sumOf { it.second - it.first } + guest.sumOf { it.second - it.first }
        val hostClusters = share.filter { it.value.first > it.value.second }.keys
        val guestClusters = share.filter { it.value.second >= it.value.first && it.value.second > 0 }.keys
        val hostTotal = host.sumOf { it.second - it.first }
        val guestTotal = guest.sumOf { it.second - it.first }
        val hostMain = share.values.maxOf { it.first } / hostTotal
        val guestMain = share.values.maxOf { it.second } / guestTotal
        val sameMain = share.maxByOrNull { it.value.first }?.key == share.maxByOrNull { it.value.second }?.key
        val big = turns.groupBy { it.speaker }.count { (_, t) -> t.sumOf { it.end - it.start } >= 10.0 }
        return "clusters ${clusters.size} ($big with 10 s or more), accuracy ${"%.0f".format(100 * right / total)}%, " +
            "host's main cluster ${"%.0f".format(100 * hostMain)}%, guest's ${"%.0f".format(100 * guestMain)}%" +
            (if (sameMain) ", SAME main cluster" else "") + ", turns ${turns.size}"
    }

    /** The shipped settings on a whole recording: the voices left after folding, per ten minutes. */
    @Test
    fun whole() {
        val wav = File(System.getenv("STUDY_WHOLE_WAV") ?: return)
        val models = File(System.getenv("STUDY_MODELS"))
        val samples = Resampler.toRate(PcmWav(wav))
        val rate = Resampler.DIARIZER_RATE
        val t0 = System.nanoTime()
        SherpaDiarizer(
            models.resolve("sherpa-onnx-pyannote-segmentation-3-0/model.int8.onnx"),
            models.resolve(embeddings[0]),
            ModelManifest.wespeaker,
            threshold = WESPEAKER_THRESHOLD,
        ).use { d ->
            val found = d.diarize(samples, null)
            val folded =
                Attribution.foldCrumbs(found) { own ->
                    val audio =
                        own
                            .sortedByDescending { it.end - it.start }
                            .take(10)
                            .flatMap { t ->
                                samples
                                    .copyOfRange(
                                        (t.start * rate).toInt(),
                                        (t.end * rate).toInt().coerceAtMost(samples.size),
                                    ).toList()
                            }.take(20 * rate)
                    if (audio.size < rate) null else d.embed(audio.toFloatArray())
                }
            val secs = folded.groupBy { it.speaker }.mapValues { (_, t) -> t.sumOf { it.end - it.start }.toInt() }
            report(
                "STUDY whole: found ${found.map {
                    it.speaker
                }.distinct().size} clusters, folded to $secs, turns ${folded.size}, wall ${(System.nanoTime() - t0) / 1_000_000_000}s",
            )
            report("STUDY whole reference: ${score(folded.filter { it.start < 360 })}")
            folded.groupBy { (it.start / 600).toInt() }.toSortedMap().forEach { (k, t) ->
                report(
                    "STUDY whole ${k * 10} min: " +
                        t.groupBy { it.speaker }.mapValues { (_, v) -> v.sumOf { it.end - it.start }.toInt() },
                )
            }
        }
    }

    /** A study line: printed, and appended to STUDY_OUT when set, which outlives the test's own report. */
    private fun report(line: String) {
        println(line)
        System.getenv("STUDY_OUT")?.let { File(it).appendText(line + "\n") }
    }

    private fun norm(v: FloatArray): FloatArray {
        val n = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        return FloatArray(v.size) { v[it] / n }
    }

    private fun dot(
        a: FloatArray,
        b: FloatArray,
    ): Double = a.indices.sumOf { (a[it] * b[it]).toDouble() }

    private fun pairs(v: List<FloatArray>): List<Double> =
        v.indices.flatMap { i -> (i + 1 until v.size).map { j -> dot(v[i], v[j]) } }

    private fun mean(v: List<FloatArray>): FloatArray =
        norm(
            FloatArray(v[0].size) { k ->
                v
                    .sumOf {
                        it[k].toDouble()
                    }.toFloat()
            },
        )

    private companion object {
        const val WINDOW = 3.0
    }
}
