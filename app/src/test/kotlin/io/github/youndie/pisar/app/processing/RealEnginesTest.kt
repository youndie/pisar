package io.github.youndie.pisar.app.processing

import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.ModelStore
import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The app's processing on the real models, when all three are installed (`PISAR_MODELS`, else the
 * research cache): the model package's English sample as a recording's call, through to the store.
 */
class RealEnginesTest {
    private val models =
        ModelStore(
            System.getenv("PISAR_MODELS")?.let(::File)
                ?: File(System.getProperty("user.home"), ".cache/pisar-research/models"),
        )

    @Test
    fun `a recording becomes a meeting on the models the app ships with`() {
        if (!SherpaEngines.required.all(models::isInstalled)) return
        val root = Files.createTempDirectory("pisar-real").toFile()
        val dir = root.resolve("recordings/20261113-100000-real0001").apply { mkdirs() }
        models.directory(ModelManifest.parakeetV3).resolve("test_wavs/en.wav").copyTo(dir.resolve("call.wav"))
        dir
            .resolve(
                "meta.json",
            ).writeText("""{"title":"sample","source":"system","startedAt":"2026-11-13T10:00:00Z"}""")
        MeetingStore.open(root.resolve("pisar.db")).use { store ->
            Processor(models, store).use { processor ->
                processor.process(dir)
                val deadline = System.nanoTime() + 120_000_000_000
                while (processor.state.value !is ProcessingState.Done &&
                    processor.state.value !is ProcessingState.Failed
                ) {
                    if (System.nanoTime() > deadline) fail("still ${processor.state.value}")
                    Thread.sleep(50)
                }
                val done = assertIs<ProcessingState.Done>(processor.state.value)
                val text = store.segments(done.meetingId).joinToString(" ") { it.text }
                assertTrue("your country" in text.lowercase(), text)
                assertEquals(dir.name, done.meetingId)
            }
        }
    }
}
