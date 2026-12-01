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
        // On Windows the per-user local application data, where LOCALAPPDATA says it is (B-67), beside, never
        // in, the folder the MSI installs the app into and deletes on upgrade (B-70).
        val local = mapOf("LOCALAPPDATA" to "D:\\Profiles\\someone\\AppData\\Local")
        assertEquals(
            File("D:\\Profiles\\someone\\AppData\\Local", "pisar-data"),
            AppPaths.fromEnvironment(local, home, app, os = "Windows 11").data,
        )
        assertEquals(
            File("/Users/someone/AppData/Local/pisar-data"),
            AppPaths.fromEnvironment(emptyMap(), home, app, os = "Windows 11").data,
        )
        assertEquals(devCompanion, defaults.companion)
        val overrides = mapOf("PISAR_DATA" to "/d", "PISAR_COMPANION" to "/c")
        val set = AppPaths.fromEnvironment(overrides, home, app, os = "Mac OS X")
        assertEquals(AppPaths(File("/d"), File("/c")), set)
    }

    @Test
    fun `inside a bundle the companion is the one its resources carry`() {
        val resources = root.resolve("resources").apply { mkdirs() }
        val bundled = resources.resolve("pisar-companion").apply { writeText("#!/bin/sh\n") }
        val home = File("/Users/someone")
        val app = File("/work/pisar/app")
        val paths = AppPaths.fromEnvironment(emptyMap(), home, app, resources, os = "Mac OS X")
        assertEquals(bundled, paths.companion)
        // Resources with no companion in them fall back to the development build.
        val empty = root.resolve("empty").apply { mkdirs() }
        assertEquals(devCompanion, AppPaths.fromEnvironment(emptyMap(), home, app, empty, os = "Mac OS X").companion)
    }

    @Test
    fun `on Windows the companion is pisar-companion exe, bundled or built under Gradle's home`() {
        val resources = root.resolve("resources-windows").apply { mkdirs() }
        val bundled = resources.resolve("pisar-companion.exe").apply { writeText("MZ") }
        val home = File("C:\\Users\\someone")
        val app = File("C:\\work\\pisar\\app")
        assertEquals(bundled, AppPaths.fromEnvironment(emptyMap(), home, app, resources, os = "Windows 11").companion)
        val empty = root.resolve("empty-windows").apply { mkdirs() }
        // Built from the same parts as the code builds it, so the test holds wherever it runs: on macOS a
        // File joins "C:\Users\someone" and ".gradle" with a slash (B-68, the first macOS run).
        val built = "caches/pisar/companion-windows/Release/pisar-companion.exe"
        assertEquals(
            home.resolve(".gradle").resolve(built),
            AppPaths.fromEnvironment(emptyMap(), home, app, empty, os = "Windows 11").companion,
        )
        val gradleHome = mapOf("GRADLE_USER_HOME" to "D:\\g")
        assertEquals(
            File("D:\\g").resolve(built),
            AppPaths.fromEnvironment(gradleHome, home, app, empty, os = "Windows 11").companion,
        )
    }
}
