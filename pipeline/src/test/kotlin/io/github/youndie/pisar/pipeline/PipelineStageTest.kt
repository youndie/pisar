package io.github.youndie.pisar.pipeline

import kotlin.test.Test
import kotlin.test.assertEquals

class PipelineStageTest {
    @Test
    fun `the stages run in the order the processing screen shows them`() {
        assertEquals(
            listOf("Transcription", "Diarization", "VoiceMatching"),
            PipelineStage.entries.map { it.name },
        )
    }
}
