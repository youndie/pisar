package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/**
 * Fades what [scroll] has moved past an edge over [length], instead of a hard cut: the top once the list
 * has scrolled at all, the bottom while there is more below. Drawn as an alpha mask on an offscreen layer,
 * so it works on any background — the paper's texture included.
 */
fun Modifier.fadingEdges(
    scroll: ScrollState,
    length: Dp,
): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val fade = length.toPx().coerceAtMost(size.height / 2)
            if (scroll.value > 0) {
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = fade),
                    size = size.copy(height = fade),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (scroll.value < scroll.maxValue) {
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Black, Color.Transparent),
                        startY = size.height - fade,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, size.height - fade),
                    size = size.copy(height = fade),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
