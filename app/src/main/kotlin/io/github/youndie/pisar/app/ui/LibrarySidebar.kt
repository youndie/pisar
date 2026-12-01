package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.SearchHit
import io.github.youndie.toon.component.ToonSidebar
import io.github.youndie.toon.component.ToonSidebarGroup
import io.github.youndie.toon.component.ToonSidebarItem
import io.github.youndie.toon.component.ToonSidebarNav
import io.github.youndie.toon.component.ToonSidebarRecording
import io.github.youndie.toon.component.ToonSidebarSnippet
import io.github.youndie.toon.icon.ToonIcons
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

// B-26: the sidebar of every window but onboarding, as the design's Library page draws it — the
// meetings by day under a search field, the recording pinned above them, navigation at the foot.
// Its other states (search results, a selected meeting) need the meeting view, which is not built.

/** The navigation rows' ids. */
const val NAV_SETTINGS = "settings"

private val russian = Locale.forLanguageTag("ru")
private val time = DateTimeFormatter.ofPattern("HH:mm", russian)
private val day = DateTimeFormatter.ofPattern("EEE, d MMMM", russian)

/**
 * [meetings] as the sidebar lists them: newest first, under «Сегодня», «Вчера», then «Пн, 9 ноября»,
 * each row titled by its meeting, with «10:30 · 22 мин · Zoom» under it — the design's sample's form.
 */
fun libraryGroups(
    meetings: List<Meeting>,
    today: LocalDate,
    zone: ZoneId,
): List<ToonSidebarGroup> =
    meetings
        .sortedByDescending { it.startedAt }
        .groupBy { it.startedAt.atZone(zone).toLocalDate() }
        .map { (date, rows) ->
            ToonSidebarGroup(dayLabel(date, today), rows.map { ToonSidebarItem(it.id, it.title, meta(it, zone)) })
        }

private fun dayLabel(
    date: LocalDate,
    today: LocalDate,
): String =
    when (date) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> date.format(day).replaceFirstChar { it.titlecase(russian) }
    }

private fun meta(
    meeting: Meeting,
    zone: ZoneId,
): String =
    listOf(
        meeting.startedAt.atZone(zone).format(time),
        minutes(meeting.durationSeconds),
        sourceName(meeting.source),
    ).joinToString(" · ")

/** «22 мин», «1 ч 12 мин», «2 ч»; a call shorter than a minute is «1 мин». */
internal fun minutes(seconds: Double): String {
    val total = (seconds / 60).roundToLong().coerceAtLeast(1)
    return when {
        total < 60 -> "$total мин"
        total % 60 == 0L -> "${total / 60} ч"
        else -> "${total / 60} ч ${total % 60} мин"
    }
}

/** The app a meeting was recorded from, by the companion's source id, `app:` or not; an unknown one by its id. */
internal fun sourceName(id: String): String =
    // The companion names an application's source `app:<bundle id>` (companion protocol, listSources).
    when (id.removePrefix("app:")) {
        "us.zoom.xos" -> "Zoom"
        "com.google.Chrome" -> "Google Meet"
        "system" -> "Весь звук системы"
        else -> id
    }

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", russian)

/** «1 созвон», «3 созвона», «5 созвонов»; [few] and [many] for the other nouns the sidebar counts. */
internal fun counted(
    n: Int,
    one: String,
    few: String,
    many: String,
): String {
    val word =
        when {
            n % 100 in 11..14 -> many
            n % 10 == 1 -> one
            n % 10 in 2..4 -> few
            else -> many
        }
    return "$n $word"
}

/** A speaker as the search's snippet names them: «Я», the name, or «Голос N». */
private fun speakerOf(hit: SearchHit): String =
    when {
        hit.segment.speakerId == "me" -> "Я"
        hit.segment.speakerName != null -> hit.segment.speakerName!!
        else -> "Голос ${hit.segment.speakerId.substringAfterLast('-')}"
    }

/**
 * The line of [text] around its first word that a term of [query] begins — the stem, its last two letters
 * dropped, as the store's search matches inflected forms — with up to two words before it.
 */
