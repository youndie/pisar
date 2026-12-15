package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal val zoom = ControlMessage.Source("app:us.zoom.xos", "zoom.us", "us.zoom.xos")
internal val chrome = ControlMessage.Source("app:com.google.Chrome", "Google Chrome", "com.google.Chrome")

internal class FakeHandle(
    override val directory: File,
    private val outcome: String = "stopped",
    private val stopGate: CountDownLatch? = null,
) : RecordingHandle {
    override val ended = CompletableFuture<RecordingEnd>()
    var stops = 0
    val described = mutableListOf<Pair<String, List<String>>>()

    override fun describe(
        title: String,
        participants: List<String>,
    ) {
        described += title to participants
    }

    override fun stop(): RecordingEnd {
        stops++
        stopGate?.await(5, TimeUnit.SECONDS)
        val end = RecordingEnd(directory, outcome, 1, 1, 0)
        ended.complete(end)
        return end
    }

    fun die(reason: String) {
        ended.complete(RecordingEnd(directory, reason, 1, 0, 0))
    }
}

internal class FakeStarter(
    private val handle: FakeHandle? = null,
    private val failure: CompanionException? = null,
    private val gate: CountDownLatch? = null,
) : RecordingStarter {
    var events: (ControlMessage) -> Unit = {}
    var levels: (Levels) -> Unit = {}
    val microphones = mutableListOf<String>()
    val started = mutableListOf<Pair<String, String>>()
    val participants = mutableListOf<List<String>>()

    override fun start(
        source: String,
        title: String,
        microphone: String,
        participants: List<String>,
        onEvent: (ControlMessage) -> Unit,
        onLevel: (Levels) -> Unit,
    ): RecordingHandle {
        gate?.await(5, TimeUnit.SECONDS)
        failure?.let { throw it }
        started += source to title
        microphones += microphone
        this.participants += participants
        events = onEvent
        levels = onLevel
        return handle!!
    }
}

internal class FakeSources(
    private val sources: List<ControlMessage.Source> = listOf(SystemSource, zoom),
    private val failure: CompanionException? = null,
) : SourceLister {
    var asked = 0

    override fun list(): List<ControlMessage.Source> {
        asked++
        failure?.let { throw it }
        return sources
    }
}

internal class MemoryLastSource(
    var value: ControlMessage.Source? = null,
) : LastSource {
    override fun read() = value

    override fun write(source: ControlMessage.Source) {
        value = source
    }
}

/** 12 November, 18:10: the design's example title. */
internal val designMoment: ZonedDateTime = ZonedDateTime.of(2026, 11, 12, 18, 10, 0, 0, ZoneId.of("Europe/Moscow"))

class RecordingControllerTest {
    private val dir = File("recordings/test")
    private val fired = mutableListOf<AppEvent>()
    private val title = "Созвон 12 ноя, 18:10"

    private fun controller(
        starter: RecordingStarter,
        sources: SourceLister = FakeSources(),
        last: LastSource = MemoryLastSource(),
    ) = RecordingController(starter, sources, last, fired::add, now = { designMoment }, nanos = { 42L })

    private fun capture(
        source: ControlMessage.Source = SystemSource,
        title: String = "t",
    ) = Capture(source, title, dir, 42L)

