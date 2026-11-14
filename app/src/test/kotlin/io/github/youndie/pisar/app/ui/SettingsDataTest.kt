package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.pipeline.ModelManifest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** What Settings shows of the models, the data and the look (B-48). */
class SettingsDataTest {
    @Test
    fun `the voices' row is here only when both of its models are`() {
        val rows = modelRows { it != ModelManifest.speakerEmbedding }
        assertEquals(listOf("Распознавание речи", "Разделение по голосам"), rows.map { it.title })
        assertEquals(listOf(true, false), rows.map { it.installed })
        assertEquals("Parakeet TDT 0.6B v3 · 487 МБ", rows[0].sub)
    }

    @Test
    fun `sizes and counts read as the design writes them`() {
        assertEquals(
            "Занято 12,4 ГБ" to "214 созвонов, из них 9,8 ГБ — аудио",
            storageLines(12_400_000_000, 9_800_000_000, 214),
        )
        assertEquals("210 из 480 МБ · запись работает и без неё", downloadLine(210_000_000, 480_000_000))
    }

    @Test
    fun `the look is kept across launches, and a missing or broken file is the default`() {
        val dir = Files.createTempDirectory("pisar-look").toFile()
        try {
            val file = LookFile(dir.resolve("look"))
            assertEquals(Look(), file.read())
            file.write(Look(theme = 2, reduceMotion = true))
            assertEquals(Look(theme = 2, reduceMotion = true), LookFile(dir.resolve("look")).read())
            dir.resolve("look").writeText("theme=x")
            assertEquals(Look(), file.read())
        } finally {
            dir.deleteRecursively()
        }
    }
}
