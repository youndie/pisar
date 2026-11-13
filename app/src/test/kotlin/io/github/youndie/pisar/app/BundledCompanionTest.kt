package io.github.youndie.pisar.app

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledCompanionTest {
    private val root = Files.createTempDirectory("pisar-bundled").toFile()
    private val data = root.resolve("data")

    @Test
    fun `an executable companion is run where it is`() {
        val companion = root.resolve("pisar-companion").apply { writeText("v1") }.also { it.setExecutable(true) }
        assertEquals(companion, BundledCompanion.runnable(companion, data))
    }

    @Test
    fun `a companion the bundle lost the executable bit of is run from an executable copy`() {
        val bundled =
            root.resolve("resources/pisar-companion").apply {
                parentFile.mkdirs()
                writeText("v1")
            }
        bundled.setExecutable(false)
        val runnable = BundledCompanion.runnable(bundled, data)
        assertEquals(data.resolve("bin/pisar-companion"), runnable)
        assertTrue(runnable.canExecute())
        assertEquals("v1", runnable.readText())
    }

    @Test
    fun `a copy that lost its executable bit gets it back`() {
        val bundled =
            root.resolve("resources/pisar-companion").apply {
                parentFile.mkdirs()
                writeText("v1")
            }
        bundled.setExecutable(false)
        BundledCompanion.runnable(bundled, data).setExecutable(false)
        assertTrue(BundledCompanion.runnable(bundled, data).canExecute())
    }

    @Test
    fun `an updated bundle replaces the copy`() {
        val bundled =
            root.resolve("resources/pisar-companion").apply {
                parentFile.mkdirs()
                writeText("v1")
            }
        bundled.setExecutable(false)
        BundledCompanion.runnable(bundled, data)
        bundled.writeText("v2")
        assertEquals("v2", BundledCompanion.runnable(bundled, data).readText())
    }
}
