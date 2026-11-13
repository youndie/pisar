package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonProgress
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale
import io.github.youndie.toon.tokens.ToonTypeSpec

/** What the processing panel's buttons do. */
interface ProcessingActions {
    fun installModels()

    fun retry()
}

/**
 * Where the last recording is in its processing, with plain controls (B-36), above whatever screen is
 * open: `Meeting_Processing`'s three stages while it runs, the models' download — `Settings_ModelDownloading`
 * — when one is needed and agreed to. The meeting screen it hands over to is stage 5's.
 */
@Composable
fun ProcessingPanel(
    state: ProcessingState,
    actions: ProcessingActions,
    modifier: Modifier = Modifier,
) {
    val column = modifier.padding(horizontal = 24.dp, vertical = 8.dp)
    when (state) {
        ProcessingState.Idle -> {}

        is ProcessingState.NeedsModels -> {
            Column(column.testTag("ModelsNeeded"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Line("Для расшифровки нужны модели, всего ${megabytes(state.bytes)}:", ToonTypeScale.Body)
                state.missing.forEach { Line("${it.name} — ${megabytes(it.size)}, ${it.license}", ToonTypeScale.Label) }
                Line("Они скачиваются один раз и дальше работают без сети.", ToonTypeScale.Label)
                ToonButton(
                    "Скачать",
                    onClick = actions::installModels,
                    modifier = Modifier.testTag("processing-install"),
                )
            }
        }

        is ProcessingState.Downloading -> {
            Column(column.testTag("Settings_ModelDownloading"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val more = if (state.left > 0) ", ещё ${state.left} после неё" else ""
                Line(
                    "Скачиваю «${state.model.name}»: ${megabytes(state.done)} из ${megabytes(state.total)}$more",
                    ToonTypeScale.Body,
                )
                ToonProgress(value = if (state.total > 0) state.done.toFloat() / state.total else 0f)
            }
        }

        is ProcessingState.Working -> {
            Column(column.testTag("Meeting_Processing"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PipelineStage.entries.forEach { stage -> Line(stageLine(stage, state), ToonTypeScale.Body) }
                if (state.queued > 0) Line("Ещё записей в очереди: ${state.queued}", ToonTypeScale.Label)
            }
        }

        is ProcessingState.Done -> {
            Line(
                "Расшифровано: ${state.segments} реплик, голосов: ${state.voices}",
                ToonTypeScale.Body,
                column.testTag("ProcessingDone"),
            )
        }

        is ProcessingState.Failed -> {
            Column(column.testTag("ProcessingFailed"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Line("Обработка не удалась: ${state.reason}", ToonTypeScale.Body)
                ToonButton("Ещё раз", onClick = actions::retry, modifier = Modifier.testTag("processing-retry"))
            }
        }
    }
}

/** One stage's line: its name in the design's words, and how far it is. */
fun stageLine(
    stage: PipelineStage,
    state: ProcessingState.Working,
): String {
    val name =
        when (stage) {
            PipelineStage.Transcription -> "Распознавание"
            PipelineStage.Diarization -> "Разделение по голосам"
            PipelineStage.VoiceMatching -> "Сопоставление с известными голосами"
        }
    val where =
        when {
            stage == PipelineStage.VoiceMatching -> "появится с профилями голосов"
            stage.ordinal < state.stage.ordinal -> "готово"
            stage == state.stage -> "${(state.fraction * 100).toInt()} %"
            else -> "ждёт"
        }
    return "$name — $where"
}

private fun megabytes(bytes: Long): String = "${(bytes + 500_000) / 1_000_000} МБ"

@Composable
private fun Line(
    text: String,
    type: ToonTypeSpec,
    modifier: Modifier = Modifier,
) {
    BasicText(text, modifier, style = type.textStyle.copy(color = Toon.colors.text))
}
