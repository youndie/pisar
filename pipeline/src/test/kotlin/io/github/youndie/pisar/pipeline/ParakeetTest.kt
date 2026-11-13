package io.github.youndie.pisar.pipeline

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The real model on a real recording, when it is installed: `PISAR_MODELS`, else the research cache
 * (B-34). Skipped without it, like the real companion's test — the model is 487 MB and is not fetched
 * by a test.
 */
class ParakeetTest {
    private val models =
        System.getenv("PISAR_MODELS")?.let(::File)
            ?: File(System.getProperty("user.home"), ".cache/pisar-research/models")
    private val store = ModelStore(models)
    private val model = ModelManifest.parakeetV3

    @Test
    fun `the package's English sample, as the call channel of a recording, becomes a segment`() {
        if (!store.isInstalled(model)) return
        val recording = Files.createTempDirectory("pisar-parakeet").toFile()
        store.directory(model).resolve("test_wavs/en.wav").copyTo(recording.resolve("call.wav"))
        val transcript =
            ParakeetRecognizer(
                store.directory(model),
            ).use { TranscriptionPipeline(it).transcribe(recording) }
        assertEquals(model.id, transcript.model)
        val text = transcript.segments.joinToString(" ") { it.text }
        // The sample is Kennedy's "ask not what your country can do for you".
        assertTrue("your country" in text.lowercase(), text)
        assertTrue(transcript.segments.all { it.channel == Channel.Call && it.end > it.start })
    }

    @Test
    fun `the manifest names the files the installed package holds`() {
        if (!store.isInstalled(model)) return
        assertTrue(model.files.all { store.directory(model).resolve(it).isFile })
        assertTrue(model.url.endsWith("/asr-models/${model.directory}.tar.bz2"))
    }
}
