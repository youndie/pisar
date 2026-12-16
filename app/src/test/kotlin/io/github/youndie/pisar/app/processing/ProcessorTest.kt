package io.github.youndie.pisar.app.processing

import io.github.youndie.pisar.app.recording.WavWriter
import io.github.youndie.pisar.pipeline.Diarizer
import io.github.youndie.pisar.pipeline.ModelException
import io.github.youndie.pisar.pipeline.ModelFile
import io.github.youndie.pisar.pipeline.ModelPackage
import io.github.youndie.pisar.pipeline.ModelStore
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.pisar.pipeline.Recognized
import io.github.youndie.pisar.pipeline.Recognizer
import io.github.youndie.pisar.pipeline.Turn
import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

private fun pack(
    id: String,
    size: Long,
) = ModelPackage(
    id,
    "Model $id",
    "MIT",
    "http://unused/$id",
    size,
    null,
    archive = false,
    directory = id,
    files = listOf(ModelFile("$id.onnx", "0")),
)

/** Two packages, a recognizer that says "piece <n>", a diarizer with one voice; counts what it made and closed. */
private class FakeEngines : Engines {
    override val required = listOf(pack("asr", 400_000_000), pack("voices", 30_000_000))
    val made = AtomicInteger()
    val closed = AtomicInteger()
    val running = AtomicInteger()
    var mostAtOnce = 0

    override fun recognizer(models: ModelStore): Recognizer {
        made.incrementAndGet()
        return object : Recognizer {
            override val model = "fake"

            override fun recognize(
                samples: FloatArray,
                sampleRate: Int,
            ): Recognized {
                mostAtOnce = maxOf(mostAtOnce, running.incrementAndGet())
                Thread.sleep(20)
                running.decrementAndGet()
                return Recognized("piece one", listOf(" piece", " one"), listOf(0.1f, 0.4f), listOf(0.2f, 0.2f))
            }

            override fun close() {
                closed.incrementAndGet()
            }
        }
    }

    override fun diarizer(models: ModelStore): Diarizer =
        object : Diarizer {
            override val model = "fake-diarizer"

            override fun diarize(
                samples: FloatArray,
                speakers: Int?,
                progress: (Double) -> Unit,
            ) = listOf(Turn(0.0, 10.0, 0))

            override fun embed(samples: FloatArray) = floatArrayOf(1f)

            override fun close() {
                closed.incrementAndGet()
            }
        }
}

/** Installs a package by writing its file, reporting half and all; [gate] holds it at half; [refuse] fails it. */
private class FakeInstaller(
    private val models: ModelStore,
    private val gate: CountDownLatch? = null,
    private val refuse: Boolean = false,
) : Installer {
    override fun install(
        model: ModelPackage,
        progress: (Long, Long) -> Unit,
    ) {
        if (refuse) throw ModelException("checksum", "sha256 mismatch")
        progress(model.size / 2, model.size)
        gate?.await(5, TimeUnit.SECONDS)
        models.directory(model).mkdirs()
        models.directory(model).resolve(model.files.single().name).writeText("weights")
        progress(model.size, model.size)
    }
}

class ProcessorTest {
    private val root: File = Files.createTempDirectory("pisar-processing").toFile()
    private val models = ModelStore(root.resolve("models"))
    private val store = MeetingStore.open(root.resolve("pisar.db"))
    private val engines = FakeEngines()
    private val opened = mutableListOf<Processor>()

    @AfterTest
    fun close() {
        opened.forEach { it.close() }
        store.close()
    }

    private fun processor(installer: Installer = FakeInstaller(models)) =
        Processor(models, store, engines, installer).also {
            opened +=
                it
        }

    private fun installAll() = engines.required.forEach { FakeInstaller(models).install(it) { _, _ -> } }

