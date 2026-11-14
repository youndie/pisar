package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.pisar.pipeline.Progress
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A call that ended is in the sidebar at once, with where its processing is (live test, 2026-11-14). */
class PendingRecordingsTest {
    private val zone = ZoneId.of("Europe/Berlin")

    /** A recording as the recorder leaves one: meta.json, and end.json once it ended. */
    private fun recording(
        name: String,
        title: String,
    ): File =
        Files.createTempDirectory("pisar-pending").toFile().resolve(name).apply {
            mkdirs()
            resolve(
                "meta.json",
            ).writeText("""{"title":"$title","source":"system","startedAt":"2026-11-14T12:59:44Z"}""")
            resolve("end.json").writeText("""{"reason":"stopped","endedAt":"2026-11-14T14:56:10Z"}""")
        }

    @Test
    fun `the one being processed comes first with its stage, the queued ones after it`() {
        val long = recording("20261114-125944-cc9cef7c", "Созвон 14 ноя, 13:59")
        val next = recording("20261114-150000-aaaa0001", "Созвон 14 ноя, 16:00")
        val working = ProcessingState.Working(long, PipelineStage.Diarization, 0.34, 1)
        val dirs = pendingDirectories(working, listOf(next))
        assertEquals(listOf(long, next), dirs)
        val group = pendingGroup(dirs.mapNotNull(::pendingRecording), working, zone)!!
        assertEquals("Обрабатываются", group.label)
        assertEquals(listOf(PENDING_PREFIX + long.name, PENDING_PREFIX + next.name), group.items.map { it.id })
        assertEquals("13:59 · 1 ч 56 мин · Разделяю голоса 34%", group.items[0].meta)
        assertEquals("В очереди", group.items[1].meta.substringAfterLast(" · "))
    }

    @Test
    fun `segmentation's pass, a failure and a finished recording read as they are`() {
        val dir = recording("20261114-125944-cc9cef7c", "x")
        assertEquals(
            "Размечаю речь",
            pendingStatus(dir, ProcessingState.Working(dir, PipelineStage.Diarization, Progress.UNMEASURED, 0)),
        )
        assertEquals("Не получилось", pendingStatus(dir, ProcessingState.Failed(dir, "boom")))
        assertEquals(emptyList(), pendingDirectories(ProcessingState.Done(dir, dir.name, 3, 1), emptyList()))
        assertNull(pendingGroup(emptyList(), ProcessingState.Idle, zone))
    }
}
