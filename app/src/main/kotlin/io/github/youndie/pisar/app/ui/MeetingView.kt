package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.pisar.store.AudioDeletion
import io.github.youndie.pisar.store.AudioDeletionReason
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.Segment
import io.github.youndie.pisar.store.Speaker
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonDivider
import io.github.youndie.toon.component.ToonIconButton
import io.github.youndie.toon.component.ToonIconButtonVariant
import io.github.youndie.toon.component.ToonLink
import io.github.youndie.toon.component.ToonMenu
import io.github.youndie.toon.component.ToonMenuItem
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonProgress
import io.github.youndie.toon.component.ToonScrollbar
import io.github.youndie.toon.component.ToonSearchField
import io.github.youndie.toon.component.ToonSlider
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonSpeakerSize
import io.github.youndie.toon.component.ToonSpeakerSticker
import io.github.youndie.toon.component.ToonTextField
import io.github.youndie.toon.component.ToonTitleCard
import io.github.youndie.toon.component.ToonTitleCardVariant
import io.github.youndie.toon.component.ToonTranscriptTurn
import io.github.youndie.toon.component.ToonTurnAction
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIconWeight
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.theme.backed
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

// B-40: a meeting as the design's `PisarMeetingView` draws it in `Meeting_Content` — the header with the
// title, a line of facts and the people as stickers, the transcript of the kit's turns, and the player.
// The numbers are the design's `PISAR.layout`: the header 28 dp in and 22 down, 148 dp tall; the player
// 72 dp at the foot. Playing is B-44's; the player stands still until then.

/** One person of the header: a speaker of the meeting, or an expected one who never spoke. */
class MeetingPerson(
    val id: String,
    val name: String,
    val letter: String,
    val kind: ToonSpeakerKind,
    val shape: Int = 0,
    val color: Int = 0,
    val silent: Boolean = false,
)

/** A turn: one speaker's consecutive segments, from [seconds] in. */
class MeetingTurn(
    val speaker: MeetingPerson,
    val seconds: Double,
    val paragraphs: List<String>,
)

/**
 * A find in the open meeting (`Meeting_Find`): [query] marked in every turn, the match numbered [current]
 * (from 0, through the meeting in order) in `primary` with its turn on its plate; the field in the header
 * holds the query, Enter and Shift+Enter report a step of 1 or -1 to [onStep].
 */
class MeetingFind(
    val query: String,
    val current: Int = 0,
    val onQuery: (String) -> Unit = {},
    val onStep: (Int) -> Unit = {},
    val focus: FocusRequester? = null,
)

/** How many times [query] occurs in each turn, lower case, as the design counts it. */
fun MeetingPage.matchCounts(query: String): List<Int> {
    val q = query.lowercase()
    if (q.isBlank()) return turns.map { 0 }
    return turns.map { t -> t.paragraphs.sumOf { p -> p.lowercase().windowed(q.length).count { it == q } } }
}

/** Every occurrence of [query] in this page, and the first turn holding one; -1 when none does. */
fun MeetingPage.find(query: String): Pair<Int, Int> {
    val counts = matchCounts(query)
    return counts.sum() to counts.indexOfFirst { it > 0 }
}

/** Match number [current] of the page as (its turn, its number in the turn); null past the end. */
internal fun List<Int>.locate(current: Int): Pair<Int, Int>? {
    var left = current
    forEachIndexed { turn, n ->
        if (left < n) return turn to left
        left -= n
    }
    return null
}

/**
 * The meeting's audio as the player bar shows it: [playing] or not, at [seconds]; [onPlay] plays from a
 * second, [onPause] stops, [onSeek] moves without playing. Null [deleted] means the audio is there;
 * otherwise it is the line `Meeting_AudioDeleted` writes in the bar's place.
 */
class MeetingAudio(
    val playing: Boolean = false,
    val seconds: Double = 0.0,
    val onPlay: (Double) -> Unit = {},
    val onPause: () -> Unit = {},
    val onSeek: (Double) -> Unit = {},
    val deleted: String? = null,
)

/** The turn being heard at [seconds]: the last one that starts at or before it; -1 before the first. */
fun MeetingPage.turnAt(seconds: Double): Int = turns.indexOfLast { it.seconds <= seconds }

