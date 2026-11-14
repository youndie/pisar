package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.toon.component.ToonSidebar
import io.github.youndie.toon.component.ToonSidebarGroup
import io.github.youndie.toon.component.ToonSidebarItem
import io.github.youndie.toon.component.ToonSidebarNav
import io.github.youndie.toon.component.ToonSidebarRecording
import io.github.youndie.toon.icon.ToonIcons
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

/** The app a meeting was recorded from, by the companion's source id; an unknown one by its id. */
internal fun sourceName(id: String): String =
    when (id) {
        "us.zoom.xos" -> "Zoom"
        "com.google.Chrome" -> "Google Meet"
        "system" -> "Весь звук системы"
        else -> id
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
    modifier: Modifier = Modifier,
    selected: String? = null,
    onSelect: (String) -> Unit = {},
    recording: ToonSidebarRecording? = null,
) {
    ToonSidebar(
        groups = groups,
        selected = selected,
        onSelect = onSelect,
        query = query,
        onQuery = onQuery,
        modifier = modifier,
        recording = recording,
        nav = listOf(ToonSidebarNav(NAV_SETTINGS, "Настройки", ToonIcons.Settings)),
        selectedNav = if (settingsOpen) NAV_SETTINGS else null,
        onNav = onNav,
        placeholder = "Поиск по созвонам",
        emptyTitle = "Созвонов пока нет",
        emptyText = "Запись появится здесь, как только закончится.",
        width = width,
    )
}
