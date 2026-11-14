package io.github.youndie.pisar.app.ui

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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.Segment
import io.github.youndie.pisar.store.Speaker
import io.github.youndie.toon.component.ToonDivider
import io.github.youndie.toon.component.ToonIconButton
import io.github.youndie.toon.component.ToonIconButtonVariant
import io.github.youndie.toon.component.ToonScrollbar
import io.github.youndie.toon.component.ToonSearchField
import io.github.youndie.toon.component.ToonSlider
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonSpeakerSize
import io.github.youndie.toon.component.ToonSpeakerSticker
import io.github.youndie.toon.component.ToonTranscriptTurn
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeSpec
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
 * of [total] in `primary`; the field in the header holds the query.
 */
class MeetingFind(
    val query: String,
    val total: Int,
    val currentTurn: Int,
    val onQuery: (String) -> Unit = {},
    val focus: FocusRequester? = null,
)

/**
 * [query] in this page as the design counts it: every occurrence in every paragraph, lower case, and the
 * first turn holding one; -1 when none does.
 */
fun MeetingPage.find(query: String): Pair<Int, Int> {
    val q = query.lowercase()
    if (q.isBlank()) return 0 to -1
    val total = turns.sumOf { t -> t.paragraphs.sumOf { p -> p.lowercase().windowed(q.length).count { it == q } } }
    return total to turns.indexOfFirst { t -> t.paragraphs.any { q in it.lowercase() } }
}

/** What the meeting view shows. */
class MeetingPage(
    val title: String,
    val facts: List<String>,
    val people: List<MeetingPerson>,
    val turns: List<MeetingTurn>,
    val durationSeconds: Double,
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
) {
    val c = Toon.colors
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
                // The design's row is 36 dp, or the find field's 40; Compose lays the 28/36 title out taller
                // than its CSS line box, so it is held to 36 and centred, as the browser centres it.
                Box(Modifier.weight(1f).height(36.dp), contentAlignment = Alignment.CenterStart) {
                    ToonText(
                        page.title,
                        TITLE,
                        Modifier.wrapContentHeight(unbounded = true),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (find != null) {
                    ToonSearchField(
                        find.query,
                        find.onQuery,
                        placeholder = "Найти в созвоне",
                        modifier = find.focus?.let { Modifier.focusRequester(it) } ?: Modifier,
                        count = if (find.total > 0) "1 из ${find.total}" else "",
                        keyHint = "⌘F",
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
                    modifier = Modifier.padding(start = 4.dp).size(32.dp),
                    toggle = false,
                    enabled = false,
                )
            }
        }
        ToonDivider(Modifier.offset(x = 18.dp, y = 142.dp), width = w - 36.dp)
        val list = rememberLazyListState()
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(
                    start = 14.dp,
                    end = 30.dp,
                    top = 148.dp,
                    bottom = 72.dp,
                ).testTag("meeting-turns"),
            state = list,
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        ) {
            itemsIndexed(page.turns) { i, t ->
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
                    currentMark = if (find != null && i == find.currentTurn) 0 else -1,
                    seed = i,
                )
            }
        }
        ToonScrollbar(list, Modifier.align(Alignment.TopEnd).padding(top = 156.dp, end = 10.dp, bottom = 80.dp))
        ToonDivider(
            Modifier.align(Alignment.BottomStart).offset(x = 18.dp, y = (-70).dp),
            width = w - 36.dp,
            weight = io.github.youndie.toon.component.ToonDividerWeight.S,
            seed = 1,
        )
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 28.dp, bottom = 12.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToonIconButton(
                ToonIcons.Play,
                contentDescription = "Слушать",
                variant = ToonIconButtonVariant.Filled,
                toggle = false,
            )
            Box(Modifier.width(112.dp)) {
                ToonText("${timecode(0.0)} / ${timecode(page.durationSeconds)}", NAME, maxLines = 1)
            }
            ToonSlider(0f, onValueChange = {}, width = w - 16.dp - 28.dp - 48.dp - 112.dp - 24.dp)
        }
    }
}
