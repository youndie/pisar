package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIconWeight
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.ToonTheme
import java.awt.GraphicsEnvironment
import java.awt.Image
import java.awt.Point
import java.awt.Rectangle
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BaseMultiResolutionImage
import java.util.concurrent.atomic.AtomicLong

// B-50: the menu bar item as the owner chose it (option 1): AWT's tray icon with the design's three
// template glyphs, and a Compose popover placed by the click instead of the native menu. AWT shows an
// attached `PopupMenu` from native code on the click itself, so the icon carries none.

/** The design's three glyphs on the 18 pt grid: `Значок 18 × 18 pt, шаблон в один цвет`. */
enum class MenuBarGlyph { Idle, Recording, Processing }

fun MenuBarState.glyph(): MenuBarGlyph =
    when (this) {
        is MenuBarState.Idle -> MenuBarGlyph.Idle
        is MenuBarState.Recording -> MenuBarGlyph.Recording
        is MenuBarState.Processing -> MenuBarGlyph.Processing
    }

/**
 * [glyph] in [color] on an 18 dp grid, centred in [GLYPH_BOX]: the processing ring reaches 1.5 dp past
 * the grid, as the design draws it.
 */
@Composable
fun MenuBarGlyphView(
    glyph: MenuBarGlyph,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(GLYPH_BOX)) {
        val grid = Modifier.padding((GLYPH_BOX - 18.dp) / 2).size(18.dp)
        when (glyph) {
            MenuBarGlyph.Idle -> {
                ToonIcon(ToonIcons.Wave, null, grid, size = 18.dp, weight = ToonIconWeight.Bold, color = color)
            }

            MenuBarGlyph.Recording -> {
                // The design's ring: a 14 pt body at (2, 2) with a 6 pt hole at (6, 6).
                Canvas(grid) { drawCircle(color, 5.dp.toPx(), center, style = Stroke(4.dp.toPx())) }
            }

            MenuBarGlyph.Processing -> {
                ToonIcon(ToonIcons.Wave, null, grid, size = 18.dp, weight = ToonIconWeight.Bold, color = color)
                Canvas(grid) {
                    val dash = 2.2.dp.toPx()
                    drawCircle(
                        color,
                        10.5.dp.toPx(),
                        Offset(size.width / 2, size.height / 2),
                        style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                    )
                }
            }
        }
    }
}

/**
 * [glyph] as a template image: black on transparent, at 1× and 2×, which macOS tints for the menu bar
 * when `apple.awt.enableTemplateImages` is set before the first tray icon (`CTrayIcon.useTemplateImages`).
 */
@OptIn(ExperimentalComposeUiApi::class)
fun menuBarImage(glyph: MenuBarGlyph): Image {
    val points = GLYPH_BOX.value.toInt()
    val frames =
        listOf(1f, 2f).map { scale ->
            val px = (points * scale).toInt()
            val scene = ImageComposeScene(px, px, Density(scale)) { ToonTheme { MenuBarGlyphView(glyph, Color.Black) } }
            try {
                scene.render().toComposeImageBitmap().toAwtImage()
            } finally {
                scene.close()
            }
        }
    return BaseMultiResolutionImage(*frames.toTypedArray())
}

/**
 * Where the popover of [size] goes for a click at [click]: under the menu bar when the click is in the
 * upper half of its screen, above the taskbar otherwise; centred on the click and kept inside [usable],
 * the screen less its bars.
 */
fun popoverOrigin(
    click: Point,
    usable: Rectangle,
    size: java.awt.Dimension,
): Point {
    val gap = 4
    val x =
        (click.x - size.width / 2).coerceIn(
            usable.x + gap,
            maxOf(
                usable.x + gap,
                usable.x + usable.width - size.width - gap,
            ),
        )
    val top = click.y < usable.y + usable.height / 2
    val y = if (top) usable.y + gap else usable.y + usable.height - size.height - gap
    return Point(x, y)
}

