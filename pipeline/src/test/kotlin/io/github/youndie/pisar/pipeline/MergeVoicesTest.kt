package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals

/** One person's clusters merged back by their own embeddings (B-06, 2026-11-14). */
class MergeVoicesTest {
    /**
     * The host split into 0 and 2, the guest into 1 and 3, as on the two-hour call: each pair 0.1 apart
     * within a person; the two people 0.4 apart at their nearest clusters, 0.8 at their farthest. Cluster 4
     * is too short to embed.
     */
    private val turns =
        listOf(
            Turn(0.0, 40.0, 0),
            Turn(40.0, 100.0, 1),
            Turn(100.0, 110.0, 2),
            Turn(110.0, 120.0, 3),
            Turn(120.0, 120.5, 4),
            Turn(120.5, 150.0, 0),
        )

    private fun unit(degrees: Double) =
        Math.toRadians(degrees).let { floatArrayOf(kotlin.math.cos(it).toFloat(), kotlin.math.sin(it).toFloat()) }

    // 1 - cos(26°) ≈ 0.10, 1 - cos(53°) ≈ 0.40, 1 - cos(79°) ≈ 0.81: within a person, and across.
    private val voice = mapOf(0 to unit(0.0), 2 to unit(26.0), 1 to unit(79.0), 3 to unit(53.0))

    private fun embedding(own: List<Turn>): FloatArray? = voice[own.first().speaker]

    @Test
    fun `one person's clusters merge into the largest of them, and two people stay apart`() {
        val merged = Attribution.mergeVoices(turns, embedding = ::embedding)
        assertEquals(listOf(0, 1, 0, 1, 4, 0), merged.map { it.speaker })
    }

    @Test
    fun `nothing merges below the distance`() {
        assertEquals(turns, Attribution.mergeVoices(turns, distance = 0.05, embedding = ::embedding))
    }
}
