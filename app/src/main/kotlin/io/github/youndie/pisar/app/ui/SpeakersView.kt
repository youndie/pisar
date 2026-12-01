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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.Profile
import io.github.youndie.pisar.store.Speaker
import io.github.youndie.toon.component.ToonDialog
import io.github.youndie.toon.component.ToonDivider
import io.github.youndie.toon.component.ToonIconButton
import io.github.youndie.toon.component.ToonMenu
import io.github.youndie.toon.component.ToonMenuItem
import io.github.youndie.toon.component.ToonScrollbar
import io.github.youndie.toon.component.ToonSearchField
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonSpeakerSticker
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeSpec
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// B-46: the people the app knows (`PisarSpeakersView`): the owner, everyone a voice was named after, and
// everyone named in a meeting without a voice; a person's voice profile, the meetings they were in, the
// last one. A row's menu merges two people or deletes a profile, each behind the kit's dialog.

/** The navigation row's id. */
const val NAV_SPEAKERS = "speakers"

/** One person of the list. [profileId] is their voice profile, null when they have none. */
class PersonRow(
    val name: String,
    val letter: String,
    val kind: ToonSpeakerKind,
    val shape: Int,
    val color: Int,
    val profiles: Int,
    val meetings: Int,
    val last: String,
    val profileId: String? = null,
)

/** «1 профиль голоса», «3 профиля голоса»; «24 созвона». */
internal fun profilesOf(n: Int) = counted(n, "профиль", "профиля", "профилей") + " голоса"

internal fun meetingsOf(n: Int) = counted(n, "созвон", "созвона", "созвонов")

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

/** «сегодня», «вчера», «9 ноября». */
internal fun lastDay(
    date: LocalDate,
    today: LocalDate,
): String =
    when (date) {
        today -> "сегодня"
        today.minusDays(1) -> "вчера"
        else -> date.format(dayMonth)
    }

/**
 * The people of the store: the owner first, by their meetings; then every name a voice or a turn
 * carries, the ones with a profile counting its voices; newest first by their last meeting.
 */
fun personRows(
    meetings: List<Meeting>,
    speakers: Map<String, List<Speaker>>,
    profiles: List<Profile>,
    today: LocalDate,
    zone: ZoneId,
): List<PersonRow> {
    fun day(m: Meeting) = m.startedAt.atZone(zone).toLocalDate()
    val byName = mutableMapOf<String, MutableList<Meeting>>()
    meetings.forEach { m ->
        speakers[m.id].orEmpty().mapNotNull { it.name }.toSet().forEach {
            byName.getOrPut(it) { mutableListOf() } +=
                m
        }
    }
    val mine = meetings.filter { m -> speakers[m.id].orEmpty().any { it.id == "me" } }
    val me =
        mine.maxOfOrNull(::day)?.let { last ->
            PersonRow("Я", "Я", ToonSpeakerKind.Me, 0, 0, 0, mine.size, lastDay(last, today))
        }
    val named = byName.filterKeys { it != "me" }
    val others =
        named.entries
            .sortedByDescending { (_, ms) -> ms.maxOf(::day) }
            .mapIndexed { i, (name, ms) ->
                val profile = profiles.firstOrNull { it.name == name }
                PersonRow(
                    name,
                    name.take(1),
                    ToonSpeakerKind.Named,
                    i % 8,
                    i % 3,
                    profile?.samples ?: 0,
                    ms.size,
                    lastDay(ms.maxOf(::day), today),
                    profile?.id,
                )
            }
    return listOfNotNull(me) + others
}

/** A confirmation the list asks for: merge one person into another, or delete a person's profile. */
sealed interface PeopleDialog {
    class Merge(
        val from: String,
        val into: String,
        val onConfirm: () -> Unit = {},
    ) : PeopleDialog

    class Delete(
        val name: String,
        val onConfirm: () -> Unit = {},
    ) : PeopleDialog
}

/** The dialog over the window, as `PisarWindow` puts the kit's `ToonDialog` there. */
@Composable
fun PeopleDialogView(
    dialog: PeopleDialog,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (dialog) {
        is PeopleDialog.Merge -> {
            ToonDialog(
                "Объединить голоса?",
                confirm = "Объединить",
                cancel = "Отмена",
                modifier = modifier.testTag("Speakers_Merge"),
                body =
                    "«${dialog.from}» и ${dialog.into} станут одним участником. " +
                        "Все их реплики будут под одним именем, профиль голоса пополнится.",
                destructive = false,
                onConfirm = dialog.onConfirm,
                onCancel = onCancel,
            )
        }

        is PeopleDialog.Delete -> {
            ToonDialog(
                "Удалить профиль?",
                confirm = "Удалить",
                cancel = "Отмена",
                modifier = modifier.testTag("Speakers_DeleteProfile"),
                body = "${dialog.name} перестанет узнаваться в новых созвонах. Реплики в старых созвонах сохранят имя.",
                destructive = true,
                onConfirm = dialog.onConfirm,
                onCancel = onCancel,
            )
        }
    }
}

