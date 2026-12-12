package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.store.Profile
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonIconButton
import io.github.youndie.toon.component.ToonIconButtonVariant
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonSlider
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonSpeakerSize
import io.github.youndie.toon.component.ToonSpeakerSticker
import io.github.youndie.toon.component.ToonTextField
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeSpec

// B-52: «Кто это?» (`PisarNamingSheet`), the sheet that names one voice of a meeting: the voice, a
// fragment of it to hear, three of its lines; the people it may be — expected and silent, then known,
// nearest first — or a new name; or the same voice as another of the meeting's, or not now.

/** One person the voice may be, with the note beside the name: «в списке созвона», «похожий голос». */
class NamingCandidate(
    val name: String,
    val letter: String,
    val shape: Int,
    val color: Int,
    val note: String,
)

/** The voice's fragment to hear, [from] to [until] seconds into the meeting (B-58). */
data class NamingClip(
    val from: Double,
    val until: Double,
) {
    val length: Double get() = until - from
}

/** What the sheet shows of a voice. */
class NamingPage(
    val voice: MeetingPerson,
    val summary: String,
    val quotes: List<Pair<String, String>>,
    val expected: List<NamingCandidate>,
    val known: List<NamingCandidate>,
    val clip: NamingClip? = null,
)

/** How much of the voice's longest turn the sheet plays: enough to know a voice by. */
const val NAMING_CLIP_SECONDS = 15.0

/**
 * The voice's page from the meeting and the store: its turns' count and time, three of its lines, the
 * expected who never spoke, and the [known] people nearest first, the first marked «похожий голос» when
 * it is at least [near]. The fragment is the first [NAMING_CLIP_SECONDS] of its longest turn: a short turn
 * rarely carries a voice (B-58).
 */
fun namingPage(
    page: MeetingPage,
    voiceId: String,
    known: List<Pair<Profile, Double>>,
    near: Double,
): NamingPage {
    val voice = page.people.first { it.id == voiceId }
    val turns = page.turns.filter { it.speaker.id == voiceId }
    val lines = turns.flatMap { t -> t.paragraphs.map { timecode(t.seconds) to it } }
    val clip =
        turns
            .map { t -> t.seconds to end(t, page) }
            .maxByOrNull { (from, until) -> until - from }
            ?.let { (from, until) -> NamingClip(from, minOf(until, from + NAMING_CLIP_SECONDS)) }
    val expected =
        page.people
            .filter {
                it.silent
            }.map { NamingCandidate(it.name, it.letter, it.shape, it.color, "в списке созвона") }
    return NamingPage(
        voice,
        "${counted(lines.size, "реплика", "реплики", "реплик")} · ${spoken(turns, page)}",
        lines.take(3),
        expected,
        known.mapIndexed { i, (p, cos) ->
            NamingCandidate(p.name, p.name.take(1), i % 8, i % 3, if (i == 0 && cos >= near) "похожий голос" else "")
        },
        clip,
    )
}

/** Where [turn] ends: at the next turn, or at the meeting's end. */
private fun end(
    turn: MeetingTurn,
    page: MeetingPage,
): Double = page.turns.firstOrNull { it.seconds > turn.seconds }?.seconds ?: page.durationSeconds

/** How long the voice speaks: from each of its turns to the next turn, «3 мин 10 с». */
private fun spoken(
    turns: List<MeetingTurn>,
    page: MeetingPage,
): String {
    val total =
        turns
            .sumOf { t -> end(t, page) - t.seconds }
            .toLong()
    return if (total >= 60) "${total / 60} мин ${total % 60} с" else "$total с"
}

private val HEAD = ToonTypeSpec(26f, 30f, 400, display = true)
private val VOICE = ToonTypeSpec(17f, 22f, 800, display = false)
private val SMALL = ToonTypeSpec(13f, 18f, 500, display = false)
private val GROUP = ToonTypeSpec(11f, 14f, 800, display = false)
private val CANDIDATE = ToonTypeSpec(15f, 20f, 700, display = false)
private val NOTE = ToonTypeSpec(13f, 18f, 600, display = false)
private val QUOTE = ToonTypeSpec(15f, 22.5f, 400, display = false)
private val CLOCK = ToonTypeSpec(14f, 20f, 700, display = false)

/** The fragment's clock, «0:04 / 0:12». */
private fun clipClock(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    return "${s / 60}:%02d".format(s % 60)
}

/** How many lines of one of the voice's turns the sheet shows: a sample, not the transcript (B-58). */
private const val QUOTE_LINES = 3

/**
 * The sheet over the window under the design's scrim, 760 dp wide at most and 120 narrower than the
 * window, 6 dp above the title bar's foot — the place `PisarWindow` gives it. Held to the window, its
 * body scrolls between the head and the buttons (B-58). [onName] gives the voice a name; [onSame] says it
 * is another voice of the meeting, and without it that button is inert; [onSkip] leaves it, as Escape
 * does. The fragment plays with [onPlay] and [onPause], [clipAt] seconds into it, and [onSeek] moves
 * there.
 */
