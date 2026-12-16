package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import io.github.youndie.toon.theme.ToonStage
import io.github.youndie.toon.theme.ToonTheme
import io.github.youndie.toon.theme.ToonThemes
import io.github.youndie.toon.tokens.ToonTokens
import io.github.youndie.viddik.annotations.ViddikScreenshot

// B-50: the menu bar popover's three states in the three themes, at the rectangle cut from the design's
// boards (reference/design/CropPopover.java): 350 x 290 from (800, 32), the popover 10 in and 8 down.
// The stage behind it is the board's, shifted so its texture lines up.

internal object MenuBarNoActions : MenuBarActions {
    override fun record() = Unit

    override fun stop() = Unit

    override fun openWindow() = Unit

    override fun quit() = Unit
}

/** The design's «00:12:07»: the recording began 12 min 7 s before the fixture's clock. */
private const val SINCE = 0L
private const val NOW = (12 * 60 + 7) * 1_000_000_000L

@Composable
private fun PopoverIn(
    theme: ToonTokens,
    state: MenuBarState,
) = ToonTheme(theme, reduceMotion = true) {
    CompositionLocalProvider(LocalNanoClock provides { NOW }) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset((-800).dp, (-32).dp)
                    .requiredSize(1280.dp, 800.dp),
            ) { ToonStage(Modifier.fillMaxSize()) }
            MenuBarPopover(state, MenuBarNoActions, Modifier.offset(10.dp, 8.dp))
        }
    }
}

@ViddikScreenshot(group = "MenuBarPopover", name = "Idle_InkGouacheLight", width = 350, height = 290)
@Composable
fun MenuBarPopoverIdleLight() = PopoverIn(ToonThemes.InkGouacheLight, MenuBarState.Idle("Zoom"))

@ViddikScreenshot(group = "MenuBarPopover", name = "Idle_InkGouacheNight", width = 350, height = 290)
@Composable
fun MenuBarPopoverIdleNight() = PopoverIn(ToonThemes.InkGouacheNight, MenuBarState.Idle("Zoom"))

@ViddikScreenshot(group = "MenuBarPopover", name = "Idle_BrightCel", width = 350, height = 290)
@Composable
fun MenuBarPopoverIdleCel() = PopoverIn(ToonThemes.BrightCel, MenuBarState.Idle("Zoom"))

@ViddikScreenshot(group = "MenuBarPopover", name = "Recording_InkGouacheLight", width = 350, height = 290)
@Composable
fun MenuBarPopoverRecordingLight() =
    PopoverIn(ToonThemes.InkGouacheLight, MenuBarState.Recording(SINCE, "Zoom · Созвон 12 ноя, 18:10"))

@ViddikScreenshot(group = "MenuBarPopover", name = "Recording_InkGouacheNight", width = 350, height = 290)
@Composable
fun MenuBarPopoverRecordingNight() =
    PopoverIn(ToonThemes.InkGouacheNight, MenuBarState.Recording(SINCE, "Zoom · Созвон 12 ноя, 18:10"))

@ViddikScreenshot(group = "MenuBarPopover", name = "Recording_BrightCel", width = 350, height = 290)
@Composable
fun MenuBarPopoverRecordingCel() =
    PopoverIn(ToonThemes.BrightCel, MenuBarState.Recording(SINCE, "Zoom · Созвон 12 ноя, 18:10"))

@ViddikScreenshot(group = "MenuBarPopover", name = "Processing_InkGouacheLight", width = 350, height = 290)
@Composable
fun MenuBarPopoverProcessingLight() =
    PopoverIn(
        ToonThemes.InkGouacheLight,
        MenuBarState.Processing("Разделение по голосам", 0.46f, "Созвон 12 ноя, 18:10 · 27 мин"),
    )

@ViddikScreenshot(group = "MenuBarPopover", name = "Processing_InkGouacheNight", width = 350, height = 290)
@Composable
fun MenuBarPopoverProcessingNight() =
    PopoverIn(
        ToonThemes.InkGouacheNight,
        MenuBarState.Processing("Разделение по голосам", 0.46f, "Созвон 12 ноя, 18:10 · 27 мин"),
    )

@ViddikScreenshot(group = "MenuBarPopover", name = "Processing_BrightCel", width = 350, height = 290)
@Composable
fun MenuBarPopoverProcessingCel() =
    PopoverIn(
        ToonThemes.BrightCel,
        MenuBarState.Processing("Разделение по голосам", 0.46f, "Созвон 12 ноя, 18:10 · 27 мин"),
    )
