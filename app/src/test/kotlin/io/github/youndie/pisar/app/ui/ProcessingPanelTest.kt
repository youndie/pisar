package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.toon.theme.ToonTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

@OptIn(ExperimentalTestApi::class)
class ProcessingPanelTest {
    private val dir = File("recordings/test")

    @Test
    fun `each state of processing is drawn, and its buttons do what they say`() {
        val clicked = mutableListOf<String>()
        val actions =
            object : ProcessingActions {
                override fun installModels() {
                    clicked += "install"
                }

                override fun retry() {
                    clicked += "retry"
                }
            }
        val states =
            listOf(
                ProcessingState.NeedsModels(dir, ModelManifest.all) to "ModelsNeeded",
                ProcessingState.Downloading(dir, ModelManifest.parakeetV3, 1, 2, 2) to "Settings_ModelDownloading",
                ProcessingState.Working(dir, PipelineStage.Diarization, 0.4, 1) to "Meeting_Processing",
                ProcessingState.Done(dir, "m", 12, 3) to "ProcessingDone",
                ProcessingState.Failed(dir, "no call.wav") to "ProcessingFailed",
            )
        runComposeUiTest {
            mainClock.autoAdvance = false
            var shown by mutableStateOf<ProcessingState>(ProcessingState.Idle)
            setContent { ToonTheme { ProcessingPanel(shown, actions) } }
            for ((state, tag) in states) {
                shown = state
                repeat(100) {
                    mainClock.advanceTimeByFrame()
                    if (onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return@repeat
                }
                if (onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) fail("$tag never appeared")
                if (tag == "ModelsNeeded") onNodeWithTag("processing-install").performClick()
                if (tag == "ProcessingFailed") onNodeWithTag("processing-retry").performClick()
            }
        }
        assertEquals(listOf("install", "retry"), clicked)
    }

    @Test
    fun `the three stages read as the design names them, with where each is`() {
        val working = ProcessingState.Working(dir, PipelineStage.Diarization, 0.42, 0)
        assertEquals(
            listOf(
                "Распознавание — готово",
                "Разделение по голосам — 42 %",
                "Сопоставление с известными голосами — появится с профилями голосов",
            ),
            PipelineStage.entries.map { stageLine(it, working) },
        )
    }
}