    private fun awaitState(
        controller: RecordingController,
        until: (RecordingState) -> Boolean,
    ) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!until(controller.state.value) && System.nanoTime() < deadline) Thread.sleep(5)
    }

    @Test
    fun `the sheet opens as Recording_Setup with all system sound preselected`() {
        val controller = controller(FakeStarter(FakeHandle(dir)), FakeSources(listOf(SystemSource, zoom, chrome)))
        controller.openSetup()
        assertEquals(
            RecordingState.Setup(listOf(SystemSource, zoom, chrome), SystemSource, title),
            controller.state.value,
        )
    }

    @Test
    fun `Recording_Setup preselects the last source when it is playing again`() {
        val controller =
            controller(
                FakeStarter(FakeHandle(dir)),
                FakeSources(listOf(SystemSource, zoom, chrome)),
                MemoryLastSource(chrome),
            )
        controller.openSetup()
        assertEquals(chrome, assertIs<RecordingState.Setup>(controller.state.value).selected)
    }

    @Test
    fun `with no application playing the sheet is Recording_SetupNoSource and records all system sound`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter, FakeSources(listOf(SystemSource)))
        controller.openSetup()
        assertEquals(RecordingState.SetupNoSource(title), controller.state.value)
        controller.confirm()
        assertEquals(listOf("system" to title), starter.started)
        assertEquals(RecordingState.Recording(capture(SystemSource, title)), controller.state.value)
    }

    @Test
    fun `a source list the companion cannot give is Recording_StartFailed`() {
        val controller =
            controller(
                FakeStarter(FakeHandle(dir)),
                FakeSources(failure = CompanionException("no_companion", "the companion cannot be started")),
            )
        controller.openSetup()
        assertEquals(
            RecordingState.StartFailed("no_companion", "the companion cannot be started"),
            controller.state.value,
        )
    }

    @Test
    fun `confirming Recording_Setup records the chosen source under the edited title and remembers it`() {
        val starter = FakeStarter(FakeHandle(dir))
        val last = MemoryLastSource()
        val controller = controller(starter, FakeSources(listOf(SystemSource, zoom, chrome)), last)
        controller.openSetup()
        controller.choose(chrome.id)
        controller.retitle("Планёрка")
        controller.confirm()
        assertEquals(listOf(chrome.id to "Планёрка"), starter.started)
        assertEquals(RecordingState.Recording(capture(chrome, "Планёрка")), controller.state.value)
        assertEquals(chrome, last.value)
        assertEquals(listOf(AppEvent.RecordStart), fired)
    }

    @Test
    fun `the expected participants go with the recording, blanks and repeats dropped`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.openSetup()
        controller.expect(" Аня, Борис,, Аня ;Вика")
        assertEquals(
            listOf("Аня", "Борис", "Вика"),
            assertIs<RecordingState.Setup>(controller.state.value).participants,
        )
        controller.confirm()
        assertEquals(listOf(listOf("Аня", "Борис", "Вика")), starter.participants)
        assertEquals(
            listOf("Аня", "Борис", "Вика"),
            assertIs<RecordingState.Recording>(controller.state.value).capture.participants,
        )
    }

    @Test
    fun `a choice Recording_Setup does not list is ignored`() {
        val controller = controller(FakeStarter(FakeHandle(dir)))
        controller.openSetup()
        controller.choose("app:com.example.gone")
        assertEquals(SystemSource, assertIs<RecordingState.Setup>(controller.state.value).selected)
    }

    @Test
    fun `cancel closes the sheet and records nothing`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.openSetup()
        controller.cancel()
        assertEquals(RecordingState.Idle, controller.state.value)
        assertTrue(starter.started.isEmpty())
    }

    @Test
    fun `Recording_Starting lasts until the companion answers`() {
        val gate = CountDownLatch(1)
        val controller = controller(FakeStarter(FakeHandle(dir), gate = gate))
        controller.openSetup()
        val confirming = thread { controller.confirm() }
        awaitState(controller) { it is RecordingState.Starting }
        assertEquals(RecordingState.Starting(SystemSource), controller.state.value)
        assertTrue(fired.isEmpty())
        gate.countDown()
        confirming.join(5_000)
        assertIs<RecordingState.Recording>(controller.state.value)
    }

    @Test
    fun `Recording_Stopping lasts until the files are closed`() {
        val gate = CountDownLatch(1)
        val handle = FakeHandle(dir, stopGate = gate)
        val controller = controller(FakeStarter(handle))
        controller.start(SystemSource, "t")
        val stopping = thread { controller.stop() }
        awaitState(controller) { it is RecordingState.Stopping }
        assertEquals(RecordingState.Stopping, controller.state.value)
        assertEquals(listOf(AppEvent.RecordStart), fired)
        gate.countDown()
        stopping.join(5_000)
        assertIs<RecordingState.Ended>(controller.state.value)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.RecordStop), fired)
    }

    @Test
    fun `a quick start records the last source with the default title and no sheet`() {
        val starter = FakeStarter(FakeHandle(dir))
        val sources = FakeSources()
        val controller = controller(starter, sources, MemoryLastSource(chrome))
        controller.quickStart()
        assertEquals(listOf(chrome.id to title), starter.started)
        assertEquals(RecordingState.Recording(capture(chrome, title)), controller.state.value)
        assertEquals(0, sources.asked)
    }

    @Test
    fun `a quick start with nothing recorded before opens the sheet`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.quickStart()
        assertIs<RecordingState.Setup>(controller.state.value)
        assertTrue(starter.started.isEmpty())
    }

    @Test
    fun `the default title is the design's words`() {
        assertEquals("Созвон 12 ноя, 18:10", defaultTitle(designMoment))
        assertEquals("Созвон 5 мая, 09:03", defaultTitle(ZonedDateTime.of(2026, 5, 5, 9, 3, 0, 0, ZoneId.of("UTC"))))
    }

    @Test
    fun `a started recording is Recording_Recording and fires recordStart`() {
        val controller = controller(FakeStarter(FakeHandle(dir)))
        controller.start(SystemSource, "t")
        assertEquals(RecordingState.Recording(capture()), controller.state.value)
        assertEquals(listOf(AppEvent.RecordStart), fired)
    }

    @Test
    fun `a silent call is Recording_Silent and fires captureSilent, and sound brings it back`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.start(SystemSource, "t")
        starter.events(ControlMessage.silent("call", 0))
        assertEquals(RecordingState.Silent(capture()), controller.state.value)
        starter.events(ControlMessage("sound", channel = "call"))
        assertEquals(RecordingState.Recording(capture()), controller.state.value)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.CaptureSilent), fired)
    }

    @Test
    fun `a silent microphone is not a silent call`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.start(SystemSource, "t")
        starter.events(ControlMessage.silent("microphone", 0))
        assertIs<RecordingState.Recording>(controller.state.value)
    }

    @Test
    fun `the call application letting go of the microphone asks, and taking it again withdraws the question`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.start(SystemSource, "t")
        assertFalse(controller.callEnded.value)
        starter.events(ControlMessage.micReleased())
        assertTrue(controller.callEnded.value)
        starter.events(ControlMessage.micTaken())
        assertFalse(controller.callEnded.value)
        assertIs<RecordingState.Recording>(controller.state.value)
    }

    @Test
    fun `cancel keeps recording, and stopping closes the question`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.start(SystemSource, "t")
        starter.events(ControlMessage.micReleased())
        controller.keepRecording()
        assertFalse(controller.callEnded.value)
        assertIs<RecordingState.Recording>(controller.state.value)
        starter.events(ControlMessage.micReleased())
        controller.stop()
        assertFalse(controller.callEnded.value)
        assertIs<RecordingState.Ended>(controller.state.value)
    }

    @Test
    fun `nothing is asked when no recording runs`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.start(SystemSource, "t")
        controller.stop()
        starter.events(ControlMessage.micReleased())
        assertFalse(controller.callEnded.value)
    }

    @Test
    fun `stop ends the recording and fires recordStop once`() {
        val handle = FakeHandle(dir, outcome = RecordingEnd.DISCARDED_SILENT)
        val controller = controller(FakeStarter(handle))
        controller.start(SystemSource, "t")
        controller.stop()
        val ended = assertIs<RecordingState.Ended>(controller.state.value)
        assertFalse(ended.outcome.stored)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.RecordStop), fired)
        assertEquals(1, handle.stops)
    }

    @Test
    fun `a refused start is Recording_StartFailed with the companion's code, and dismiss leaves it`() {
        val last = MemoryLastSource()
        val controller =
            controller(FakeStarter(failure = CompanionException("capture_failed", "no permission")), last = last)
        controller.start(SystemSource, "t")
        assertEquals(RecordingState.StartFailed("capture_failed", "no permission"), controller.state.value)
        assertTrue(fired.isEmpty())
        assertEquals(null, last.value)
        controller.dismiss()
        assertEquals(RecordingState.Idle, controller.state.value)
    }

    @Test
    fun `a companion that dies ends the recording by itself`() {
        val handle = FakeHandle(dir)
        val controller = controller(FakeStarter(handle))
        controller.start(SystemSource, "t")
        handle.die("companion_exited")
        assertEquals("companion_exited", assertIs<RecordingState.Ended>(controller.state.value).outcome.reason)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.RecordStop), fired)
    }

    @Test
    fun `how a recording ended is told once, stopped or not, for processing to take it`() {
        val ended = mutableListOf<RecordingEnd>()
        val handle = FakeHandle(dir)
        val stopped = RecordingController(FakeStarter(handle), onEnded = { ended += it })
        stopped.start(SystemSource, "t")
        stopped.stop()
        assertEquals(listOf("stopped"), ended.map { it.reason })

        val dying = FakeHandle(dir)
        val died = RecordingController(FakeStarter(dying), onEnded = { ended += it })
        died.start(SystemSource, "t")
        dying.die("companion_exited")
        assertEquals(listOf("stopped", "companion_exited"), ended.map { it.reason })
    }

    @Test
    fun `a second start while recording is ignored`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = controller(starter)
        controller.start(SystemSource, "t")
        controller.start(zoom, "again")
        controller.quickStart()
        controller.openSetup()
        assertEquals(RecordingState.Recording(capture()), controller.state.value)
        assertEquals(1, starter.started.size)
    }

    /**
     * The brief's scenario (feature-capture-call, "Capture reports silence instead of recording
     * nothing"): the denied capture is the companion's zeros and its `silent` event; the real recorder
     * and a companion over pipes.
     */
    @Test
    fun `capture reports silence instead of recording nothing`() {
        val root = Files.createTempDirectory("pisar-silence").toFile()
        val zeros = (0 until 100).map { frame(AudioFrame.Channel.Call, it * 1600L, 1600, level = 0f) } // 10 s at 16 kHz
        val companion = FakeCompanion(zeros, events = listOf(ControlMessage.silent("call", 0)))
        val controller = RecordingController(Recorder(root, { companion }), onEvent = fired::add)

        controller.start(SystemSource, "Denied")
        awaitState(controller) { it is RecordingState.Silent }
        assertIs<RecordingState.Silent>(controller.state.value)
        assertTrue(AppEvent.CaptureSilent in fired)

        controller.stop()
        val ended = assertIs<RecordingState.Ended>(controller.state.value)
        assertFalse(ended.outcome.stored)
        assertTrue(
            root
                .resolve("recordings")
                .listFiles()
                .orEmpty()
                .isEmpty(),
        )
    }
}
