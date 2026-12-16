package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.toon.theme.ToonTheme
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.awt.image.MultiResolutionImage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The menu bar item (B-50): what it shows for the app's state, where its popover goes, its buttons. */
@OptIn(ExperimentalTestApi::class)
class MenuBarTest {
    private val zoom = ControlMessage.Source("app:us.zoom.xos", "Zoom", "us.zoom.xos")
    private val dir = File("build/tmp/menubar")
    private val capture = Capture(zoom, "Созвон 12 ноя, 18:10", dir, 42L)
    private val working = ProcessingState.Working(dir, PipelineStage.Diarization, 0.46, 0)
    private val page = MeetingPage("Созвон 12 ноя, 18:10", emptyList(), emptyList(), emptyList(), 27 * 60.0)

    @Test
    fun `a recording is shown before processing, and idle names what a quick start records`() {
        assertEquals(
            MenuBarState.Recording(42L, "Zoom · Созвон 12 ноя, 18:10"),
            menuBarState(RecordingState.Recording(capture), working, "Zoom", page, busy = false),
        )
        assertEquals(
            MenuBarState.Recording(42L, "Zoom · Созвон 12 ноя, 18:10"),
            menuBarState(RecordingState.Silent(capture), ProcessingState.Idle, null, null, busy = false),
        )
        assertEquals(
            MenuBarState.Processing("Разделение по голосам", 0.46f, "Созвон 12 ноя, 18:10 · 27 мин"),
            menuBarState(RecordingState.Idle, working, "Zoom", page, busy = false),
        )
        assertEquals(
            MenuBarState.Processing("Разделение по голосам", 0.46f, "menubar"),
            menuBarState(RecordingState.Idle, working, "Zoom", null, busy = false),
        )
        assertEquals(
            MenuBarState.Idle("Zoom", canRecord = false),
            menuBarState(RecordingState.Stopping, ProcessingState.Idle, "Zoom", null, busy = true),
        )
        assertEquals(
            MenuBarState.Idle(null),
            menuBarState(RecordingState.Idle, ProcessingState.Idle, null, null, false),
        )
    }

    @Test
    fun `the popover goes under the menu bar at the click, and above a taskbar at the bottom, inside the screen`() {
        val size = Dimension(334, 260)
        // macOS: a 25 pt menu bar on a 1512 × 982 screen; the item near the right edge.
        val mac = Rectangle(0, 25, 1512, 957)
        assertEquals(Point(1100 - 167, 29), popoverOrigin(Point(1100, 12), mac, size))
        assertEquals(Point(1512 - 334 - 4, 29), popoverOrigin(Point(1500, 12), mac, size))
        // A second display to the left, at negative x.
        val left = Rectangle(-1920, 25, 1920, 1055)
        assertEquals(Point(-1920 + 4, 29), popoverOrigin(Point(-1910, 12), left, size))
        // Windows: a 48 px taskbar at the bottom of 1920 × 1080.
        val win = Rectangle(0, 0, 1920, 1032)
        assertEquals(Point(1700 - 167, 1032 - 260 - 4), popoverOrigin(Point(1700, 1060), win, size))
    }

    @Test
    fun `the glyphs are template images, black on clear, at 1x and 2x`() {
        for (glyph in MenuBarGlyph.entries) {
            val variants = (menuBarImage(glyph) as MultiResolutionImage).resolutionVariants.map { it as BufferedImage }
            assertEquals(listOf(24, 48), variants.map { it.width }, "$glyph")
            for (image in variants) {
                val pixels =
                    (0 until image.width).flatMap { x ->
                        (0 until image.height).map { y -> image.getRGB(x, y) }
                    }
                val inked = pixels.filter { it ushr 24 > 128 }
                assertTrue(inked.size > image.width, "$glyph at ${image.width}: ${inked.size} inked pixels")
                assertTrue(inked.all { it and 0xFFFFFF == 0 }, "$glyph at ${image.width}: ink that is not black")
                assertEquals(0, image.getRGB(0, 0) ushr 24, "$glyph at ${image.width}: a corner that is not clear")
            }
        }
        assertEquals(MenuBarGlyph.Idle, MenuBarState.Idle("Zoom").glyph())
        assertEquals(MenuBarGlyph.Recording, MenuBarState.Recording(0L, "").glyph())
        assertEquals(MenuBarGlyph.Processing, MenuBarState.Processing("", 0f, "").glyph())
        // Each state has a glyph of its own.
        val idle = (menuBarImage(MenuBarGlyph.Idle) as MultiResolutionImage).resolutionVariants.last() as BufferedImage
        for (other in listOf(MenuBarGlyph.Recording, MenuBarGlyph.Processing)) {
            val image = (menuBarImage(other) as MultiResolutionImage).resolutionVariants.last() as BufferedImage
            val differs = (0 until 48).any { x -> (0 until 48).any { y -> image.getRGB(x, y) != idle.getRGB(x, y) } }
            assertTrue(differs, "$other draws the idle glyph")
        }
    }

    @Test
    fun `the buttons do what they say, and a busy recorder cannot be asked to record`() {
        val pressed = mutableListOf<String>()
        val actions =
            object : MenuBarActions {
                override fun record() {
                    pressed += "record"
                }

                override fun stop() {
                    pressed += "stop"
                }

                override fun openWindow() {
                    pressed += "open"
                }

                override fun quit() {
                    pressed += "quit"
                }
            }
        runComposeUiTest {
            var state by mutableStateOf<MenuBarState>(MenuBarState.Idle("Zoom"))
            setContent { ToonTheme { MenuBarPopover(state, actions) } }
            onNodeWithTag("menubar-head").assertTextEquals("ЗАПИСИ НЕТ")
            onNodeWithTag("menubar-record").performClick()
            onNodeWithTag("menubar-open").performClick()
            onNodeWithTag("menubar-quit").performClick()
            state = MenuBarState.Idle("Zoom", canRecord = false)
            waitForIdle()
            onNodeWithTag("menubar-record").assertIsNotEnabled()
            state = MenuBarState.Recording(0L, "Zoom · Созвон")
            waitForIdle()
            onNodeWithTag("menubar-stop").assertIsEnabled().performClick()
            onNodeWithTag("menubar-record").assertDoesNotExist()
            state = MenuBarState.Processing("Распознавание речи", 0.1f, "Созвон")
            waitForIdle()
            onNodeWithTag("menubar-stop").assertDoesNotExist()
            onNodeWithTag("menubar-record").assertDoesNotExist()
            onNodeWithTag("menubar-progress").assertExists()
        }
        assertEquals(listOf("record", "open", "quit", "stop"), pressed)
    }
}
