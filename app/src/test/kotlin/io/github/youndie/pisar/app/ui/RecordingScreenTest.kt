package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.CompanionException
import io.github.youndie.pisar.app.recording.FakeHandle
import io.github.youndie.pisar.app.recording.FakeMicrophones
import io.github.youndie.pisar.app.recording.FakeSources
import io.github.youndie.pisar.app.recording.FakeStarter
import io.github.youndie.pisar.app.recording.LastSource
import io.github.youndie.pisar.app.recording.Levels
import io.github.youndie.pisar.app.recording.MemoryLastSource
import io.github.youndie.pisar.app.recording.Microphones
import io.github.youndie.pisar.app.recording.RecordingController
import io.github.youndie.pisar.app.recording.RecordingEnd
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.pisar.app.recording.chrome
import io.github.youndie.pisar.app.recording.designMoment
import io.github.youndie.pisar.app.recording.jabra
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

    override fun chooseMicrophone(microphone: String) = Unit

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
            val levels by controller.levels.collectAsState()
            ToonTheme {
                Column {
                    RecordButton(state, actions)
                    RecordingScreen(state, actions, levels = levels)
                }
            }
        }
    }

    private fun controller(
        starter: FakeStarter,
        sources: FakeSources = FakeSources(),
        microphones: Microphones = Microphones.None,
        last: LastSource = MemoryLastSource(),
    ) = RecordingController(starter, sources, last, now = { designMoment }, microphones = microphones)

    /** Waits until [tag]'s meter stands at [fraction]: the bar's value, as its semantics give it. */
    private fun ComposeUiTest.awaitMeter(
        tag: String,
        fraction: Float,
    ) {
        repeat(300) {
            mainClock.advanceTimeByFrame()
            val info =
                onAllNodesWithTag(
                    tag,
                ).fetchSemanticsNodes().singleOrNull()?.config?.getOrNull(SemanticsProperties.ProgressBarRangeInfo)
            if (info != null && kotlin.math.abs(info.current - fraction) < 1e-3f) return
            Thread.sleep(10)
        }
        fail("$tag never stood at $fraction")
    }

    private fun awaitTrue(
        what: String,
        check: () -> Boolean,
    ) {
        repeat(500) {
            if (check()) return
            Thread.sleep(10)
        }
        fail(what)
    }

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
            assertEquals(listOf(SystemSource.id to "Созвон 12 ноя, 18:10"), starter.started)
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

    @Test
    fun `the sheet picks the microphone and shows its level, and the recording takes it`() {
        val microphones = FakeMicrophones()
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter, microphones = microphones)
        runComposeUiTest {
            show(controller)
            onNodeWithTag("library-record").performClick()
            awaitTag("setup-level-microphone")
            awaitTrue("the default microphone was never monitored") { microphones.opened.isNotEmpty() }
            microphones.level(1f)
            awaitMeter("setup-level-microphone", 1f)
            // The meter is the design's; a click on it lists the inputs in the kit's menu (B-53).
            onNodeWithTag("setup-level-microphone").performClick()
            awaitTag("setup-microphone")
            val menu = onNodeWithTag("setup-microphone").fetchSemanticsNode().config[SemanticsActions.CustomActions]
            assertEquals(
                listOf("По умолчанию (MacBook Pro Microphone)", "MacBook Pro Microphone", jabra.name),
                menu.map { it.label },
            )
            runOnUiThread { menu.single { it.label == jabra.name }.action() }
            awaitTrue("the chosen microphone was never monitored") { microphones.opened.lastOrNull() == jabra.id }
            microphones.level(0.001f)
            awaitMeter("setup-level-microphone", 0f)
            onNodeWithTag("Recording_Setup").performKeyInput { pressKey(Key.Enter) }
            awaitTag("Recording_Recording")
            assertEquals(listOf(jabra.id), starter.microphones)
        }
    }

    @Test
    fun `the panel shows both levels move and fall, and names a quick start`() {
        val handle = FakeHandle(dir)
        val starter = FakeStarter(handle)
        val controller = controller(starter, last = MemoryLastSource(chrome))
        runComposeUiTest {
            show(controller)
            awaitTag("Library_Empty")
            controller.quickStart()
            awaitTag("Recording_Recording")
            starter.levels(Levels(call = 1f, microphone = 0.031622776f))
            awaitMeter("panel-level-call", 1f)
            awaitMeter("panel-level-microphone", 0.5f)
            starter.levels(Levels(call = 0f, microphone = 0f))
            awaitMeter("panel-level-call", 0f)
            awaitMeter("panel-level-microphone", 0f)
            val title = onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("panel-title")))
            title.performTextClearance()
            title.performTextInput("Планёрка")
            onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("panel-participants"))).performTextInput("Аня")
            mainClock.advanceTimeByFrame()
            assertEquals("Планёрка" to listOf("Аня"), handle.described.last())
        }
    }
}
