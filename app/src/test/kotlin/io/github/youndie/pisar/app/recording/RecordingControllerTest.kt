package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class FakeHandle(
    override val directory: File,
    private val outcome: String = "stopped",
) : RecordingHandle {
    override val ended = CompletableFuture<RecordingEnd>()
    var stops = 0

    override fun stop(): RecordingEnd {
        stops++
        val end = RecordingEnd(directory, outcome, 1, 1, 0)
        ended.complete(end)
        return end
    }

    fun die(reason: String) {
        ended.complete(RecordingEnd(directory, reason, 1, 0, 0))
    }
}

private class FakeStarter(
    private val handle: FakeHandle? = null,
    private val failure: CompanionException? = null,
) : RecordingStarter {
    var events: (ControlMessage) -> Unit = {}

    override fun start(
        source: String,
        title: String,
        microphone: String,
        onEvent: (ControlMessage) -> Unit,
    ): RecordingHandle {
        failure?.let { throw it }
        events = onEvent
        return handle!!
    }
}

class RecordingControllerTest {
    private val dir = File("recordings/test")
    private val fired = mutableListOf<AppEvent>()

    @Test
    fun `a started recording is Recording and fires recordStart`() {
        val controller = RecordingController(FakeStarter(FakeHandle(dir)), fired::add)
        controller.start("system", "t")
        assertEquals(RecordingState.Recording("system", dir), controller.state.value)
        assertEquals(listOf(AppEvent.RecordStart), fired)
    }

    @Test
    fun `a silent call is Silent and fires captureSilent, and sound brings it back`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = RecordingController(starter, fired::add)
        controller.start("system", "t")
        starter.events(ControlMessage.silent("call", 0))
        assertEquals(RecordingState.Silent("system", dir), controller.state.value)
        starter.events(ControlMessage("sound", channel = "call"))
        assertEquals(RecordingState.Recording("system", dir), controller.state.value)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.CaptureSilent), fired)
    }

    @Test
    fun `a silent microphone is not a silent call`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = RecordingController(starter, fired::add)
        controller.start("system", "t")
        starter.events(ControlMessage.silent("microphone", 0))
        assertIs<RecordingState.Recording>(controller.state.value)
    }

    @Test
    fun `stop ends the recording and fires recordStop once`() {
        val handle = FakeHandle(dir, outcome = RecordingEnd.DISCARDED_SILENT)
        val controller = RecordingController(FakeStarter(handle), fired::add)
        controller.start("system", "t")
        controller.stop()
        val ended = assertIs<RecordingState.Ended>(controller.state.value)
        assertFalse(ended.outcome.stored)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.RecordStop), fired)
        assertEquals(1, handle.stops)
    }

    @Test
    fun `a refused start is StartFailed with the companion's code`() {
        val controller =
            RecordingController(
                FakeStarter(failure = CompanionException("capture_failed", "no permission")),
                fired::add,
            )
        controller.start("system", "t")
        assertEquals(RecordingState.StartFailed("capture_failed", "no permission"), controller.state.value)
        assertTrue(fired.isEmpty())
    }

    @Test
    fun `a companion that dies ends the recording by itself`() {
        val handle = FakeHandle(dir)
        val controller = RecordingController(FakeStarter(handle), fired::add)
        controller.start("system", "t")
        handle.die("companion_exited")
        assertEquals("companion_exited", assertIs<RecordingState.Ended>(controller.state.value).outcome.reason)
        assertEquals(listOf(AppEvent.RecordStart, AppEvent.RecordStop), fired)
    }

    @Test
    fun `a second start while recording is ignored`() {
        val starter = FakeStarter(FakeHandle(dir))
        val controller = RecordingController(starter, fired::add)
        controller.start("system", "t")
        controller.start("app:us.zoom.xos", "again")
        assertEquals(RecordingState.Recording("system", dir), controller.state.value)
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
        val controller = RecordingController(Recorder(root, { companion }), fired::add)

        controller.start("system", "Denied")
        val deadline = System.nanoTime() + 5_000_000_000
        while (controller.state.value !is RecordingState.Silent &&
            System.nanoTime() < deadline
        ) {
            Thread.sleep(20)
        }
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