private val TITLE = ToonTypeSpec(28f, 36f, 400, display = true)
private val SUMMARY = ToonTypeSpec(14f, 20f, 600, display = false)
private val NAME = ToonTypeSpec(16f, 20f, 700, display = false)
private val SUB = ToonTypeSpec(13f, 18f, 500, display = false)
private val MARK = ToonTypeSpec(13f, 18f, 700, display = false)

/**
 * The list (`Speakers_Content`), or the placeholder when nobody is known yet (`Speakers_Empty`). A row's
 * «⋮» opens [menuFor]'s menu: merge into someone with a profile, or delete the profile.
 */
@Composable
fun SpeakersView(
    rows: List<PersonRow>,
    modifier: Modifier = Modifier,
    menuFor: String? = null,
    onMenu: (String?) -> Unit = {},
    onMerge: (PersonRow, PersonRow) -> Unit = { _, _ -> },
    onDelete: (PersonRow) -> Unit = {},
) {
    if (rows.isEmpty()) {
        Placeholder(
            "Пока никого",
            "Участники появятся после созвона",
            "Голоса, которым вы дадите имя, запомнятся. В следующий раз pisar узнает человека сам.",
            modifier.testTag("Speakers_Empty"),
        )
        return
    }
    val c = Toon.colors
    BoxWithConstraints(modifier.fillMaxSize().testTag("Speakers_Content")) {
        val w = maxWidth
        Row(
            Modifier.padding(start = 28.dp, end = 28.dp, top = 22.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToonText("Участники", TITLE)
                val voices = rows.sumOf { it.profiles }
                ToonText(
                    "${counted(rows.size, "участник", "участника", "участников")} · ${profilesOf(voices)}",
                    SUMMARY,
                    color = c.textMuted,
                )
            }
            // Finding a person is not wired yet; the field is the design's.
            ToonSearchField(
                "",
                {},
                placeholder = "Найти участника",
                keyHint = LocalHost.current.keys("⌘F"),
                width = 280.dp,
            )
        }
        ToonDivider(Modifier.offset(x = 18.dp, y = 94.dp), width = w - 36.dp)
        val list = rememberLazyListState()
        LazyColumn(
            Modifier.fillMaxSize().padding(start = 14.dp, end = 30.dp, top = 104.dp, bottom = 16.dp),
            state = list,
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
        ) {
            items(rows, key = { it.name }) { p ->
                Box {
                    Row(
                        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ToonSpeakerSticker(p.letter, kind = p.kind, shape = p.shape, color = p.color)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ToonText(p.name, NAME, maxLines = 1)
                            val voices = if (p.profiles > 0) "${profilesOf(p.profiles)} · " else ""
                            ToonText(
                                "$voices${meetingsOf(p.meetings)} · последний ${p.last}",
                                SUB,
                                color = c.textMuted,
                                maxLines = 1,
                            )
                        }
                        if (p.profiles == 0 && p.kind != ToonSpeakerKind.Me) ToonText("Нет профиля голоса", MARK)
                        if (p.kind != ToonSpeakerKind.Me) {
                            ToonIconButton(
                                ToonIcons.More,
                                contentDescription = "Ещё",
                                onClick = { onMenu(if (menuFor == p.name) null else p.name) },
                                toggle = false,
                            )
                        }
                    }
                    if (menuFor == p.name) {
                        val into = rows.filter { it.profileId != null && it.name != p.name }
                        val items =
                            into.map { ToonMenuItem("Это ${it.name}", ToonIcons.Merge) } +
                                listOfNotNull(p.profileId?.let { ToonMenuItem("Удалить профиль", ToonIcons.Delete) })
                        ToonMenu(
                            items,
                            Modifier.align(Alignment.TopEnd).floatingMenu().padding(top = 52.dp, end = 14.dp),
                            width = 260.dp,
                            onSelect = { k ->
                                onMenu(null)
                                if (k < into.size) onMerge(p, into[k]) else onDelete(p)
                            },
                        )
                    }
                }
            }
        }
        ToonScrollbar(list, Modifier.align(Alignment.TopEnd).padding(top = 112.dp, end = 10.dp, bottom = 24.dp))
    }
}