private val deletedDay by lazy { DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru")) }

/** «Аудио удалено 20 ноября по сроку хранения. Текст и имена остаются.», or by the owner's hand. */
fun audioDeletedLine(
    deletion: AudioDeletion,
    zone: ZoneId,
): String {
    val how = if (deletion.reason == AudioDeletionReason.Retention) " по сроку хранения" else ""
    return "Аудио удалено ${deletion.at.atZone(zone).format(deletedDay)}$how. Текст и имена остаются."
}

/**
 * Edits of the meeting's people (B-45). [adding] is the add field's text while it is open
 * (`Meeting_AddParticipant`), with [suggestions] for it; [reassigning] is the turn whose speaker is being
 * chosen (`Meeting_ReassignTurn`). [onAdd] adds a name, [onReassign] gives a turn to one.
 */
class MeetingEdit(
    val adding: String? = null,
    val onAdding: (String?) -> Unit = {},
    val suggestions: List<String> = emptyList(),
    val onAdd: (String) -> Unit = {},
    val reassigning: Int? = null,
    val onReassigning: (Int?) -> Unit = {},
    val onReassign: (Int, String) -> Unit = { _, _ -> },
    val onNameVoice: (String) -> Unit = {},
    /** The name a profile gave a voice, taken back (`Meeting_AutoNamed`, B-51). */
    val onUndoAutoName: (String) -> Unit = {},
    /** The meeting's new title (B-59). */
    val onRetitle: (String) -> Unit = {},
)

/** The names a turn can be given to: everyone of the header but the owner. */
internal fun MeetingPage.reassignable(): List<String> = people.filter { it.kind != ToonSpeakerKind.Me }.map { it.name }

/**
 * The meeting's [title] in the header, renamed in place (B-59): a click on it or on its pencil makes it a
 * field; Enter or a click away gives the trimmed text to [onRetitle] when it is not blank and differs,
 * Escape leaves the title as it was.
 */
@Composable
private fun MeetingTitle(
    title: String,
    onRetitle: (String) -> Unit,
) {
    val c = Toon.colors
    var editing by remember(title) { mutableStateOf(false) }
    // The new title, shown until the store's comes back with it.
    var shown by remember(title) { mutableStateOf(title) }
    if (!editing) {
        Row(
            Modifier
                .testTag("meeting-title")
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable { editing = true },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ToonText(
                shown,
                TITLE,
                Modifier.weight(1f, fill = false).wrapContentHeight(unbounded = true),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ToonIcon(ToonIcons.Edit, contentDescription = "Переименовать", size = 20.dp, color = c.textMuted)
        }
        return
    }
    val typed = remember(title) { TextFieldState(shown, TextRange(0, shown.length)) }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }

    fun done(keep: Boolean) {
        if (!editing) return
        editing = false
        val clean = typed.text.toString().trim()
        if (keep && clean.isNotEmpty() && clean != shown) {
            shown = clean
            onRetitle(clean)
        }
    }
    // The title's Cyrillic in the kit's backing face while it is as it was, as the recording panel does (B-39).
    val backed = rememberUpdatedState(TITLE.backed(shown))
    BasicTextField(
        state = typed,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("meeting-title-edit")
                .focusRequester(focus)
                .onFocusChanged {
                    if (focused && !it.isFocused) done(keep = true)
                    focused = it.isFocused
                }.onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            done(keep = true)
                            true
                        }

                        Key.Escape -> {
                            done(keep = false)
                            true
                        }

                        else -> {
                            false
                        }
                    }
                },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TITLE.textStyle.copy(color = c.text),
        cursorBrush = SolidColor(c.text),
        outputTransformation = remember { BackedTitle(backed) },
    )
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (detached: IllegalStateException) {
            // The field left before its first frame: there is nothing to focus.
        }
    }
}

/**
 * What the meeting view shows. [autoNamed] are the voices a profile named, which the owner can undo
 * (`Meeting_AutoNamed`); [unnamed] the ids of the voices that spoke with no name (`Meeting_UnnamedSpeakers`).
 */
class MeetingPage(
    val title: String,
    val facts: List<String>,
    val people: List<MeetingPerson>,
    val turns: List<MeetingTurn>,
    val durationSeconds: Double,
    val autoNamed: List<MeetingPerson> = emptyList(),
    val unnamed: List<String> = emptyList(),
)

