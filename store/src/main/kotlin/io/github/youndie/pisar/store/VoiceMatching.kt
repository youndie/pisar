package io.github.youndie.pisar.store

import kotlin.math.sqrt

/**
 * Which profile a new meeting's voice is (B-19): the cosine of its embedding with each profile's mean, and
 * a name only for a voice that is near one profile and clearly nearer it than any other. Measured on AMI —
 * a speaker's two halves of a meeting against everyone else — at [NEAR] and [CLEAR] it named 7 of 8 later
 * voices right and none wrong (`docs/research/rq4/b19/README.md`); RQ4's own rate is the owner's meetings (B-06).
 */
internal object VoiceMatching {
    /** At least this near the profile: same speakers measured 0.63–0.92, different ones at most 0.53. */
    const val NEAR = 0.6

    /** And this much nearer it than the next profile, so two profiles of similar voices name nobody. */
    const val CLEAR = 0.1

    fun normalized(v: FloatArray): FloatArray {
        val n = sqrt(v.sumOf { it.toDouble() * it })
        return if (n == 0.0) v.copyOf() else FloatArray(v.size) { (v[it] / n).toFloat() }
    }

    /**
     * 0 for two embeddings of different sizes: they come from different models — the embedding changed
     * from WeSpeaker's 256 values to TitaNet's 192 (B-06, 2026-11-14) — and say nothing about each other.
     */
    fun cosine(
        a: FloatArray,
        b: FloatArray,
    ): Double {
        if (a.size != b.size) return 0.0
        val x = normalized(a)
        val y = normalized(b)
        return x.indices.sumOf { x[it].toDouble() * y[it] }
    }

    /**
     * A profile's embedding: the voices normalized, summed and normalized again. Voices of two models under
     * one profile are not averaged together: the model most of them come from is kept, and on a tie the
     * last voice's — the one named most recently.
     */
    fun mean(voices: List<FloatArray>): FloatArray {
        val bySize = voices.groupBy { it.size }
        val size =
            bySize.maxOf { it.value.size }.let { most ->
                voices.last { bySize.getValue(it.size).size == most }.size
            }
        val same = voices.filter { it.size == size }
        val sum = FloatArray(size)
        same.map(::normalized).forEach { v -> v.indices.forEach { sum[it] += v[it] } }
        return normalized(sum)
    }

    /**
     * Voices to profiles, at most one voice per profile and one profile per voice: the nearest pairs first,
     * each kept only when it is [NEAR] and [CLEAR] of the voice's next profile.
     */
    fun match(
        voices: Map<String, FloatArray>,
        profiles: Map<String, FloatArray>,
    ): Map<String, String> {
        if (profiles.isEmpty()) return emptyMap()
        val scored = voices.mapValues { (_, v) -> profiles.mapValues { (_, p) -> cosine(v, p) } }
        val candidates =
            scored.flatMap { (voice, byProfile) ->
                val sorted = byProfile.entries.sortedByDescending { it.value }
                val best = sorted.first()
                val next = sorted.getOrNull(1)?.value ?: -1.0
                if (best.value >= NEAR &&
                    best.value - next >= CLEAR
                ) {
                    listOf(Triple(voice, best.key, best.value))
                } else {
                    emptyList()
                }
            }
        val taken = mutableSetOf<String>()
        return candidates
            .sortedByDescending { it.third }
            .filter { taken.add(it.second) }
            .associate { it.first to it.second }
    }
}
