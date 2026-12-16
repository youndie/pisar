package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The real companion binary of the system the tests run on, as a child process, when it has been built:
 * the handshake, the sources and the inputs need no permission. Capture does, and is measured in use
 * (B-03). On Windows the build names it in `pisar.companion` (`:app:buildCompanionWindows`, B-68); on
 * macOS it is SwiftPM's debug build beside `app/`.
 */
class RealCompanionTest {
    private val binary =
        System.getProperty("pisar.companion")?.let(::File)
            ?: File(System.getProperty("user.dir")).parentFile.resolve("companion-macos/.build/debug/pisar-companion")

    @Test
    fun `the app talks to the real companion over its pipes`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val process = OsCompanionProcess(binary, log)
        val client = CompanionClient(process.stdout, process.stdin, onAudio = {}, onEvent = {}, onClosed = {})
        try {
            assertEquals(ControlMessage.hello().protocol, client.handshake().toString())
            val sources = client.request { ControlMessage.listSources(it) }
            assertEquals("sources", sources.type)
            assertEquals("system", sources.sources?.first()?.id)
        } finally {
            client.close()
        }
    }

    @Test
    fun `the real companion reports a status for both permissions without asking`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val grants = CompanionSystemAccess({ OsCompanionProcess(binary, log) }).status()
        val values =
            setOf(ControlMessage.Grants.GRANTED, ControlMessage.Grants.DENIED, ControlMessage.Grants.UNDETERMINED)
        assertTrue(grants != null && grants.microphone in values && grants.systemAudio in values, "$grants")
    }

    @Test
    fun `the sheet's source list comes from the real companion`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val listed = CompanionSourceLister { OsCompanionProcess(binary, log) }.list()
        assertEquals(SystemSource.id, listed.first().id)
    }

    /**
     * `PISAR_LIVE_CAPTURE=<seconds>` [`PISAR_LIVE_SOURCE`, `PISAR_LIVE_EXPECT`]: a recording through the
     * app's [Recorder] and the real companion, as the window's «Записать» starts it, then through the
     * app's processing when the models are installed (`PISAR_MODELS`). It prints what it got (B-68).
     */
    @Test
    fun `a live recording through the real companion becomes a meeting`() {
        val seconds = System.getenv("PISAR_LIVE_CAPTURE")?.toDoubleOrNull() ?: return
        if (!binary.canExecute()) return
        val root = Files.createTempDirectory("pisar-live").toFile()
        val log = root.resolve("logs/companion.log")
        val recording =
            Recorder(root, { OsCompanionProcess(binary, log) })
                .start(System.getenv("PISAR_LIVE_SOURCE") ?: "system", "live")
        Thread.sleep((seconds * 1000).toLong())
        val end = recording.stop()
        println("    end: $end")
        root.deleteOnExit()
        kotlin.test.assertTrue(end.stored, "the call never had a level: $end")
        kotlin.test.assertTrue(end.callFrames > 0 && end.microphoneFrames > 0, "$end")
        val models =
            io.github.youndie.pisar.pipeline.ModelStore(
                System.getenv("PISAR_MODELS")?.let(::File) ?: return,
            )
        if (!io.github.youndie.pisar.app.processing.SherpaEngines.required
                .all(models::isInstalled)
        ) {
            return
        }
        io.github.youndie.pisar.store.MeetingStore.open(root.resolve("pisar.db")).use { store ->
            io.github.youndie.pisar.app.processing.Processor(models, store).use { processor ->
                processor.process(end.directory)
                val deadline = System.nanoTime() + 300_000_000_000
                while (processor.state.value !is io.github.youndie.pisar.app.processing.ProcessingState.Done &&
                    processor.state.value !is io.github.youndie.pisar.app.processing.ProcessingState.Failed
                ) {
                    if (System.nanoTime() > deadline) kotlin.test.fail("still ${processor.state.value}")
                    Thread.sleep(100)
                }
                val done = processor.state.value
                println("    processing: $done")
                val id =
                    kotlin.test
                        .assertIs<io.github.youndie.pisar.app.processing.ProcessingState.Done>(
                            done,
                        ).meetingId
                // The microphone is the owner's room: its words are not printed, only how many segments came.
                val segments = store.segments(id)
                println("    ${segments.size} segments, voices ${segments.map { it.speakerId }.distinct()}")
                System.getenv("PISAR_LIVE_EXPECT")?.let { expected ->
                    val found = segments.filter { expected.lowercase() in it.text.lowercase() }
                    found.forEach { println("    [${it.speakerId}] ${it.text}") }
                    kotlin.test.assertTrue(found.isNotEmpty(), "no segment says «$expected»")
                }
            }
        }
    }

    @Test
    fun `the sheet's inputs come from the real companion`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val inputs = CompanionMicrophones { OsCompanionProcess(binary, log) }.inputs()
        // A machine may have no input at all; at most one of those it has is the default.
        kotlin.test.assertTrue(inputs.count { it.isDefault } <= 1, "$inputs")
    }
}
