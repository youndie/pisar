package io.github.youndie.pisar.pipeline

import java.io.File
import java.nio.file.Files
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The real models on real audio, when they are installed: `PISAR_MODELS`, else the research cache
 * (B-34). Skipped without them, like the real companion's test — they are over 500 MB and no test
 * fetches them.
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
    fun `every installed package's files are the ones the manifest states`() {
        for (p in ModelManifest.all.filter { store.isInstalled(it) }) {
            for (f in p.files) {
                val digest = MessageDigest.getInstance("SHA-256")
                DigestInputStream(store.file(p, f.name).inputStream(), digest).use { input ->
                    val buffer = ByteArray(1 shl 20)
                    var read = 0
                    while (read >= 0) read = input.read(buffer)
                }
                assertEquals(f.sha256, digest.digest().joinToString("") { "%02x".format(it) }, "${p.id}/${f.name}")
            }
        }
    }
}
