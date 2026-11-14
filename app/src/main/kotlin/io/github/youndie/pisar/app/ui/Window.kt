package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonSplitHandle

/**
 * The window's numbers (B-26), as the design's `PISAR.layout` gives them
 * (`reference/design/project/pisar-engine.js`, drawn on its *Window Layout* page): a 52 dp title bar;
 * under it the sidebar 14 dp from the left edge, the split handle, and the content, which ends 20 dp
 * from the right and the bottom. Nothing stands within 8 dp of an edge, where the resize strip lies
 * (research §1.4, consequence 5).
 */
object WindowLayout {
    /** The resize strip's width, which the frame lays over every edge. */
    val Edge: Dp = 8.dp

    val TitleBar: Dp = 52.dp
    val Inset: Dp = 14.dp
    val Right: Dp = 20.dp
    val Bottom: Dp = 20.dp
    val Split: Dp = 16.dp

    val SidebarMin: Dp = 240.dp
    val SidebarDefault: Dp = 300.dp
    val SidebarMax: Dp = 360.dp

    /** The sidebar's width in a window narrower than [CompactBelow], until it is dragged. */
    val SidebarCompact: Dp = 248.dp
    val CompactBelow: Dp = 1200.dp

    /** The design's reference size, and the smallest the window may be made. */
    val Reference: DpSize = DpSize(1280.dp, 800.dp)

    /**
     * The size a new window opens at: smaller than [Reference], which the owner found too large in use
     * (2026-11-14); Settings goes to one column where two do not fit.
     */
    val Default: DpSize = DpSize(1100.dp, 720.dp)
    val Minimum: DpSize = DpSize(960.dp, 600.dp)

    /**
     * The sidebar's width in a window [windowWidth] wide: [dragged] once the handle has set one, else
     * the default, or the compact width below [CompactBelow]; held to 240–360 dp either way.
     */
    fun sidebarWidth(
        windowWidth: Dp,
        dragged: Dp?,
    ): Dp {
        val base = if (windowWidth < CompactBelow) SidebarCompact else SidebarDefault
        return (dragged ?: base).coerceIn(SidebarMin, SidebarMax)
    }
}

/** The wobbles the design's panes draw their panels with: the placeholder 4, the meeting 2, the people 8. */
const val PLACEHOLDER_PANEL = 4
const val MEETING_PANEL = 2
const val SPEAKERS_PANEL = 8
const val RECORDING_PANEL = 7
const val SETTINGS_PANEL = 10

/**
 * What lies under the title bar, as wide as the window: [sidebar] at the width [WindowLayout.sidebarWidth]
 * gives, the split handle that changes it, and [content] on the kit's paper panel in the rest. A drag is measured from the
 * width the sidebar had when it was pressed, as the design's handle reports it.
 */
@Composable
fun WindowBody(
    sidebar: @Composable (width: Dp) -> Unit,
    modifier: Modifier = Modifier,
    panelSeed: Int = PLACEHOLDER_PANEL,
    content: @Composable () -> Unit,
) {
    var dragged by remember { mutableStateOf<Dp?>(null) }
    var pressed by remember { mutableStateOf(0.dp) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = WindowLayout.sidebarWidth(maxWidth, dragged)
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = WindowLayout.Inset, end = WindowLayout.Right, bottom = WindowLayout.Bottom),
        ) {
            Box(Modifier.width(width).fillMaxHeight().testTag("window-sidebar")) { sidebar(width) }
            ToonSplitHandle(
                onDrag = { dx ->
                    dragged = (pressed + dx.dp).coerceIn(WindowLayout.SidebarMin, WindowLayout.SidebarMax)
                },
                onDragStart = { pressed = width },
                modifier = Modifier.fillMaxHeight().testTag("window-split"),
                label = "Ширина боковой панели",
                moveLeftLabel = "Уже",
                moveRightLabel = "Шире",
            )
            // Every pane of the design stands on the paper panel; its shadow reaches into the 20 dp beside it.
            ToonPanel(Modifier.weight(1f).fillMaxHeight().testTag("window-content"), seed = panelSeed) { content() }
        }
    }
}
