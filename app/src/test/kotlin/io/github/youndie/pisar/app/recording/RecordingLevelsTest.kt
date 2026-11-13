package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The sheet's microphone, given as the test says; [level] reports to the monitor that runs. */
internal class FakeMicrophones(
    private val listed: List<ControlMessage.Input> = listOf(builtIn, jabra),
    private val inputsFailure: CompanionException? = null,
    private val monitorFailure: CompanionException? = null,
) : Microphones {
    val opened = mutableListOf<String>()
    var closed = 0
    var level: (Float) -> Unit = {}

    override fun inputs(): List<ControlMessage.Input> {
        inputsFailure?.let { throw it }
        return listed
    }

    override fun monitor(
        microphone: String,
        onLevel: (Float) -> Unit,
    ): AutoCloseable {
        monitorFailure?.let { throw it }
        opened += microphone
        level = onLevel
        return AutoCloseable {
            closed++
            level = {}
        }
    }
}

/** B-35: the sheet's microphone and its level, both levels while recording, and the panel's edits. */
class RecordingLevelsTest {
    private val dir = File("recordings/test")
    private val title = "Созвон 12 ноя, 18:10"

    private fun controller(
        starter: RecordingStarter,
        microphones: Microphones = FakeMicrophones(),
        last: LastSource = MemoryLastSource(),
    ) = RecordingController(starter, FakeSources(), last, now = {
        designMoment
    }, nanos = { 42L }, microphones = microphones)

    @Test
    fun `the sheet lists the inputs and shows the default microphone's level`() {
        val microphones = FakeMicrophones()
        val controller = controller(FakeStarter(FakeHandle(dir)), microphones)
        controller.openSetup()
        val sheet = assertIs<RecordingState.Setup>(controller.state.value)
        assertEquals(listOf(builtIn, jabra), sheet.inputs)
        assertEquals(DEFAULT_MICROPHONE, sheet.microphone)
        assertEquals(listOf(DEFAULT_MICROPHONE), microphones.opened)
        microphones.level(0.5f)
        assertEquals(Levels(microphone = 0.5f), controller.levels.value)
    }

    @Test
    fun `a chosen microphone moves the level to it, and the recording takes it`() {
        val microphones = FakeMicrophones()
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter, microphones)
        controller.openSetup()
        controller.chooseMicrophone(jabra.id)
        assertEquals(jabra.id, assertIs<RecordingState.Setup>(controller.state.value).microphone)
        assertEquals(listOf(DEFAULT_MICROPHONE, jabra.id), microphones.opened)
        assertEquals(1, microphones.closed)
        microphones.level(0.25f)
        controller.confirm()
        assertEquals(2, microphones.closed, "the sheet's monitor is closed before the recording opens the microphone")
        assertEquals(listOf(jabra.id), starter.microphones)
        assertEquals(Levels.None, controller.levels.value)
    }

    @Test
    fun `a microphone the sheet does not list is not taken`() {
        val microphones = FakeMicrophones()
        val controller = controller(FakeStarter(FakeHandle(dir)), microphones)
        controller.openSetup()
        controller.chooseMicrophone("AppleUSBAudioEngine:Gone")
        assertEquals(DEFAULT_MICROPHONE, assertIs<RecordingState.Setup>(controller.state.value).microphone)
        assertEquals(listOf(DEFAULT_MICROPHONE), microphones.opened)
    }

    @Test
    fun `a cancelled sheet closes its monitor and empties the level`() {
        val microphones = FakeMicrophones()
        val controller = controller(FakeStarter(FakeHandle(dir)), microphones)
        controller.openSetup()
        microphones.level(0.5f)
        controller.cancel()
        assertEquals(1, microphones.closed)
        assertEquals(Levels.None, controller.levels.value)
    }

    @Test
    fun `a quick start over the open sheet closes its monitor too`() {
        val microphones = FakeMicrophones()
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter, microphones, MemoryLastSource(chrome))
        controller.openSetup()
        controller.quickStart()
        assertIs<RecordingState.Recording>(controller.state.value)
        assertEquals(1, microphones.closed)
    }

    @Test
    fun `inputs that cannot be listed leave the default microphone, and a monitor that cannot start leaves no level`() {
        val noInputs = FakeMicrophones(inputsFailure = CompanionException("timeout", "no answer"))
        val first = controller(FakeStarter(FakeHandle(dir)), noInputs)
        first.openSetup()
        assertEquals(emptyList(), assertIs<RecordingState.Setup>(first.state.value).inputs)
        assertEquals(listOf(DEFAULT_MICROPHONE), noInputs.opened)

        val noMonitor = FakeMicrophones(monitorFailure = CompanionException("capture_failed", "no permission"))
        val second = controller(FakeStarter(FakeHandle(dir)), noMonitor)
        second.openSetup()
        assertIs<RecordingState.Setup>(second.state.value)
        assertEquals(Levels.None, second.levels.value)
    }

    @Test
    fun `both levels come from the running recording and are gone when it ends`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter, last = MemoryLastSource(chrome))
        controller.quickStart()
        starter.levels(Levels(call = 0.5f, microphone = 0.25f))
        assertEquals(Levels(call = 0.5f, microphone = 0.25f), controller.levels.value)
        controller.stop()
        assertEquals(Levels.None, controller.levels.value)
    }

    @Test
    fun `a quick start is named in the panel, and the recording is told each edit`() {
        val handle = FakeHandle(dir)
        val starter = FakeStarter(handle)
        val controller = controller(starter, last = MemoryLastSource(chrome))
        controller.quickStart()
        controller.retitle("Планёрка")
        controller.expect("Аня, Борис")
        starter.events(ControlMessage.silent("call", 0))
        controller.retitle("Планёрка релиза")
        val silent = assertIs<RecordingState.Silent>(controller.state.value)
        assertEquals("Планёрка релиза", silent.capture.title)
        assertEquals(listOf("Аня", "Борис"), silent.capture.participants)
        assertEquals(
            listOf(
                "Планёрка" to emptyList(),
                "Планёрка" to listOf("Аня", "Борис"),
                "Планёрка релиза" to listOf("Аня", "Борис"),
            ),
            handle.described,
        )
        controller.stop()
        controller.retitle("После конца")
        assertTrue(handle.described.size == 3, "an ended recording is not told")
        assertEquals(title, starter.started.single().second)
    }
}
