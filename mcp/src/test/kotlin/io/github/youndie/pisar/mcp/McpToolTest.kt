package io.github.youndie.pisar.mcp

import kotlin.test.Test
import kotlin.test.assertEquals

class McpToolTest {
    @Test
    fun `wire names are distinct and snake case`() {
        val names = McpTool.entries.map { it.wireName }
        assertEquals(names.toSet().size, names.size)
        names.forEach { assertEquals(it, it.lowercase().replace(Regex("[^a-z_]"), "")) }
    }
}