/** The screen [point] is on, less its menu bar, dock or taskbar; the default screen when none holds it. */
private fun usableAt(point: Point): Rectangle {
    val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val config =
        env.screenDevices.map { it.defaultConfiguration }.firstOrNull { it.bounds.contains(point) }
            ?: env.defaultScreenDevice.defaultConfiguration
    val b = config.bounds
    val i = Toolkit.getDefaultToolkit().getScreenInsets(config)
    return Rectangle(b.x + i.left, b.y + i.top, b.width - i.left - i.right, b.height - i.top - i.bottom)
}

/**
 * The menu bar item: the glyph of [state] in the menu bar, and on a click [MenuBarPopover] at the click,
 * closed by a second click, Escape or a click elsewhere. Does nothing where the system has no tray.
 */
@Composable
fun MenuBarItem(
    state: MenuBarState,
    actions: MenuBarActions,
    tooltip: String,
) {
    if (!SystemTray.isSupported()) return
    var anchor by remember { mutableStateOf<Point?>(null) }
    // A click on the icon while the popover is open closes it by focus first; the release that follows
    // must not open it again.
    val closedAt = remember { AtomicLong(System.nanoTime() - REOPEN_GUARD_NANOS) }
    val glyph = state.glyph()
    val icon = remember { TrayIcon(menuBarImage(glyph), tooltip) }
    LaunchedEffect(glyph) { icon.image = menuBarImage(glyph) }
    LaunchedEffect(tooltip) { icon.toolTip = tooltip }
    DisposableEffect(icon) {
        val listener =
            object : MouseAdapter() {
                override fun mouseReleased(e: MouseEvent) {
                    if (e.button != MouseEvent.BUTTON1 && !e.isPopupTrigger) return
                    if (System.nanoTime() - closedAt.get() < REOPEN_GUARD_NANOS) return
                    anchor = if (anchor == null) Point(e.xOnScreen, e.yOnScreen) else null
                }
            }
        icon.addMouseListener(listener)
        SystemTray.getSystemTray().add(icon)
        onDispose {
            icon.removeMouseListener(listener)
            SystemTray.getSystemTray().remove(icon)
        }
    }
    val at = anchor ?: return
    val current by rememberUpdatedState(state)
    val close = {
        closedAt.set(System.nanoTime())
        anchor = null
    }
    val closing =
        object : MenuBarActions {
            override fun record() = actions.record().also { close() }

            override fun stop() = actions.stop().also { close() }

            override fun openWindow() = actions.openWindow().also { close() }

            override fun quit() = actions.quit().also { close() }
        }
    val usable = remember(at) { usableAt(at) }
    val window =
        rememberWindowState(
            position = WindowPosition.Absolute(usable.x.dp, usable.y.dp),
            size = DpSize(POPOVER_WINDOW_WIDTH, Dp.Unspecified),
        )
    Window(
        onCloseRequest = close,
        state = window,
        title = "pisar",
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true,
        onPreviewKeyEvent = { e -> (e.key == Key.Escape).also { if (it) close() } },
    ) {
        LaunchedEffect(Unit) {
            val origin = popoverOrigin(at, usable, this@Window.window.size)
            window.position = WindowPosition.Absolute(origin.x.dp, origin.y.dp)
            this@Window.window.toFront()
            this@Window.window.requestFocus()
        }
        DisposableEffect(Unit) {
            val focus =
                object : WindowAdapter() {
                    override fun windowLostFocus(e: WindowEvent) = close()
                }
            this@Window.window.addWindowFocusListener(focus)
            onDispose { this@Window.window.removeWindowFocusListener(focus) }
        }
        // Room for the sheet's shadow, which falls right and down.
        Box(Modifier.padding(start = 2.dp, top = 2.dp, end = 12.dp, bottom = 12.dp)) {
            MenuBarPopover(current, closing)
        }
    }
}

/** The tray image's box: the 18 pt grid and the processing ring's overhang. */
val GLYPH_BOX: Dp = 24.dp
private val POPOVER_WINDOW_WIDTH = 334.dp
private const val REOPEN_GUARD_NANOS = 400_000_000L