private val russian = Locale.forLanguageTag("ru")
private val day = DateTimeFormatter.ofPattern("EEE, d MMMM", russian)
private val clock = DateTimeFormatter.ofPattern("HH:mm", russian)

/** «00:37», «1:02:05»: the design's time of a turn and of the player. */
internal fun timecode(seconds: Double): String {
    val s = seconds.roundToLong().coerceAtLeast(0)
    val mmss = "%02d:%02d".format(s % 3600 / 60, s % 60)
    return if (s >= 3600) "${s / 3600}:$mmss" else mmss
}

/** «1 голос», «3 голоса», «6 голосов». */
internal fun voices(n: Int): String {
    val word =
        when {
            n % 100 in 11..14 -> "голосов"
            n % 10 == 1 -> "голос"
            n % 10 in 2..4 -> "голоса"
            else -> "голосов"
        }
    return "$n $word"
}

/**
 * The page of a stored meeting: the owner is «Я», a voice with a name is that name, one without is
 * «Голос N»; an expected participant who never spoke stands silent at the end. The stickers take their
 * shapes and accents in the order the speakers come, as the design's sample hands them out.
 */
fun meetingPage(
    meeting: Meeting,
    speakers: List<Speaker>,
    segments: List<Segment>,
    zone: ZoneId,
): MeetingPage {
    var named = 0
    val people =
        speakers.associate { s ->
            s.id to
                when {
                    s.id == "me" -> {
                        MeetingPerson(s.id, "Я", "Я", ToonSpeakerKind.Me)
                    }

                    s.name != null -> {
                        val i = named++
                        MeetingPerson(s.id, s.name!!, s.name!!.take(1), ToonSpeakerKind.Named, i % 8, i % 3)
                    }

                    else -> {
                        val n = s.id.substringAfterLast('-')
                        MeetingPerson(s.id, "Голос $n", n, ToonSpeakerKind.Unnamed)
                    }
                }
        }
    val spoke = segments.map { it.speakerId }.toSet()
    val silent =
        meeting.participants
            .filter { name -> speakers.none { it.name == name } }
            .map { MeetingPerson("expected:$it", it, it.take(1), ToonSpeakerKind.Unnamed, silent = true) }
    val turns = mutableListOf<MeetingTurn>()
    for (s in segments) {
        val last = turns.lastOrNull()
        val who = people[s.speakerId] ?: MeetingPerson(s.speakerId, s.speakerId, "?", ToonSpeakerKind.Unnamed)
        if (last != null && last.speaker.id == s.speakerId) {
            turns[turns.size - 1] = MeetingTurn(last.speaker, last.seconds, last.paragraphs + s.text)
        } else {
            turns += MeetingTurn(who, s.startSeconds, listOf(s.text))
        }
    }
    val start = meeting.startedAt.atZone(zone)
    val end = start.plusSeconds(meeting.durationSeconds.roundToLong())
    val speaking = people.values.filter { it.id in spoke }
    return MeetingPage(
        title = meeting.title,
        facts =
            listOf(
                start.format(day).replaceFirstChar { it.titlecase(russian) },
                "${start.format(clock)}–${end.format(clock)}",
                minutes(meeting.durationSeconds),
                sourceName(meeting.source),
                voices(speaking.size),
            ),
        people = speakers.mapNotNull { people[it.id] } + silent,
        turns = turns,
        durationSeconds = meeting.durationSeconds,
        autoNamed = speakers.filter { it.autoNamed && it.name != null && it.id in spoke }.mapNotNull { people[it.id] },
        unnamed = speaking.filter { it.kind == ToonSpeakerKind.Unnamed }.map { it.id },
    )
}

private val TITLE = ToonTypeSpec(28f, 36f, 400, display = true)
private val FACT = ToonTypeSpec(14f, 20f, 600, display = false)
private val NAME = ToonTypeSpec(14f, 20f, 700, display = false)