internal fun snippet(
    speaker: String,
    text: String,
    query: String,
): ToonSidebarSnippet? {
    val terms =
        query
            .lowercase()
            .split(
                Regex("\\s+"),
            ).filter { it.isNotBlank() }
            .map { it.take(maxOf(3, it.length - 2)) }
    val words = text.split(' ')
    val i =
        words.indexOfFirst { w ->
            val lw = w.lowercase().trimStart('«', '(', '"')
            terms.any { lw.startsWith(it) }
        }
    if (i < 0) return null
    val lead = words.subList(maxOf(0, i - 2), i).joinToString(" ")
    val word = words[i].trimEnd(',', '.', '!', '?', ':', ';', '»', ')')
    val after = words[i].removePrefix(word) + words.drop(i + 1).joinToString(" ", prefix = " ")
    return ToonSidebarSnippet("$speaker: " + if (lead.isEmpty()) "" else "$lead ", word, after.trimEnd())
}

/**
 * [query] across the library as the sidebar lists it (`Library_SearchResults`): one group, «Найдено в N
 * созвонах», a row per meeting in the store's order with «Сегодня · 14 совпадений» and the first match's
 * snippet; an empty list when nothing matched (`Library_NoResults`).
 */
fun librarySearch(
    hits: List<SearchHit>,
    meetings: List<Meeting>,
    query: String,
    today: LocalDate,
    zone: ZoneId,
): List<ToonSidebarGroup> {
    val byMeeting = hits.groupBy { it.segment.meetingId }
    if (byMeeting.isEmpty()) return emptyList()
    val titles = meetings.associateBy { it.id }
    val items =
        byMeeting.map { (id, found) ->
            val first = found.first()
            val date = first.meetingStartedAt.atZone(zone).toLocalDate()
            val day =
                when (date) {
                    today -> "Сегодня"
                    today.minusDays(1) -> "Вчера"
                    else -> date.format(dayMonth)
                }
            ToonSidebarItem(
                id,
                titles[id]?.title ?: first.meetingTitle,
                "$day · ${counted(found.size, "совпадение", "совпадения", "совпадений")}",
                found.firstNotNullOfOrNull { snippet(speakerOf(it), it.segment.text, query) },
            )
        }
    return listOf(ToonSidebarGroup("Найдено в ${counted(items.size, "созвоне", "созвонах", "созвонах")}", items))
}

/**
 * The window's sidebar: [groups] with the meeting [selected] on its plate, [recording] pinned above them
 * while one runs, and the settings row at the foot, selected while [settingsOpen]. The search field holds what is typed in [query].
 */
@Composable
fun LibrarySidebar(
    groups: List<ToonSidebarGroup>,
    width: Dp,
    query: String,
    onQuery: (String) -> Unit,
    settingsOpen: Boolean,
    onNav: (String) -> Unit,
    speakersOpen: Boolean = false,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onSelect: (String) -> Unit = {},
    recording: ToonSidebarRecording? = null,
    results: List<ToonSidebarGroup>? = null,
    /** The search field's, which ⌘K focuses (B-73). */
    searchFocus: FocusRequester? = null,
) {
    val none = results != null && results.isEmpty()
    ToonSidebar(
        groups = groups,
        selected = selected,
        onSelect = onSelect,
        query = query,
        onQuery = onQuery,
        results = results,
        count =
            results
                ?.firstOrNull()
                ?.items
                ?.size
                ?.let { counted(it, "созвон", "созвона", "созвонов") } ?: "",
        modifier = modifier,
        recording = recording,
        nav =
            listOf(
                ToonSidebarNav(NAV_SPEAKERS, "Голоса", ToonIcons.Person),
                ToonSidebarNav(NAV_SETTINGS, "Настройки", ToonIcons.Settings),
            ),
        selectedNav =
            when {
                speakersOpen -> NAV_SPEAKERS
                settingsOpen -> NAV_SETTINGS
                else -> null
            },
        onNav = onNav,
        placeholder = "Поиск по созвонам",
        // The kit's default is the Mac's «⌘K»; on Windows it reads Ctrl+K (B-72).
        keyHint = LocalHost.current.keys("⌘K"),
        searchFocus = searchFocus,
        emptyTitle = if (none) "Ничего не нашлось" else "Созвонов пока нет",
        emptyText =
            if (none) {
                "Ищу по названиям, участникам и тексту реплик. Попробуйте другое слово."
            } else {
                "Запись появится здесь, как только закончится."
            },
        width = width,
    )
}

