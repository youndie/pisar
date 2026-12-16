package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.Segment
import io.github.youndie.pisar.store.Speaker
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.theme.ToonTheme
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** A stored meeting as the meeting view shows it (B-40), and renamed in its header (B-59). */
@OptIn(ExperimentalTestApi::class)
class MeetingViewTest {
    private val id = "20261112-073000-aaaa0001"
    private val meeting =
        Meeting(
            id,
            "Релиз 2.4",
            Instant.parse("2026-11-12T07:30:00Z"),
            "us.zoom.xos",
            1343.0,
            File("/m/$id"),
            "parakeet",
            "wespeaker",
            listOf("Марина", "Лена"),
        )
    private val speakers =
        listOf(
            Speaker(id, "me", null, 60.0, null, null),
            Speaker(id, "voice-1", "Марина", 300.0, null, "p1"),
            Speaker(id, "voice-2", null, 120.0, null, null),
        )

    private fun seg(
        at: Double,
        who: String,
        text: String,
    ) = Segment(id, at, at + 3, who, null, text)

    private val page =
        meetingPage(
            meeting,
            speakers,
            listOf(
                seg(4.0, "voice-1", "Так, вроде все подключились."),
                seg(8.0, "voice-1", "Денис, ты с нами?"),
                seg(15.0, "voice-2", "Да, тут."),
                seg(49.0, "me", "И как прошёл?"),
            ),
            ZoneId.of("Europe/Moscow"),
        )

    @Test
    fun `a speaker's consecutive segments are one turn, from the first one's start`() {
        assertEquals(listOf("Марина", "Голос 2", "Я"), page.turns.map { it.speaker.name })
        assertEquals(listOf("Так, вроде все подключились.", "Денис, ты с нами?"), page.turns[0].paragraphs)
        assertEquals(listOf("00:04", "00:15", "00:49"), page.turns.map { timecode(it.seconds) })
    }

    @Test
    fun `the owner is Я, an unnamed voice reads Голос N, and an expected one who never spoke stands silent`() {
        assertEquals(listOf("Я", "Марина", "Голос 2", "Лена"), page.people.map { it.name })
        assertEquals(
            listOf(ToonSpeakerKind.Me, ToonSpeakerKind.Named, ToonSpeakerKind.Unnamed, ToonSpeakerKind.Unnamed),
            page.people.map { it.kind },
        )
        assertEquals(listOf(false, false, false, true), page.people.map { it.silent })
    }

    @Test
    fun `the facts are the day, the hours, the length, the app and the voices that spoke`() {
        assertEquals(listOf("Чт, 12 ноября", "10:30–10:52", "22 мин", "Zoom", "3 голоса"), page.facts)
        assertEquals("22:23", timecode(page.durationSeconds))
    }

    @Test
    fun `voices are counted in Russian`() {
        assertEquals(
            listOf("1 голос", "2 голоса", "5 голосов", "11 голосов", "21 голос", "22 голоса"),
            listOf(1, 2, 5, 11, 21, 22).map(::voices),
        )
        assertEquals("1:02:05", timecode(3725.0))
    }

    @Test
    fun `the turn heard is the last that starts at or before the second`() {
        assertEquals(listOf(-1, 0, 0, 1, 2), listOf(1.0, 4.0, 14.9, 15.0, 600.0).map(page::turnAt))
    }

    @Test
    fun `deleted audio says when, and why when the retention days took it`() {
        val at = java.time.Instant.parse("2026-11-20T09:00:00Z")
        val moscow = ZoneId.of("Europe/Moscow")
        assertEquals(
            "Аудио удалено 20 ноября по сроку хранения. Текст и имена остаются.",
            audioDeletedLine(
                io.github.youndie.pisar.store.AudioDeletion(
                    id,
                    at,
                    io.github.youndie.pisar.store.AudioDeletionReason.Retention,
                ),
                moscow,
            ),
        )
        assertEquals(
            "Аудио удалено 20 ноября. Текст и имена остаются.",
            audioDeletedLine(
                io.github.youndie.pisar.store.AudioDeletion(
                    id,
                    at,
                    io.github.youndie.pisar.store.AudioDeletionReason.Owner,
                ),
                moscow,
            ),
        )
    }

