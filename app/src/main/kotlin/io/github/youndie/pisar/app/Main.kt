package io.github.youndie.pisar.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.youndie.appframe.AppFrame
import io.github.youndie.appframe.TitleBarStyle
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonStage
import io.github.youndie.toon.theme.ToonTheme
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale

/** The window and nothing in it yet: the shell research D6 settled, at the design's reference size. */
fun main() =
    application {
        ToonTheme {
            ToonTitleBarColors {
                AppFrame(
                    onCloseRequest = ::exitApplication,
                    state = rememberWindowState(size = DpSize(1280.dp, 800.dp)),
                    title = "pisar",
                    // macOS's own 28 dp clips the kit's 48 dp buttons; the design's bar is 52 dp (RQ8).
                    style = TitleBarStyle.forHost().copy(height = 52.dp),
                ) {
                    ToonStage(Modifier.fillMaxSize())
                }
            }
        }
    }

/**
 * appframe's title bar takes its colours and title type from `MaterialTheme` only; this one is
 * built from toon-ui's tokens, so no Material look reaches the screen (research §1.4, consequence 6).
 */
@Composable
internal fun ToonTitleBarColors(content: @Composable () -> Unit) {
    val c = Toon.colors
    val scheme =
        lightColorScheme(
            surfaceVariant = c.surface,
            onSurfaceVariant = c.text,
            surface = c.surface,
            onSurface = c.text,
            primary = c.primary,
            onPrimary = c.onPrimary,
        )
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(labelLarge = ToonTypeScale.Title.textStyle.copy(fontSize = 15.sp)),
        content = content,
    )
}