    /** A stored recording as the recorder leaves one: a call with speech at 1–2 s. */
    private fun recording(name: String): File {
        val dir = root.resolve("recordings/$name").apply { mkdirs() }
        dir.resolve("meta.json").writeText("""{"title":"$name","source":"system","startedAt":"2026-11-13T10:00:00Z"}""")
        WavWriter(dir.resolve("call.wav"), 16_000, 1).use { w ->
            w.write(
                FloatArray(4 * 16_000) { i ->
                    if (i in
                        16_000 until 32_000
                    ) {
                        (0.3 * sin(2 * PI * 440 * i / 16_000)).toFloat()
                    } else {
                        0f
                    }
                },
            )
        }
        return dir
    }

    private fun Processor.await(until: (ProcessingState) -> Boolean): ProcessingState {
        val deadline = System.nanoTime() + 10_000_000_000
        while (System.nanoTime() < deadline) {
            val now = state.value
            if (until(now)) return now
            Thread.sleep(5)
        }
        fail("never reached: last ${state.value}")
    }

    @Test
    fun `with its models missing a recording waits for the owner, who is told which and how big`() {
        val processor = processor()
        processor.process(recording("20261113-100000-aaaa0001"))
        val needs = assertIs<ProcessingState.NeedsModels>(processor.await { it is ProcessingState.NeedsModels })
        assertEquals(listOf("asr", "voices"), needs.missing.map { it.id })
        assertEquals(430_000_000, needs.bytes)
        assertEquals(0, engines.made.get())
        assertTrue(store.meetings().isEmpty())
    }

    @Test
    fun `agreed to, the models come down and the recording becomes a meeting`() {
        val gate = CountDownLatch(1)
        val processor = processor(FakeInstaller(models, gate))
        val dir = recording("20261113-100000-aaaa0002")
        processor.process(dir)
        processor.await { it is ProcessingState.NeedsModels }
        processor.installModels()
        val downloading = assertIs<ProcessingState.Downloading>(processor.await { it is ProcessingState.Downloading })
        assertEquals("asr", downloading.model.id)
        assertEquals(200_000_000, downloading.done)
        assertEquals(1, downloading.left)
        gate.countDown()
        val done = assertIs<ProcessingState.Done>(processor.await { it is ProcessingState.Done })
        assertEquals(dir.name, done.meetingId)
        assertEquals(1, done.voices)
        assertEquals(done.segments, store.segments(dir.name).size)
        assertTrue(dir.resolve("transcript.json").isFile)
    }

    @Test
    fun `at start the recordings that ended and are not meetings are queued, oldest first`() {
        installAll()
        val first = recording("20261113-100000-aaaa0009").apply { resolve("end.json").writeText("{}") }
        val stillRecording = recording("20261113-100000-aaaa0010")
        val second = recording("20261113-100000-aaaa0011").apply { resolve("end.json").writeText("{}") }
        val processor = processor()
        assertEquals(listOf(first, second), processor.resume(root.resolve("recordings")))
        processor.await { it is ProcessingState.Done && it.recording == second }
        assertEquals(setOf(first.name, second.name), store.meetings().map { it.id }.toSet())
        assertTrue(stillRecording.name !in store.meetings().map { it.id })
        // Started again, nothing is left to queue.
        assertEquals(emptyList(), processor().resume(root.resolve("recordings")))
    }

    @Test
    fun `a recording waiting behind another is listed as waiting, and leaves the list when its turn comes`() {
        val processor = processor()
        val first = recording("20261113-100000-aaaa0007")
        val second = recording("20261113-100000-aaaa0008")
        processor.process(first)
        processor.process(second)
        // No models: the first stops at NeedsModels, still at the head of the queue, the second behind it.
        processor.await { it is ProcessingState.NeedsModels }
        assertEquals(listOf(first, second), processor.waiting.value)
        installAll()
        processor.installModels()
        processor.await { it is ProcessingState.Done && it.recording == second }
        assertEquals(emptyList(), processor.waiting.value)
    }

    @Test
    fun `the voices are matched while the store imports the meeting, and the panel is told so`() {
        installAll()
        val processor = processor()
        val rec = recording("20261113-100000-aaaa0009")
        // The store's import is synchronized on it: holding it keeps the processor at the import.
        synchronized(store) {
            processor.process(rec)
            val matching = processor.await { it is ProcessingState.Working && it.stage == PipelineStage.VoiceMatching }
            assertIs<ProcessingState.Working>(matching)
            assertEquals(emptyList(), store.meetings().map { it.id }.filter { it == rec.name })
        }
        processor.await { it is ProcessingState.Done && it.recording == rec }
    }