    @Test
    fun `the title is renamed in the header, trimmed, and Escape or a blank title keeps the old one`() {
        val titles = mutableListOf<String>()
        runComposeUiTest {
            setContent { ToonTheme { MeetingView(page, edit = MeetingEdit(onRetitle = { titles += it })) } }

            fun rename(
                text: String,
                key: Key,
            ) {
                onNodeWithTag("meeting-title").performClick()
                onNodeWithTag("meeting-title-edit").performTextReplacement(text)
                onNodeWithTag("meeting-title-edit").performKeyInput { pressKey(key) }
                onNodeWithTag("meeting-title").assertExists()
            }
            rename("Другое", Key.Escape)
            rename("   ", Key.Enter)
            rename("  Ретро спринта 47 ", Key.Enter)
        }
        assertEquals(listOf("Ретро спринта 47"), titles)
    }

    @Test
    fun `the banner lists the voices a profile named, else counts the unnamed ones that spoke`() {
        assertEquals(emptyList(), page.autoNamed.map { it.name }, "Марина was named by the owner")
        assertEquals(listOf("voice-2"), page.unnamed, "Лена never spoke: she is no voice to name")
        val auto =
            meetingPage(
                meeting,
                listOf(
                    Speaker(id, "me", null, 60.0, null, null),
                    Speaker(id, "voice-1", "Марина", 300.0, null, "p1", autoNamed = true),
                    Speaker(id, "voice-2", "Тимур", 120.0, null, "p2", autoNamed = true),
                    Speaker(id, "voice-3", "Оля", 40.0, null, "p3", autoNamed = true),
                ),
                listOf(seg(4.0, "voice-1", "Так."), seg(15.0, "voice-2", "Да.")),
                ZoneId.of("Europe/Moscow"),
            )
        assertEquals(listOf("Марина", "Тимур"), auto.autoNamed.map { it.name }, "Оля never spoke")
        assertEquals(emptyList(), auto.unnamed)
    }

    @Test
    fun `Отменить undoes one voice, Дать имена names the first unnamed one, and no banner without either`() {
        val undone = mutableListOf<String>()
        val named = mutableListOf<String>()
        val edit = MeetingEdit(onUndoAutoName = { undone += it }, onNameVoice = { named += it })
        val marina = page.people[1]
        val auto =
            MeetingPage(
                page.title,
                page.facts,
                page.people,
                page.turns,
                page.durationSeconds,
                autoNamed = listOf(marina),
            )
        val none = MeetingPage(page.title, page.facts, page.people, page.turns, page.durationSeconds)
        var shown by mutableStateOf(page)
        runComposeUiTest {
            setContent { ToonTheme { MeetingView(shown, edit = edit) } }
            onNodeWithTag("Meeting_UnnamedSpeakers").assertExists()
            onNodeWithText("1 голос без имени.", useUnmergedTree = true).assertExists()
            onNodeWithTag("meeting-name-voices").performClick()
            shown = auto
            waitForIdle()
            onNodeWithTag("Meeting_UnnamedSpeakers").assertDoesNotExist()
            onNodeWithTag("Meeting_AutoNamed").assertExists()
            onNodeWithTag("meeting-undo-voice-1").performClick()
            shown = none
            waitForIdle()
            onNodeWithTag("Meeting_AutoNamed").assertDoesNotExist()
            onNodeWithTag("Meeting_UnnamedSpeakers").assertDoesNotExist()
        }
        assertEquals(listOf("voice-2"), named)
        assertEquals(listOf("voice-1"), undone)
    }
}
