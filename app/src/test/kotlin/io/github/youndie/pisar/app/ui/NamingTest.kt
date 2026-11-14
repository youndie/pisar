package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.store.Profile
import io.github.youndie.toon.component.ToonSpeakerKind
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

/** A voice's page in «Кто это?» (B-52). */
class NamingTest {
    private val voice = MeetingPerson("voice-3", "Голос 3", "3", ToonSpeakerKind.Unnamed)
    private val anna = MeetingPerson("voice-1", "Анна", "А", ToonSpeakerKind.Named)
    private val lena = MeetingPerson("expected:Лена", "Лена", "Л", ToonSpeakerKind.Unnamed, silent = true)
    private val page =
        MeetingPage(
            "t",
            emptyList(),
            listOf(anna, voice, lena),
            listOf(
                MeetingTurn(voice, 10.0, listOf("раз", "два")),
                MeetingTurn(anna, 40.0, listOf("три")),
                MeetingTurn(voice, 100.0, listOf("четыре", "пять")),
            ),
            250.0,
        )

    private fun profile(name: String) = Profile(name, name, 1, floatArrayOf(1f), Instant.EPOCH)

    @Test
    fun `the voice's lines, how long it speaks, the silent expected and the known nearest first`() {
        val p = namingPage(page, "voice-3", listOf(profile("Оля") to 0.71, profile("Олег") to 0.4), near = 0.6)
        assertEquals("4 реплики · 3 мин 0 с", p.summary)
        assertEquals(listOf("00:10" to "раз", "00:10" to "два", "01:40" to "четыре"), p.quotes)
        assertEquals(listOf("Лена"), p.expected.map { it.name })
        assertEquals(listOf("похожий голос", ""), p.known.map { it.note })
    }

    @Test
    fun `a known voice is not called near below the store's threshold`() {
        val p = namingPage(page, "voice-3", listOf(profile("Оля") to 0.5), near = 0.6)
        assertEquals(listOf(""), p.known.map { it.note })
    }
}
