package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.toon.theme.ToonTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** The window's layout and its sidebar (B-26), against the design's `PISAR.layout` and sample. */
@OptIn(ExperimentalTestApi::class)
class WindowTest {
    @Test
    fun `the sidebar is 300 dp at the reference size, 248 below 1200, and a drag is held to 240-360`() {
        assertEquals(300.dp, WindowLayout.sidebarWidth(1280.dp, null))
        assertEquals(300.dp, WindowLayout.sidebarWidth(1200.dp, null))
        assertEquals(248.dp, WindowLayout.sidebarWidth(1199.dp, null))
        assertEquals(248.dp, WindowLayout.sidebarWidth(960.dp, null))
        assertEquals(320.dp, WindowLayout.sidebarWidth(960.dp, 320.dp))
        assertEquals(240.dp, WindowLayout.sidebarWidth(1280.dp, 100.dp))
        assertEquals(360.dp, WindowLayout.sidebarWidth(1280.dp, 500.dp))
    }

    private fun bodyAt(size: DpSize): (androidx.compose.ui.test.ComposeUiTest) -> Unit =
        {
            it.setContent {
                ToonTheme {
                    Box(Modifier.requiredSize(size).testTag("window")) {
                        WindowBody(sidebar = { Box(Modifier) }) { Box(Modifier) }
                    }
                }
            }
        }

    // Measured from the window's own corner: a window larger than the test's is centred in it.
    private fun androidx.compose.ui.test.ComposeUiTest.bounds(tag: String) =
        onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun androidx.compose.ui.test.ComposeUiTest.left(tag: String): Dp = bounds(tag).left - bounds("window").left

    private fun androidx.compose.ui.test.ComposeUiTest.right(tag: String): Dp =
        bounds(tag).right - bounds("window").left

    private fun androidx.compose.ui.test.ComposeUiTest.bottom(tag: String): Dp =
        bounds(tag).bottom - bounds("window").top

    @Test
    fun `at 1280 x 800 the panels stand where the design's Window Layout page puts them`() =
        runComposeUiTest {
            bodyAt(DpSize(1280.dp, 748.dp))(this)
            assertEquals(14.dp, left("window-sidebar"))
            assertEquals(314.dp, right("window-sidebar"))
            assertEquals(314.dp, left("window-split"))
            assertEquals(330.dp, left("window-content"))
            assertEquals(1260.dp, right("window-content"))
            assertEquals(728.dp, bottom("window-content"))
        }

    @Test
    fun `at 960 x 600 the sidebar is the compact one and the content keeps 20 dp from the edge`() =
        runComposeUiTest {
            bodyAt(DpSize(960.dp, 548.dp))(this)
            assertEquals(262.dp, right("window-sidebar"))
            assertEquals(278.dp, left("window-content"))
            assertEquals(940.dp, right("window-content"))
            assertEquals(528.dp, bottom("window-content"))
        }

    @Test
    fun `dragging the handle widens the sidebar by the distance, and no further than 360 dp`() =
        runComposeUiTest {
            bodyAt(DpSize(1280.dp, 748.dp))(this)

            // Press, move and release one at a time, the way the kit's own test drags it.
            fun drag(dx: Dp) {
                val handle = onNodeWithTag("window-split")
                handle.performMouseInput {
                    moveTo(center)
                    press()
                }
                waitForIdle()
                handle.performMouseInput { moveBy(Offset(dx.toPx(), 0f)) }
                waitForIdle()
                handle.performMouseInput { release() }
                waitForIdle()
            }
            drag(40.dp)
            assertEquals(354.dp, right("window-sidebar"))
            assertEquals(370.dp, left("window-content"))
            drag(200.dp)
            assertEquals(374.dp, right("window-sidebar"))
        }

    private val moscow = ZoneId.of("Europe/Moscow")

    private fun meeting(
        id: String,
        title: String,
        at: String,
        seconds: Double,
        source: String,
    ) = Meeting(id, title, Instant.parse(at), source, seconds, File("/m/$id"), "parakeet", null, emptyList())

    @Test
    fun `the library lists meetings newest first under Сегодня, Вчера and the day, with time, length and app`() {
        val groups =
            libraryGroups(
                listOf(
                    meeting("a", "Дейли бэкенда", "2026-11-12T06:45:00Z", 840.0, "com.google.Chrome"),
                    meeting("b", "Релиз 2.4", "2026-11-12T07:30:00Z", 1320.0, "us.zoom.xos"),
                    meeting("c", "Разбор инцидента", "2026-11-11T08:30:00Z", 3480.0, "us.zoom.xos"),
                    meeting("d", "Планирование спринта 47", "2026-11-09T07:00:00Z", 4320.0, "us.zoom.xos"),
                ),
                today = LocalDate.of(2026, 11, 12),
                zone = moscow,
            )
        assertEquals(listOf("Сегодня", "Вчера", "Пн, 9 ноября"), groups.map { it.label })
        assertEquals(listOf("b", "a"), groups[0].items.map { it.id })
        assertEquals("10:30 · 22 мин · Zoom", groups[0].items[0].meta)
        assertEquals("09:45 · 14 мин · Google Meet", groups[0].items[1].meta)
        assertEquals("10:00 · 1 ч 12 мин · Zoom", groups[2].items[0].meta)
    }

    @Test
    fun `a call under a minute reads one minute, and an app the library does not know reads its id`() {
        assertEquals("1 мин", minutes(20.0))
        assertEquals("1 ч", minutes(3600.0))
        assertEquals("Весь звук системы", sourceName("system"))
        assertEquals("com.tinyspeck.slackmacgap", sourceName("com.tinyspeck.slackmacgap"))
    }
}
