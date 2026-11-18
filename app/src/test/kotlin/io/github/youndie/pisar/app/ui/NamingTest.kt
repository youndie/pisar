package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.store.Profile
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.theme.ToonTheme
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A voice's page in «Кто это?» (B-52), held to the window and with its fragment (B-58). */
@OptIn(ExperimentalTestApi::class)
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

    @Test
    fun `the fragment is the first seconds of the voice's longest turn`() {
        // Its turns: 10 to 40 (30 s) and 100 to 250 (150 s), the longer one cut to the fragment's length.
        val p = namingPage(page, "voice-3", emptyList(), near = 0.6)
        assertEquals(NamingClip(100.0, 100.0 + NAMING_CLIP_SECONDS), p.clip)
    }

    private val long =
        NamingPage(
            MeetingPerson("v", "Голос 2", "2", ToonSpeakerKind.Unnamed),
            "1 реплика · 9 мин 0 с",
            listOf("00:00" to List(400) { "слово" }.joinToString(" ")),
            emptyList(),
            List(12) { NamingCandidate("Человек $it", "Ч", it % 8, it % 3, "") },
            NamingClip(0.0, 15.0),
        )

    @Test
    fun `a line that runs to a page leaves the buttons in the smallest window, and Escape skips`() {
        var skipped = 0
        runComposeUiTest {
            setContent {
                ToonTheme {
                    Box(Modifier.size(960.dp, 600.dp)) {
                        NamingOver({ w -> NamingSheet(long, w, onSkip = { skipped++ }) }, top = 0.dp)
                    }
                }
            }
            for (tag in listOf("naming-ok", "naming-skip")) {
                val node = onNodeWithTag(tag).fetchSemanticsNode()
                val foot = node.positionInRoot.y + node.size.height
                assertTrue(foot <= 600f, "$tag ends at $foot, past the window's 600")
                assertTrue(node.size.height >= 40, "$tag is squeezed to ${node.size.height}")
            }
            onNodeWithTag("Speakers_Naming").performKeyInput { pressKey(Key.Escape) }
            assertEquals(1, skipped)
        }
    }

    @Test
    fun `the play button plays the fragment and pauses it while it plays`() {
        val calls = mutableListOf<String>()
        runComposeUiTest {
            var playing by mutableStateOf(false)
            setContent {
                ToonTheme {
                    Box(Modifier.size(1280.dp, 800.dp)) {
                        NamingOver({ w ->
                            NamingSheet(
                                long,
                                w,
                                clipPlaying = playing,
                                onPlay = {
                                    calls += "play"
                                    playing = true
                                },
                                onPause = {
                                    calls += "pause"
                                    playing = false
                                },
                            )
                        })
                    }
                }
            }
            onNodeWithTag("naming-play").performClick()
            waitForIdle()
            onNodeWithTag("naming-play").performClick()
        }
        assertEquals(listOf("play", "pause"), calls)
    }
}
