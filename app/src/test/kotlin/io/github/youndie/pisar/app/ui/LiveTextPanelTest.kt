package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.zoom
import io.github.youndie.pisar.mcp.LiveText
import io.github.youndie.toon.theme.ToonTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

private object Inert : RecordingActions {
    override fun openSetup() = Unit

    override fun choose(source: String) = Unit

    override fun chooseMicrophone(microphone: String) = Unit

    override fun retitle(title: String) = Unit

    override fun expect(names: String) = Unit

    override fun confirm() = Unit

    override fun cancel() = Unit

    override fun dismiss() = Unit

    override fun stop() = Unit

    override fun quickStart() = Unit
}

/** The live text on the recording panel (B-80): how lines become turns, and how the list follows them. */
@OptIn(ExperimentalTestApi::class)
class LiveTextPanelTest {
    private fun line(
        index: Int,
        me: Boolean,
        text: String = "Реплика номер $index, достаточно длинная, чтобы занять строку.",
    ) = LiveText(index, index * 5.0, index * 5.0 + 4, if (me) "me" else "unattributed", text)

    private val recording = RecordingState.Recording(Capture(zoom, "Созвон", File("recordings/live"), 0L, emptyList()))

    @Test
    fun `a run of one side's lines is one turn, keyed by its first line`() {
        val turns =
            liveTurns(listOf(line(0, false, "А"), line(2, false, " Б "), line(3, true, "В"), line(5, false, "Г")))
        assertEquals(listOf(0, 3, 5), turns.map { it.key })
        assertEquals(listOf(listOf("А", "Б"), listOf("В"), listOf("Г")), turns.map { it.paragraphs })
        assertEquals(listOf(false, true, false), turns.map { it.me })
        assertEquals(0.0, turns.first().seconds)
    }

    @Test
    fun `a new line scrolls into view without moving the panel, unless the reader has scrolled up`() =
        runComposeUiTest {
            var lines by mutableStateOf((0 until 12).map { line(it, it % 2 == 1) })
            setContent {
                ToonTheme {
                    Box(Modifier.size(1280.dp, 800.dp)) { RecordingScreen(recording, Inert, live = liveTurns(lines)) }
                }
            }
            waitForIdle()
            val participants = onNodeWithTag("panel-participants").getBoundsInRoot()
            val box = onNodeWithTag("panel-live-turns").getBoundsInRoot()
            onNodeWithText(lines.last().text).assertIsDisplayed()

            lines = lines + line(12, false, "Новая строка звонка.")
            waitForIdle()
            onNodeWithText("Новая строка звонка.").assertIsDisplayed()
            assertEquals(participants, onNodeWithTag("panel-participants").getBoundsInRoot())
            assertEquals(box, onNodeWithTag("panel-live-turns").getBoundsInRoot())

            // The reader goes back to the start: a line that arrives then leaves them there.
            onNodeWithTag("panel-live-turns").performScrollToIndex(0)
            waitForIdle()
            lines = lines + line(13, true, "Ответ, пока читают начало.")
            waitForIdle()
            onNodeWithText(lines.first().text).assertIsDisplayed()
            assertEquals(0, onAllNodesWithText("Ответ, пока читают начало.").fetchSemanticsNodes().size)
        }
}
