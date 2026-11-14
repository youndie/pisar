package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.pipeline.PipelineStage
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A recording before its transcript, in the meeting's place (B-42). */
class MeetingProgressTest {
    @Test
    fun `the stages before the running one are done, the running one shows its share, the rest wait`() {
        val s = stagesAt(PipelineStage.Diarization, 0.46).stages
        assertEquals(
            listOf(
                "Распознавание речи",
                "Разделение по голосам",
                "Сопоставление с известными голосами",
            ),
            s.map {
                it.label
            },
        )
        assertEquals(listOf("Готово", "46%", "Ждёт"), s.map { it.status })
        assertEquals(listOf(1f, 0.46f, 0f), s.map { it.value })
    }

    @Test
    fun `diarization's first pass runs with no count, and says so instead of a zero percent`() {
        val s = stagesAt(PipelineStage.Diarization, io.github.youndie.pisar.pipeline.Progress.UNMEASURED).stages
        assertEquals(listOf("Готово", "Размечаю речь", "Ждёт"), s.map { it.status })
        assertEquals(listOf(1f, 0f, 0f), s.map { it.value })
    }

    @Test
    fun `a recording's header comes from its meta, with the owner and the expected participants`() {
        val dir = Files.createTempDirectory("pisar-progress").toFile()
        try {
            dir.resolve("meta.json").writeText(
                """{"title":"Созвон 12 ноя, 18:10","source":"us.zoom.xos","participants":["Марина","Тимур"],""" +
                    """"startedAt":"2026-11-12T15:10:00Z"}""",
            )
            // Where the recorder puts the end: end.json beside meta.json (Recorder.finish).
            dir.resolve("end.json").writeText("""{"reason":"stopped","endedAt":"2026-11-12T15:32:00Z"}""")
            val page = recordingPage(dir, ZoneId.of("Europe/Moscow"))!!
            assertEquals("Созвон 12 ноя, 18:10", page.title)
            assertEquals(listOf("Чт, 12 ноября", "18:10–18:32", "22 мин", "Zoom"), page.facts)
            assertEquals(listOf("Я", "Марина", "Тимур"), page.people.map { it.name })
            assertNull(recordingPage(dir.resolve("missing"), ZoneId.of("Europe/Moscow")))
        } finally {
            dir.deleteRecursively()
        }
    }
}