@Composable
fun NamingSheet(
    page: NamingPage,
    width: Dp,
    modifier: Modifier = Modifier,
    chosen: String? = page.known.firstOrNull { it.note.isNotEmpty() }?.name,
    onName: (String) -> Unit = {},
    onSame: (() -> Unit)? = null,
    onSkip: () -> Unit = {},
    clipPlaying: Boolean = false,
    clipAt: Double = 0.0,
    onPlay: () -> Unit = {},
    onPause: () -> Unit = {},
    onSeek: (Double) -> Unit = {},
) {
    val c = Toon.colors
    var pick by remember(page) { mutableStateOf(chosen) }
    var typed by remember(page) { mutableStateOf("") }
    val col = (width - 56.dp - 32.dp) / 2
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (detached: IllegalStateException) {
            // The field left before its first frame: there is nothing to focus.
        }
    }
    ToonPanel(
        modifier
            .width(width)
            .testTag("Speakers_Naming")
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                (e.type == KeyEventType.KeyDown && e.key == Key.Escape).also { if (it) onSkip() }
            },
        seed = 9,
    ) {
        Column(
            Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("naming-body"),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Column(Modifier.width(col), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToonText("Кто это?", HEAD)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ToonSpeakerSticker(
                            page.voice.letter,
                            kind = page.voice.kind,
                            shape = 4,
                            size = ToonSpeakerSize.Large,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ToonText(page.voice.name, VOICE)
                            ToonText(page.summary, SMALL, color = c.textMuted)
                        }
                    }
                    Row(
                        Modifier.offset(x = (-4).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val clip = page.clip
                        val length = clip?.length?.coerceAtLeast(0.1) ?: 1.0
                        ToonIconButton(
                            if (clipPlaying) ToonIcons.Pause else ToonIcons.Play,
                            if (clipPlaying) "Пауза" else "Послушать",
                            onClick = { if (clipPlaying) onPause() else onPlay() },
                            modifier = Modifier.testTag("naming-play"),
                            variant = ToonIconButtonVariant.Filled,
                            toggle = false,
                            enabled = clip != null,
                        )
                        ToonSlider(
                            (clipAt / length).toFloat().coerceIn(0f, 1f),
                            { onSeek(it * length) },
                            width = col - 48.dp - 10.dp - 90.dp - 10.dp,
                        )
                        ToonText(
                            "${clipClock(clipAt)} / ${clipClock(clip?.length ?: 0.0)}",
                            CLOCK,
                            maxLines = 1,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        page.quotes.forEach { (t, line) ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ToonText(t, SMALL, Modifier.width(48.dp).padding(top = 2.dp), color = c.textMuted)
                                ToonText(line, QUOTE, maxLines = QUOTE_LINES, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Column(Modifier.width(col), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Ожидались, но без голоса" to page.expected, "Известные участники" to page.known)
                        .filter { it.second.isNotEmpty() }
                        .forEach { (label, people) ->
                            ToonText(
                                label.uppercase(),
                                GROUP,
                                Modifier.padding(top = 10.dp, bottom = 4.dp),
                                color = c.textMuted,
                            )
                            people.forEach { p ->
                                val on = pick == p.name
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .background(
                                            if (on) c.chipSelected else c.surface.copy(alpha = 0f),
                                            androidx.compose.foundation.shape
                                                .RoundedCornerShape(12.dp),
                                        ).clickable { pick = p.name }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ToonSpeakerSticker(
                                        p.letter,
                                        shape = p.shape,
                                        color = p.color,
                                        size = ToonSpeakerSize.Small,
                                    )
                                    ToonText(p.name, CANDIDATE, Modifier.weight(1f), color = if (on) c.ink else c.text)
                                    if (p.note.isNotEmpty()) {
                                        ToonText(
                                            p.note,
                                            NOTE,
                                            color = if (on) c.ink else c.textMuted,
                                        )
                                    }
                                }
                            }
                        }
                    Box(Modifier.padding(top = 10.dp).offset(x = (-14).dp)) {
                        ToonTextField(typed, {
                            typed = it
                            if (it.isNotBlank()) pick = null
                        }, label = "Новое имя", width = col)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToonButton(
                    "Тот же голос, что и…",
                    onClick = { onSame?.invoke() },
                    variant = ToonButtonVariant.Text,
                    width = 230.dp,
                    // Choosing the other voice is not built yet (B-52); the store can merge them.
                    enabled = onSame != null,
                )
                ToonButton(
                    "Пропустить",
                    onClick = onSkip,
                    modifier = Modifier.testTag("naming-skip"),
                    variant = ToonButtonVariant.Text,
                    width = 140.dp,
                )
                Spacer(Modifier.weight(1f))
                val name = typed.trim().ifEmpty { pick }
                ToonButton(
                    name?.let { "Это ${it.substringBefore(' ')}" } ?: "Готово",
                    onClick = { name?.let(onName) ?: onSkip() },
                    modifier = Modifier.testTag("naming-ok"),
                    width = 200.dp,
                )
            }
        }
    }
}

/** What a sheet leaves free under it when it is as tall as the window allows. */
private val SHEET_BOTTOM = 24.dp

/** The sheet over [content]: the window under the scrim, the sheet where `PisarWindow` puts it. */
@Composable
fun NamingOver(
    sheet: @Composable (Dp) -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = WindowLayout.TitleBar - 6.dp,
) {
    val c = Toon.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(c.ink.copy(alpha = 0.45f)))
        val w = minOf(760.dp, maxWidth - 120.dp)
        // The bottom margin holds a tall sheet inside the window, its buttons on screen (B-58).
        Box(Modifier.align(Alignment.TopCenter).padding(top = top, bottom = SHEET_BOTTOM)) { sheet(w) }
    }
}