/** The meeting view, on the content's panel. */
@Composable
fun MeetingView(
    page: MeetingPage,
    modifier: Modifier = Modifier,
    find: MeetingFind? = null,
    progress: MeetingProgress? = null,
    audio: MeetingAudio = MeetingAudio(),
    edit: MeetingEdit = MeetingEdit(),
) {
    val c = Toon.colors
    val counts = remember(page, find?.query) { find?.let { page.matchCounts(it.query) } }
    val total = counts?.sum() ?: 0
    val at = counts?.let { it.locate(find!!.current.mod(maxOf(1, total))) }
    BoxWithConstraints(modifier.fillMaxSize().testTag("Meeting_Content")) {
        val w = maxWidth
        Column(
            Modifier.padding(start = 28.dp, end = 28.dp, top = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // The design's row is 36 dp, or the find field's 40; the title is held to 36 and centred.
                Box(Modifier.weight(1f).height(36.dp), contentAlignment = Alignment.CenterStart) {
                    MeetingTitle(page.title, edit.onRetitle)
                }
                if (find != null) {
                    ToonSearchField(
                        find.query,
                        find.onQuery,
                        placeholder = "Найти в созвоне",
                        modifier = find.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                        count = if (total > 0) "${find.current.mod(total) + 1} из $total" else "",
                        keyHint = LocalHost.current.keys("⌘F"),
                        onNext = find.onStep,
                        width = 300.dp,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                page.facts.forEach { ToonText(it, FACT, color = c.textMuted, maxLines = 1) }
            }
            Row(
                Modifier.height(48.dp).offset(x = (-8).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                page.people.forEach { p ->
                    Row(
                        Modifier.height(40.dp).padding(start = 8.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToonSpeakerSticker(
                            p.letter,
                            kind = p.kind,
                            shape = p.shape,
                            color = p.color,
                            size = ToonSpeakerSize.Small,
                        )
                        val muted = p.silent || p.kind == ToonSpeakerKind.Unnamed
                        ToonText(p.name, NAME, color = if (muted) c.textMuted else c.text, maxLines = 1)
                    }
                }
                // Adding a participant is B-45's; the place and the 32 dp are the design's.
                ToonIconButton(
                    ToonIcons.Plus,
                    contentDescription = "Добавить участника",
                    modifier = Modifier.padding(start = 4.dp).size(32.dp).testTag("meeting-add"),
                    onClick = { edit.onAdding(if (edit.adding == null) "" else null) },
                    toggle = false,
                )
            }
        }
        ToonDivider(Modifier.offset(x = 18.dp, y = 142.dp), width = w - 36.dp)
        val banner = progress == null && (page.autoNamed.isNotEmpty() || page.unnamed.isNotEmpty())
        // The design's list starts 64 dp lower under a banner: 6 dp, its 52, and 6.
        val listTop = if (banner) 212.dp else 148.dp
        if (banner) {
            VoiceBanner(
                page,
                edit,
                Modifier.padding(start = 18.dp, end = 28.dp, top = 154.dp).fillMaxWidth().zIndex(1f),
            )
        }
        if (edit.adding !=
            null
        ) {
            AddParticipant(edit, Modifier.align(Alignment.TopEnd).padding(top = 134.dp, end = 28.dp).zIndex(2f))
        }
        if (progress != null) {
            ProgressPane(progress)
            return@BoxWithConstraints
        }
        val list = rememberLazyListState()
        // A step brings the current match into view when it is not in it; opening the find leaves the
        // transcript where it stands, as the design draws `Meeting_Find` and `Library_SearchResults`.
        var stepped by remember(find?.query) { mutableStateOf<Int?>(null) }
        LaunchedEffect(find?.current, find?.query) {
            val now = find?.current
            if (stepped != null && now != stepped) {
                val turn = at?.first
                if (turn != null &&
                    list.layoutInfo.visibleItemsInfo.none { it.index == turn }
                ) {
                    list.animateScrollToItem(turn)
                }
            }
            stepped = now
        }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(
                    start = 14.dp,
                    end = 30.dp,
                    top = listTop,
                    bottom = 72.dp,
                ).testTag("meeting-turns"),
            state = list,
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        ) {
            val playingTurn = page.turnAt(audio.seconds)
            itemsIndexed(page.turns) { i, t ->
                Box(Modifier.zIndex(if (edit.reassigning == i) 1f else 0f)) {
                    ToonTranscriptTurn(
                        speaker = t.speaker.name,
                        paragraphs = t.paragraphs,
                        modifier = Modifier.fillMaxWidth(),
                        letter = t.speaker.letter,
                        kind = t.speaker.kind,
                        shape = t.speaker.shape,
                        color = t.speaker.color,
                        time = timecode(t.seconds),
                        mark = find?.query.orEmpty(),
                        currentMark = if (at != null && i == at.first) at.second else -1,
                        playing = audio.playing && i == playingTurn,
                        audio = audio.deleted == null,
                        onAction = {
                            when (it) {
                                ToonTurnAction.Play -> audio.onPlay(t.seconds)
                                ToonTurnAction.Reassign -> edit.onReassigning(i)
                                ToonTurnAction.Name, ToonTurnAction.Rename -> edit.onNameVoice(t.speaker.id)
                                else -> Unit
                            }
                        },
                        seed = i,
                    )
                    if (edit.reassigning == i) {
                        val names = page.reassignable()
                        ToonMenu(
                            names.map { ToonMenuItem(it, ToonIcons.Person) } +
                                ToonMenuItem("Новый участник", ToonIcons.Plus),
                            Modifier
                                .align(Alignment.TopEnd)
                                .floatingMenu()
                                .padding(top = 40.dp, end = 4.dp)
                                .testTag("meeting-reassign"),
                            width = 250.dp,
                            onSelect = { k ->
                                edit.onReassigning(null)
                                if (k < names.size) edit.onReassign(i, names[k]) else edit.onAdding("")
                            },
                        )
                    }
                }
            }
        }
        ToonScrollbar(list, Modifier.align(Alignment.TopEnd).padding(top = listTop + 8.dp, end = 10.dp, bottom = 80.dp))
        ToonDivider(
            Modifier.align(Alignment.BottomStart).offset(x = 18.dp, y = (-70).dp),
            width = w - 36.dp,
            weight = io.github.youndie.toon.component.ToonDividerWeight.S,
            seed = 1,
        )
        if (audio.deleted != null) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 28.dp, end = 28.dp, bottom = 12.dp).height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ToonIcon(ToonIcons.Delete, contentDescription = null, size = 22.dp, color = c.textMuted)
                ToonText(audio.deleted, FACT, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            return@BoxWithConstraints
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 28.dp, bottom = 12.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToonIconButton(
                if (audio.playing) ToonIcons.Pause else ToonIcons.Play,
                contentDescription = if (audio.playing) "Пауза" else "Слушать",
                onClick = { if (audio.playing) audio.onPause() else audio.onPlay(audio.seconds) },
                variant = ToonIconButtonVariant.Filled,
                toggle = false,
            )
            Box(Modifier.width(112.dp)) {
                ToonText("${timecode(audio.seconds)} / ${timecode(page.durationSeconds)}", NAME, maxLines = 1)
            }
            val length = page.durationSeconds.coerceAtLeast(1.0)
            ToonSlider(
                (audio.seconds / length).toFloat().coerceIn(0f, 1f),
                onValueChange = { audio.onSeek(it * length) },
                width = w - 16.dp - 28.dp - 48.dp - 112.dp - 24.dp,
            )
        }
    }
}

/** What stands in the meeting's place before its transcript (`Meeting_Processing`, `Meeting_Failed`). */
sealed interface MeetingProgress {
    /** The pipeline's three stages: each «Готово», «46%» or «Ждёт», with its bar. */
    class Stages(
        val stages: List<Stage>,
    ) : MeetingProgress

    class Stage(
        val label: String,
        val status: String,
        val value: Float,
    )

    /** Processing stopped: [reason] under «Не получилось», a retry and the recording's log. */
    class Failed(
        val reason: String,
        val onRetry: () -> Unit,
        val onLog: () -> Unit,
    ) : MeetingProgress
}

private val STAGE_LABELS =
    mapOf(
        PipelineStage.Transcription to "Распознавание речи",
        PipelineStage.Diarization to "Разделение по голосам",
        PipelineStage.VoiceMatching to "Сопоставление с известными голосами",
    )

/** The stages as `Meeting_Processing` lists them while [stage] runs at [fraction]. */
fun stagesAt(
    stage: PipelineStage,
    fraction: Double,
): MeetingProgress.Stages =
    MeetingProgress.Stages(
        PipelineStage.entries.map { s ->
            when {
                s.ordinal < stage.ordinal -> {
                    MeetingProgress.Stage(STAGE_LABELS.getValue(s), "Готово", 1f)
                }

                s == stage && fraction < 0 -> {
                    // Running with no count yet: diarization's segmentation pass (Progress.UNMEASURED).
                    MeetingProgress.Stage(STAGE_LABELS.getValue(s), "Размечаю речь", 0f)
                }

                s == stage -> {
                    MeetingProgress.Stage(
                        STAGE_LABELS.getValue(s),
                        "${(fraction * 100).roundToLong()}%",
                        fraction.toFloat(),
                    )
                }

                else -> {
                    MeetingProgress.Stage(STAGE_LABELS.getValue(s), "Ждёт", 0f)
                }
            }
        },
    )

/**
 * The page of a recording not yet in the store, from its `meta.json`: the title, the day, the hours and
 * the app, the owner and the expected participants. Null when the file cannot be read.
 */
fun recordingPage(
    directory: File,
    zone: ZoneId,
): MeetingPage? {
    val meta =
        runCatching { Json.parseToJsonElement(directory.resolve("meta.json").readText()).jsonObject }.getOrNull()
            ?: return null

    fun text(key: String) = meta[key]?.jsonPrimitive?.contentOrNull
    val started = text("startedAt")?.let(Instant::parse)?.atZone(zone) ?: return null
    // The recorder writes the end into end.json, not meta.json; a recording still running has neither.
    val end =
        runCatching { Json.parseToJsonElement(directory.resolve("end.json").readText()).jsonObject }.getOrNull()
    val ended =
        (text("endedAt") ?: end?.get("endedAt")?.jsonPrimitive?.contentOrNull)
            ?.let(Instant::parse)
            ?.atZone(zone) ?: started
    val seconds = (ended.toEpochSecond() - started.toEpochSecond()).toDouble()
    val expected = meta["participants"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
    val people =
        listOf(MeetingPerson("me", "Я", "Я", ToonSpeakerKind.Me)) +
            expected.mapIndexed { i, name ->
                MeetingPerson(
                    "expected:$name",
                    name,
                    name.take(1),
                    ToonSpeakerKind.Named,
                    i % 8,
                    i % 3,
                )
            }
    return MeetingPage(
        title = text("title").orEmpty(),
        facts =
            listOf(
                started.format(day).replaceFirstChar { it.titlecase(russian) },
                "${started.format(clock)}–${ended.format(clock)}",
                minutes(seconds),
                sourceName(text("source").orEmpty()),
            ),
        people = people,
        turns = emptyList(),
        durationSeconds = seconds,
    )
}

private val PROGRESS_HEAD = ToonTypeSpec(24f, 28.8f, 400, display = true)
private val STAGE_TEXT = ToonTypeSpec(15f, 20f, 700, display = false)
private val NOTE_SMALL = ToonTypeSpec(14f, 21f, 500, display = false)
private val NOTE = ToonTypeSpec(15f, 22.5f, 500, display = false)

/** `Meeting_Processing` and `Meeting_Failed` below the header, from 148 dp down to 28 dp above the foot. */
@Composable
private fun ProgressPane(
    progress: MeetingProgress,
    modifier: Modifier = Modifier,
) {
    val c = Toon.colors
    Box(modifier.fillMaxSize().padding(top = 148.dp, bottom = 28.dp), contentAlignment = Alignment.Center) {
        when (progress) {
            is MeetingProgress.Stages -> {
                Column(
                    Modifier.width(440.dp).testTag("Meeting_Processing"),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    ToonText("Обрабатываю запись", PROGRESS_HEAD)
                    progress.stages.forEach { s ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                ToonText(s.label, STAGE_TEXT)
                                ToonText(s.status, STAGE_TEXT, color = if (s.value >= 1f) c.text else c.textMuted)
                            }
                            ToonProgress(value = s.value, width = 440.dp)
                        }
                    }
                    ToonText(
                        "Транскрипт появится здесь. Окно можно закрыть: обработка продолжится, а по готовности придёт уведомление.",
                        NOTE_SMALL,
                        color = c.textMuted,
                    )
                }
            }

            is MeetingProgress.Failed -> {
                Column(
                    Modifier.testTag("Meeting_Failed"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ToonTitleCard(
                        variant = ToonTitleCardVariant.Empty,
                        title = "Не получилось",
                        sub = progress.reason,
                        width = 420.dp,
                        height = 250.dp,
                    )
                    ToonText(
                        "Аудио сохранено. Повторная попытка начнёт обработку заново.",
                        NOTE,
                        Modifier.widthIn(max = 420.dp),
                        textAlign = TextAlign.Center,
                    )
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToonButton("Повторить", onClick = progress.onRetry, width = 170.dp)
                        ToonButton(
                            "Открыть лог",
                            onClick = progress.onLog,
                            variant = ToonButtonVariant.Text,
                            width = 150.dp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * `Meeting_AddParticipant`: a field on a paper card under the header's «+», the names it may mean under
 * it, and «Новый участник «…»» for one it does not know.
 */

/**
 * The banner over the transcript (B-51): the voices a profile named, each with «Отменить»
 * (`Meeting_AutoNamed`); else how many voices have no name, and «Дать имена», which opens the naming sheet
 * on the first of them (`Meeting_UnnamedSpeakers`). The design's `sheet` filled with `chipSelected`, in ink.
 */
@Composable
private fun VoiceBanner(
    page: MeetingPage,
    edit: MeetingEdit,
    modifier: Modifier,
) {
    val c = Toon.colors
    val auto = page.autoNamed.isNotEmpty()
    ToonPanel(
        modifier.testTag(if (auto) "Meeting_AutoNamed" else "Meeting_UnnamedSpeakers"),
        fill = c.chipSelected,
        shadow = 3.dp,
        radii = BANNER_RADII,
    ) {
        Row(
            Modifier.height(52.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToonIcon(
                if (auto) ToonIcons.Check else ToonIcons.Warning,
                contentDescription = null,
                size = 22.dp,
                weight = ToonIconWeight.Bold,
                color = c.ink,
            )
            if (auto) {
                ToonText("Узнаны по голосу:", BANNER, color = c.ink, maxLines = 1, softWrap = false)
                page.autoNamed.forEach { p ->
                    Row(
                        Modifier.padding(start = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToonSpeakerSticker(
                            p.letter,
                            kind = p.kind,
                            shape = p.shape,
                            color = p.color,
                            size = ToonSpeakerSize.Small,
                        )
                        ToonText(p.name, BANNER, color = c.ink, maxLines = 1, softWrap = false)
                        ToonLink(
                            "Отменить",
                            { edit.onUndoAutoName(p.id) },
                            Modifier.testTag("meeting-undo-${p.id}"),
                            spec = BANNER,
                            color = c.ink,
                            underline = c.ink,
                        )
                    }
                }
            } else {
                val n = page.unnamed.size
                ToonText("${voices(n)} без имени.", BANNER, color = c.ink, maxLines = 1, softWrap = false)
                ToonLink(
                    "Дать имена",
                    { edit.onNameVoice(page.unnamed.first()) },
                    Modifier.testTag("meeting-name-voices"),
                    spec = BANNER_ACTION,
                    color = c.ink,
                    underline = c.ink,
                )
            }
        }
    }
}

private val BANNER = ToonTypeSpec(15f, 18f, 700, display = false)
private val BANNER_ACTION = ToonTypeSpec(15f, 18f, 800, display = false)

@Composable
private fun AddParticipant(
    edit: MeetingEdit,
    modifier: Modifier = Modifier,
) {
    val typed = edit.adding.orEmpty()
    val names = edit.suggestions.filter { typed.isNotBlank() && it.contains(typed, ignoreCase = true) }.take(5)
    Box(modifier.width(340.dp).testTag("Meeting_AddParticipant")) {
        ToonPanel(Modifier.fillMaxWidth().height(140.dp), seed = 5) {
            Box(Modifier.padding(start = 20.dp, top = 34.dp, end = 18.dp)) {
                ToonTextField(typed, { edit.onAdding(it) }, label = "Добавить участника", width = 300.dp)
            }
        }
        if (typed.isNotBlank()) {
            ToonMenu(
                names.map { ToonMenuItem(it, ToonIcons.Person) } +
                    ToonMenuItem("Новый участник «$typed»", ToonIcons.Plus),
                Modifier.padding(start = 16.dp, top = 112.dp),
                width = 300.dp,
                onSelect = { k ->
                    edit.onAdd(if (k < names.size) names[k] else typed.trim())
                    edit.onAdding(null)
                },
            )
        }
    }
}

/** Laid out at its full height but taking none: a menu over the turns after it, not pushing them down. */
internal fun Modifier.floatingMenu(): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        layout(placeable.width, 0) { placeable.place(0, 0) }
    }