    @Test
    fun `recordings are processed one after another, each loading the models and letting them go`() {
        installAll()
        val processor = processor()
        val first = recording("20261113-100000-aaaa0003")
        val second = recording("20261113-100000-aaaa0004")
        processor.process(first)
        processor.process(second)
        processor.await { it is ProcessingState.Done && it.recording == second }
        assertEquals(setOf(first.name, second.name), store.meetings().map { it.id }.toSet())
        assertEquals(1, engines.mostAtOnce)
        assertEquals(2, engines.made.get())
        assertEquals(4, engines.closed.get()) // a recognizer and a diarizer for each
    }

    @Test
    fun `a recording that cannot be processed fails, and goes again when retried`() {
        installAll()
        val processor = processor()
        val dir = root.resolve("recordings/20261113-100000-aaaa0005").apply { mkdirs() }
        processor.process(dir)
        val failed = assertIs<ProcessingState.Failed>(processor.await { it is ProcessingState.Failed })
        assertTrue("call.wav" in failed.reason, failed.reason)
        recording(dir.name)
        processor.retry()
        assertIs<ProcessingState.Done>(processor.await { it is ProcessingState.Done })
        assertEquals(listOf(dir.name), store.meetings().map { it.id })
    }

    @Test
    fun `a download that fails says which model, and a retry asks again`() {
        val processor = processor(FakeInstaller(models, refuse = true))
        processor.process(recording("20261113-100000-aaaa0006"))
        processor.await { it is ProcessingState.NeedsModels }
        processor.installModels()
        val failed = assertIs<ProcessingState.Failed>(processor.await { it is ProcessingState.Failed })
        assertTrue("Model asr" in failed.reason && "sha256" in failed.reason, failed.reason)
        processor.retry()
        assertIs<ProcessingState.NeedsModels>(processor.await { it is ProcessingState.NeedsModels })
    }

    @Test
    fun `a processed recording keeps its audio as Ogg Opus, and the store lists that file`() {
        installAll()
        val dir = recording("20261113-100000-aaaa0021")
        processor().process(dir)
        val id = dir.name
        val deadline = System.nanoTime() + 10_000_000_000
        // The store follows the Opus file before its WAV goes (RecordingCompression), so wait for both.
        while (System.nanoTime() < deadline &&
            (store.audio(id).none { it.file.name == "call.opus" } || dir.resolve("call.wav").exists())
        ) {
            Thread.sleep(5)
        }
        val audio = store.audio(id).single()
        assertEquals(dir.resolve("call.opus").absolutePath, audio.file.absolutePath)
        assertEquals(dir.resolve("call.opus").length(), audio.bytes)
        assertTrue(!dir.resolve("call.wav").exists())
    }

    @Test
    fun `a meeting made before compression is compressed at start`() {
        installAll()
        val dir = recording("20261113-100000-aaaa0022")
        store.import(
            dir.also { it.resolve("transcript.json").writeText("""{"model":"m","audioSeconds":4.0,"segments":[]}""") },
        )
        assertEquals(
            "call.wav",
            store
                .audio(dir.name)
                .single()
                .file.name,
        )
        processor().compressStored()
        // The store follows the Opus file before the WAV is deleted (RecordingCompression): wait for both.
        val deadline = System.nanoTime() + 10_000_000_000
        while (System.nanoTime() < deadline &&
            (
                store
                    .audio(dir.name)
                    .single()
                    .file.name != "call.opus" ||
                    dir.resolve("call.wav").exists()
            )
        ) {
            Thread.sleep(5)
        }
        assertEquals(
            "call.opus",
            store
                .audio(dir.name)
                .single()
                .file.name,
        )
        assertTrue(!dir.resolve("call.wav").exists())
    }
}
