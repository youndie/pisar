package io.github.youndie.pisar.app.ui

import io.github.youndie.toon.component.ToonSpeakerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Finding in a meeting (B-43): the matches counted as the design counts them, and stepped through. */
class MeetingFindTest {
    private val anna = MeetingPerson("a", "Анна", "А", ToonSpeakerKind.Named)
    private val page =
        MeetingPage(
            "t",
            emptyList(),
            listOf(anna),
            listOf(
                MeetingTurn(anna, 0.0, listOf("Миграция готова.", "После миграции — релиз.")),
                MeetingTurn(anna, 9.0, listOf("Ничего про это.")),
                MeetingTurn(anna, 20.0, listOf("миграцию берём")),
            ),
            30.0,
        )

    @Test
    fun `every occurrence counts, in any case, turn by turn`() {
        assertEquals(listOf(2, 0, 1), page.matchCounts("миграц"))
        assertEquals(3 to 0, page.find("МИГРАЦ"))
        assertEquals(0 to -1, page.find("бюджет"))
    }

    @Test
    fun `a step goes through the meeting in order, the match numbered within its turn`() {
        val counts = page.matchCounts("миграц")
        assertEquals(listOf(0 to 0, 0 to 1, 2 to 0), (0..2).map { counts.locate(it) })
        assertNull(counts.locate(3))
    }
}
