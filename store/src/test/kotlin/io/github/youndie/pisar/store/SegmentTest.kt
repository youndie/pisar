package io.github.youndie.pisar.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SegmentTest {
    @Test
    fun `a voice nobody named reads as unnamed`() {
        assertEquals("unnamed", Segment("m-1", 1.0, 2.0, "v-2", null, "А миграцию кто проверяет?").speakerLabel)
    }

    @Test
    fun `a segment cannot end before it starts`() {
        assertFailsWith<IllegalArgumentException> { Segment("m-1", 2.0, 1.0, "v-1", "Anna", "") }
    }
}
