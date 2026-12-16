package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.mcp.LiveText
import io.github.youndie.toon.component.ToonScrollbar
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonSpeakerSize
import io.github.youndie.toon.component.ToonSpeakerSticker
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeSpec

/**
 * A run of live text by one side of the call (B-80): the owner's microphone ([me]), or the call, whose
 * voices are told apart only after stop. [key] is the run's first line in `live.jsonl`, so a run keeps its
 * place in the list while it grows.
 */
@Stable
data class LiveTurn(
    val key: Int,
    val me: Boolean,
    val seconds: Double,
    val paragraphs: List<String>,
)

/** The settled live lines as the panel draws them: each run of one side's lines is one turn. */
fun liveTurns(lines: List<LiveText>): List<LiveTurn> {
    val turns = mutableListOf<LiveTurn>()
    for (line in lines) {
        val me = line.speakerId == "me"
        val last = turns.lastOrNull()
        turns +=
            if (last != null && last.me == me) {
                turns.removeLast().let { it.copy(paragraphs = it.paragraphs + line.text.trim()) }
            } else {
                LiveTurn(line.index, me, line.start, listOf(line.text.trim()))
            }
    }
    return turns
}

/**
 * The live text in the recording panel (B-80), in the space the panel leaves under the participants. A turn
 * that arrives while the reader is at the end scrolls into view; a reader who has scrolled up is left where
 * they are. The list's box does not change size when a line arrives, so nothing above it moves.
 */
@Composable
internal fun LiveTextPanel(
    turns: List<LiveTurn>,
    modifier: Modifier = Modifier,
) {
    val c = Toon.colors
    Column(modifier.testTag("panel-live"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToonText("ТЕКСТ ВО ВРЕМЯ ЗВОНКА", ToonTypeSpec(12f, 16f, 800, display = false))
            ToonText(
                "черновик · голоса — после остановки",
                ToonTypeSpec(13f, 16f, 600, display = false),
                color = c.textMuted,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (turns.isEmpty()) {
                ToonText(
                    "Текст появится, когда кто-то заговорит.",
                    ToonTypeSpec(15f, 22f, 500, display = false),
                    Modifier.testTag("panel-live-empty"),
                    color = c.textMuted,
                )
                return@Box
            }
            // Opened at the end, as the text was followed before the panel was drawn.
            val list = rememberLazyListState(initialFirstVisibleItemIndex = turns.lastIndex)
            // The text is followed while the turn that was last is in view: a reader who has scrolled it out
            // of view is left where they are. Its index is the count the list had before this change, so a
            // layout that already holds the new turn below it answers the same.
            val shown = remember { intArrayOf(turns.size) }
            val size = turns.size to turns.last().paragraphs.size
            LaunchedEffect(size) {
                val before = shown[0] - 1
                shown[0] = turns.size
                if (list.layoutInfo.visibleItemsInfo.any { it.index == before }) {
                    list.scrollToItem(turns.lastIndex, Int.MAX_VALUE)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().testTag("panel-live-turns"),
                state = list,
                contentPadding = PaddingValues(bottom = 4.dp, end = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(turns, key = { it.key }) { LiveTurnRow(it) }
            }
            ToonScrollbar(list, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun LiveTurnRow(turn: LiveTurn) {
    val c = Toon.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("panel-live-turn")) {
        ToonSpeakerSticker(
            if (turn.me) "Я" else "С",
            kind = if (turn.me) ToonSpeakerKind.Me else ToonSpeakerKind.Unnamed,
            size = ToonSpeakerSize.Small,
        )
        Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToonText(if (turn.me) "Я" else "Собеседник", ToonTypeSpec(14f, 20f, 800, display = false))
                ToonText(timecode(turn.seconds), ToonTypeSpec(13f, 20f, 600, display = false), color = c.textMuted)
            }
            turn.paragraphs.forEach {
                ToonText(it, ToonTypeSpec(15f, 23f, 500, display = false), Modifier.padding(top = 2.dp))
            }
        }
    }
}
