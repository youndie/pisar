package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.AppPaths
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourcesTest {
    private val root: File = Files.createTempDirectory("pisar-sources").toFile()

    /** The development build beside `/work/pisar/app`, made absolute as `AppPaths` makes it: on Windows with a drive. */
    private val devCompanion = File("/work/pisar").absoluteFile.resolve("companion-macos/.build/debug/pisar-companion")

    @Test
    fun `the source list is asked of a companion of its own, which is closed after`() {
        val companion = FakeCompanion(emptyList(), sources = listOf(SystemSource, zoom))
        assertEquals(listOf(SystemSource, zoom), CompanionSourceLister { companion }.list())
        assertTrue(companion.destroyed)
    }

    @Test
    fun `the last source survives the app, and a file it cannot read is no last source`() {
        val file = root.resolve("last-source.json")
        assertNull(FileLastSource(file).read())
        FileLastSource(file).write(chrome)
        assertEquals(chrome, FileLastSource(file).read())
        file.writeText("{not json")
        assertNull(FileLastSource(file).read())
    }

    @Test
    fun `a companion binary that is not there is a refusal, and leaves no recording behind`() {
        val missing = root.resolve("no-such-companion")
        val launch = { OsCompanionProcess(missing, root.resolve("logs/companion.log")) }
        val refused = assertFailsWith<CompanionException> { Recorder(root, launch).start("system", "t") }
        assertEquals("no_companion", refused.code)
        assertTrue(
            root
                .resolve("recordings")
                .listFiles()
                .orEmpty()
                .isEmpty(),
        )
        assertEquals("no_companion", assertFailsWith<CompanionException> { CompanionSourceLister(launch).list() }.code)
    }

    @Test
    fun `the environment names the data and the companion, else the defaults`() {
        val home = File("/Users/someone")
        val app = File("/work/pisar/app")
        val defaults = AppPaths.fromEnvironment(emptyMap(), home, app, os = "Mac OS X")
        assertEquals(File("/Users/someone/Library/Application Support/pisar"), defaults.data)
        // On Windows the per-user local application data, where LOCALAPPDATA says it is (B-67).
        val local = mapOf("LOCALAPPDATA" to "D:\\Profiles\\someone\\AppData\\Local")
        assertEquals(
            File("D:\\Profiles\\someone\\AppData\\Local", "pisar"),
            AppPaths.fromEnvironment(local, home, app, os = "Windows 11").data,
        )
        assertEquals(
            File("/Users/someone/AppData/Local/pisar"),
            AppPaths.fromEnvironment(emptyMap(), home, app, os = "Windows 11").data,
        )
        assertEquals(devCompanion, defaults.companion)
        val set = AppPaths.fromEnvironment(mapOf("PISAR_DATA" to "/d", "PISAR_COMPANION" to "/c"), home, app)
        assertEquals(AppPaths(File("/d"), File("/c")), set)
    }

    @Test
    fun `inside a bundle the companion is the one its resources carry`() {
        val resources = root.resolve("resources").apply { mkdirs() }
        val bundled = resources.resolve("pisar-companion").apply { writeText("#!/bin/sh\n") }
        val paths = AppPaths.fromEnvironment(emptyMap(), File("/Users/someone"), File("/work/pisar/app"), resources)
        assertEquals(bundled, paths.companion)
        // Resources with no companion in them fall back to the development build.
        val empty = root.resolve("empty").apply { mkdirs() }
        assertEquals(
            devCompanion,
            AppPaths.fromEnvironment(emptyMap(), File("/Users/someone"), File("/work/pisar/app"), empty).companion,
        )
    }
}
