package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals

/** The clusterer's crumbs folded into the voices (B-06, 2026-11-14). */
class FoldCrumbsTest {
    /** Host 0 and guest 1 with a minute each; crumb 5 sounds like the guest, crumb 6 is too short to embed. */
    private val turns =
        listOf(
            Turn(0.0, 30.0, 0),
            Turn(30.0, 31.5, 5),
            Turn(31.5, 60.0, 1),
            Turn(60.0, 60.4, 6),
            Turn(60.4, 90.0, 0),
            Turn(90.0, 120.0, 1),
        )

    private val voice =
        mapOf(
            0 to floatArrayOf(1f, 0f),
            1 to floatArrayOf(0f, 1f),
            5 to floatArrayOf(0.2f, 0.9f),
        )

    private fun embedding(own: List<Turn>): FloatArray? = voice[own.first().speaker]

    @Test
    fun `a crumb goes to the voice it sounds like, and one too short to embed to the voice beside it`() {
        val folded = Attribution.foldCrumbs(turns, ::embedding)
        assertEquals(listOf(0, 1, 1, 0, 0, 1), folded.map { it.speaker })
    }

    @Test
    fun `with no cluster of ten seconds nothing is folded`() {
        val short = listOf(Turn(0.0, 3.0, 0), Turn(3.0, 4.0, 1))
        assertEquals(short, Attribution.foldCrumbs(short, ::embedding))
    }
}
