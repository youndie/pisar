package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonTitleCard
import io.github.youndie.toon.component.ToonTitleCardVariant
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeSpec

/**
 * The design's `PisarPlaceholderView`: the empty title card with [title] and [sub], [note] under it, and
 * [button] when there is something to do. The card is 420 dp at most and 80 dp narrower than the pane,
 * 200 dp tall in a pane under 560. [inset] is what the caller already took around it of the design's 24 dp.
 */
@Composable
fun Placeholder(
    title: String,
    sub: String,
    note: String,
    modifier: Modifier = Modifier,
    button: String? = null,
    onButton: () -> Unit = {},
    buttonTag: String = "placeholder-button",
    inset: Dp = 0.dp,
) {
    BoxWithConstraints(modifier.fillMaxSize().padding(24.dp - inset), contentAlignment = Alignment.Center) {
        val pane = maxWidth + 48.dp
        val card = minOf(420.dp, pane - 80.dp)
        val tall = maxHeight + 48.dp >= 560.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToonTitleCard(
                variant = ToonTitleCardVariant.Empty,
                title = title,
                sub = sub,
                width = card,
                height = if (tall) 250.dp else 200.dp,
            )
            // The design's note: 15 px at weight 500, a 1.5 line, Cyrillic in the kit's backing face.
            ToonText(
                note,
                ToonTypeSpec(15f, 22.5f, 500, display = false),
                Modifier.widthIn(max = 420.dp),
                textAlign = TextAlign.Center,
            )
            if (button != null) {
                ToonButton(
                    button,
                    onClick = onButton,
                    modifier = Modifier.padding(top = 6.dp).testTag(buttonTag),
                    width = 220.dp,
                )
            }
        }
    }
}