/** A pending row's id: [PENDING_PREFIX] and the recording's directory name. */
const val PENDING_PREFIX = "pending:"

/** A recording not yet in the store, as the sidebar lists it: read from its directory once. */
data class PendingRecording(
    val directory: File,
    val title: String,
    val startedAt: java.time.Instant,
    val seconds: Double,
)

/** [directory]'s title, start and length from `meta.json` and `end.json`; null when they cannot be read. */
fun pendingRecording(directory: File): PendingRecording? {
    val meta =
        runCatching { Json.parseToJsonElement(directory.resolve("meta.json").readText()).jsonObject }.getOrNull()
            ?: return null
    val end = runCatching { Json.parseToJsonElement(directory.resolve("end.json").readText()).jsonObject }.getOrNull()
    val started =
        meta["startedAt"]?.jsonPrimitive?.contentOrNull?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
            ?: return null
    val ended =
        end?.get("endedAt")?.jsonPrimitive?.contentOrNull?.let {
            runCatching { java.time.Instant.parse(it) }.getOrNull()
        }
    return PendingRecording(
        directory,
        meta["title"]?.jsonPrimitive?.contentOrNull ?: directory.name,
        started,
        ended?.let { (it.toEpochMilli() - started.toEpochMilli()) / 1000.0 } ?: 0.0,
    )
}

/**
 * The recordings ended but not yet meetings, above the days under «Обрабатываются»: each with its title
 * and «13:59 · 1 ч 56 мин · Распознаю речь 40%» — where its processing is, «В очереди» behind it, or
 * «Не получилось». Null when there are none.
 */
fun pendingGroup(
    pending: List<PendingRecording>,
    processing: ProcessingState,
    zone: ZoneId,
): ToonSidebarGroup? {
    if (pending.isEmpty()) return null
    return ToonSidebarGroup(
        "Обрабатываются",
        pending.map { r ->
            ToonSidebarItem(
                PENDING_PREFIX + r.directory.name,
                r.title,
                listOf(
                    r.startedAt.atZone(zone).format(time),
                    minutes(r.seconds),
                    pendingStatus(r.directory, processing),
                ).joinToString(" · "),
            )
        },
    )
}

/** Where [directory]'s processing is, in the row's words. */
internal fun pendingStatus(
    directory: File,
    processing: ProcessingState,
): String =
    when {
        processing is ProcessingState.Working && processing.recording == directory -> {
            val verb =
                when (processing.stage) {
                    PipelineStage.Transcription -> "Распознаю речь"
                    PipelineStage.Diarization -> "Разделяю голоса"
                    PipelineStage.VoiceMatching -> "Сопоставляю голоса"
                }
            if (processing.fraction < 0) "Размечаю речь" else "$verb ${(processing.fraction * 100).roundToLong()}%"
        }

        processing is ProcessingState.Failed && processing.recording == directory -> {
            "Не получилось"
        }

        processing is ProcessingState.NeedsModels && processing.recording == directory -> {
            "Ждёт модели"
        }

        processing is ProcessingState.Downloading && processing.recording == directory -> {
            "Качаю модели"
        }

        else -> {
            "В очереди"
        }
    }

/** The recordings to list as pending: the one [processing] is on (unless it is done), then [waiting]. */
fun pendingDirectories(
    processing: ProcessingState,
    waiting: List<File>,
): List<File> {
    val current =
        when (processing) {
            is ProcessingState.Working -> processing.recording
            is ProcessingState.Failed -> processing.recording
            is ProcessingState.NeedsModels -> processing.recording
            is ProcessingState.Downloading -> processing.recording
            else -> null
        }
    return (listOfNotNull(current) + waiting).distinct()
}
