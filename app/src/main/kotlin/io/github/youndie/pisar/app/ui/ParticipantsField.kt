package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.toon.component.ToonChip
import io.github.youndie.toon.component.ToonChipVariant
import io.github.youndie.toon.component.ToonTextField
import io.github.youndie.toon.icon.ToonIcons

/**
 * The names a field holds as typed (B-47): every part before a comma is a name, the part after the last
 * is still being typed.
 */
internal fun splitNames(text: String): Pair<List<String>, String> {
    val parts = text.split(',')
    return parts.dropLast(1).map { it.trim() }.filter { it.isNotEmpty() } to parts.last()
}

/**
 * The design's `PisarParticipantsField`: the owner as a chip with the microphone, each expected person as
 * a chip whose cross takes them away, and «Ожидаемые участники», where a comma ends a name. [onNames]
 * hears every name, the one still being typed included.
 */
@Composable
fun ParticipantsField(
    initial: List<String>,
    onNames: (List<String>) -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
    helper: String = "",
    enabled: Boolean = true,
) {
    var names by remember { mutableStateOf(initial) }
    var typing by remember { mutableStateOf("") }

    fun report() = onNames(names + listOfNotNull(typing.trim().takeIf { it.isNotEmpty() }))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FlowRow(Modifier.offset(x = (-12).dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToonChip("Я", variant = ToonChipVariant.Assist, icon = ToonIcons.Mic, enabled = enabled)
            names.forEach { name ->
                ToonChip(
                    name,
                    variant = ToonChipVariant.Input,
                    enabled = enabled,
                    onClick = {
                        names = names - name
                        report()
                    },
                )
            }
        }
        ToonTextField(
            typing,
            { text ->
                val (done, rest) = splitNames(text)
                names = names + done.filter { it !in names }
                typing = rest
                report()
            },
            label = "Ожидаемые участники",
            modifier = Modifier.offset(x = (-14).dp),
            helper = helper,
            width = width,
            enabled = enabled,
        )
    }
}
