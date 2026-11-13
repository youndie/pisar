package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.CompanionException
import io.github.youndie.pisar.app.recording.FakeHandle
import io.github.youndie.pisar.app.recording.FakeSources
import io.github.youndie.pisar.app.recording.FakeStarter
import io.github.youndie.pisar.app.recording.MemoryLastSource
import io.github.youndie.pisar.app.recording.RecordingController
import io.github.youndie.pisar.app.recording.RecordingEnd
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.pisar.app.recording.designMoment
import io.github.youndie.pisar.app.recording.zoom
import io.github.youndie.toon.theme.ToonTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

private object NoActions : RecordingActions {
    override fun openSetup() = Unit

    override fun choose(source: String) = Unit

    override fun retitle(title: String) = Unit

    override fun expect(names: String) = Unit

    override fun confirm() = Unit

    override fun cancel() = Unit

    override fun dismiss() = Unit

    override fun stop() = Unit

    override fun quickStart() = Unit
}

/**
 * The `Recording` screen on its real content (B-16): each state of screen-recording under its design
 * name, and every one of them reached by the controls, as a person would reach it.
 */
@OptIn(ExperimentalTestApi::class)
class RecordingScreenTest {
    private val dir = File("recordings/test")
    private val capture = Capture(zoom, "Созвон 12 ноя, 18:10", dir, System.nanoTime())

    /** The kit's buttons animate on their own clock, so the clock is driven by hand. */
    private fun ComposeUiTest.awaitTag(tag: String) {
        repeat(300) {
            mainClock.advanceTimeByFrame()
            if (onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(10)
        }
        fail("$tag never appeared")
    }

    private fun ComposeUiTest.show(controller: RecordingController) {
        val actions = ControllerActions(controller, CoroutineScope(Dispatchers.IO))
        mainClock.autoAdvance = false
        setContent {
            val state by controller.state.collectAsState()
            ToonTheme {
                Column {
                    RecordButton(state, actions)
                    RecordingScreen(state, actions)
                }
            }
        }
    }

    private fun controller(
        starter: FakeStarter,
        sources: FakeSources = FakeSources(),
    ) = RecordingController(starter, sources, MemoryLastSource(), now = { designMoment })

    @Test
    fun `every state of the screen is drawn under its design name`() {
        val states =
            listOf(
                RecordingState.Setup(listOf(SystemSource, zoom), zoom, "t") to "Recording_Setup",
                RecordingState.SetupNoSource("t") to "Recording_SetupNoSource",
                RecordingState.Starting(zoom) to "Recording_Starting",
                RecordingState.StartFailed("capture_failed", "no permission") to "Recording_StartFailed",
                RecordingState.Recording(capture) to "Recording_Recording",
                RecordingState.Silent(capture) to "Recording_Silent",
                RecordingState.Stopping to "Recording_Stopping",
                RecordingState.Idle to "Library_Empty",
                RecordingState.Ended(RecordingEnd(dir, "stopped", 1, 1, 0)) to "RecordingEnded",
            )
        runComposeUiTest {
            mainClock.autoAdvance = false
            var shown by mutableStateOf<RecordingState>(RecordingState.Idle)
            setContent { ToonTheme { RecordingScreen(shown, NoActions) } }
            for ((state, tag) in states) {
                shown = state
                awaitTag(tag)
                onNodeWithTag(tag).assertExists()
            }
        }
    }

    @Test
    fun `Recording_Setup to Recording_Recording to Recording_Silent to stopped, by hand`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        runComposeUiTest {
            show(controller)
            awaitTag("Library_Empty")
            onNodeWithTag("library-record").performClick()
            awaitTag("Recording_Setup")
            onNode(
                hasSetTextAction() and hasAnyAncestor(hasTestTag("setup-participants")),
            ).performTextInput("Аня, Борис")
            mainClock.advanceTimeByFrame()
            onNodeWithTag("setup-start").performClick()
            awaitTag("Recording_Recording")
            assertEquals(listOf(zoom.id to "Созвон 12 ноя, 18:10"), starter.started)
            assertEquals(listOf(listOf("Аня", "Борис")), starter.participants)
            starter.events(ControlMessage.silent("call", 0))
            awaitTag("Recording_Silent")
            onNodeWithTag("panel-stop").performClick()
            awaitTag("RecordingEnded")
            onNodeWithTag("ended-close").performClick()
            awaitTag("Library_Empty")
        }
    }

    @Test
    fun `the title bar opens Recording_SetupNoSource, and Enter records all system sound`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter, FakeSources(listOf(SystemSource)))
        runComposeUiTest {
            show(controller)
            awaitTag("titlebar-record")
            onNodeWithTag("titlebar-record").performClick()
            awaitTag("Recording_SetupNoSource")
            onNodeWithTag("Recording_SetupNoSource").performKeyInput { pressKey(Key.Enter) }
            awaitTag("Recording_Recording")
            assertEquals(SystemSource.id, starter.started.single().first)
        }
    }

    @Test
    fun `Recording_Starting and Recording_Stopping are on screen while the companion works`() {
        val starting = CountDownLatch(1)
        val stopping = CountDownLatch(1)
        val controller = controller(FakeStarter(FakeHandle(dir, stopGate = stopping), gate = starting))
        runComposeUiTest {
            show(controller)
            onNodeWithTag("library-record").performClick()
            awaitTag("Recording_Setup")
            onNodeWithTag("setup-start").performClick()
            awaitTag("Recording_Starting")
            starting.countDown()
            awaitTag("Recording_Recording")
            onNodeWithTag("panel-stop").performClick()
            awaitTag("Recording_Stopping")
            stopping.countDown()
            awaitTag("RecordingEnded")
        }
    }

    @Test
    fun `a refused start is Recording_StartFailed, and its retry opens the sheet again`() {
        val controller = controller(FakeStarter(failure = CompanionException("capture_failed", "no permission")))
        runComposeUiTest {
            show(controller)
            onNodeWithTag("library-record").performClick()
            awaitTag("Recording_Setup")
            onNodeWithTag("setup-start").performClick()
            awaitTag("Recording_StartFailed")
            onNodeWithTag("failed-retry").performClick()
            awaitTag("Recording_Setup")
            onNodeWithTag("setup-cancel").performClick()
            awaitTag("Library_Empty")
        }
    }
}
