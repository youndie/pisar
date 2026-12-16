package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonProgress
import io.github.youndie.toon.draw.ToonRadii
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.theme.backed
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeSpec
import kotlin.math.roundToInt

// B-50: the popover under the menu bar item, the design's `PisarMenuBarView`
// (`reference/design/project/PisarMenuBarView.dc.html`): a 320 dp sheet in three states.

/** What the menu bar item shows: the design's `MenuBar_Idle`, `MenuBar_Recording` and `MenuBar_Processing`. */
sealed interface MenuBarState {
    /** Nothing is recorded; [source] is what a quick start records, or null when it opens the sheet. */
    data class Idle(
        val source: String?,
        val canRecord: Boolean = true,
    ) : MenuBarState

    /** A recording runs since [since] on [LocalNanoClock]; [line] names its source and title. */
    data class Recording(
        val since: Long,
        val line: String,
    ) : MenuBarState

    /** A recording is processed: [stage] at [fraction], and [line] names it and its length. */
    data class Processing(
        val stage: String,
        val fraction: Float,
        val line: String,
    ) : MenuBarState
}

/** The popover's buttons. */
interface MenuBarActions {
    fun record()

    fun stop()

    fun openWindow()

    fun quit()
}

/** The popover itself: what the menu bar item's click shows. */
@Composable
fun MenuBarPopover(
    state: MenuBarState,
    actions: MenuBarActions,
    modifier: Modifier = Modifier,
) {
    val host = LocalHost.current
    ToonPanel(modifier.width(320.dp).testTag("menubar-popover"), seed = 12, radii = POPOVER_RADII) {
        Column(
            Modifier.padding(start = 22.dp, top = 20.dp, end = 22.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Mark(state)
                BasicText(
                    HEAD.backed(head(state).uppercase()),
                    Modifier.testTag("menubar-head"),
                    style = HEAD.textStyle.copy(color = Toon.colors.text, letterSpacing = 1.44.sp),
                )
            }
            when (state) {
                is MenuBarState.Recording -> {
                    Tabular(rememberClock(state.since), TIME, Modifier.testTag("menubar-time").cssLineBox(36.dp))
                }

                is MenuBarState.Processing -> {
                    // The design's gap is 8 px under a progress box it lays out 5 px taller than the bar.
                    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        ToonProgress(Modifier.testTag("menubar-progress"), value = state.fraction, width = 276.dp)
                        Tabular("${state.stage} · ${(state.fraction * 100).toInt()}%", STAGE)
                    }
                }

                is MenuBarState.Idle -> {}
            }
            ToonText(sub(state), SUB, Modifier.testTag("menubar-line"), color = Toon.colors.textMuted)
            when (state) {
                is MenuBarState.Idle -> {
                    ToonButton(
                        "Записать · ${host.keys("⌘⇧R")}",
                        onClick = actions::record,
                        modifier = Modifier.testTag("menubar-record"),
                        width = 276.dp,
                        enabled = state.canRecord,
                    )
                }

                is MenuBarState.Recording -> {
                    ToonButton(
                        "Остановить · ${host.keys("⌘⇧R")}",
                        onClick = actions::stop,
                        modifier = Modifier.testTag("menubar-stop"),
                        variant = ToonButtonVariant.Outlined,
                        width = 276.dp,
                    )
                }

                is MenuBarState.Processing -> {}
            }
            // The design has «Открыть окно» alone; «Выйти» is the native menu's, which the popover replaces.
            Row(Modifier.offset(x = (-14).dp), verticalAlignment = Alignment.CenterVertically) {
                ToonButton(
                    "Открыть окно",
                    onClick = actions::openWindow,
                    modifier = Modifier.testTag("menubar-open"),
                    variant = ToonButtonVariant.Text,
                    width = 170.dp,
                )
                ToonButton(
                    "Выйти",
                    onClick = actions::quit,
                    modifier = Modifier.testTag("menubar-quit"),
                    variant = ToonButtonVariant.Text,
                    width = 110.dp,
                )
            }
        }
    }
}

/** The 18 dp mark before the head: the wave, the red dot of a recording, or the spinner's arc. */
@Composable
private fun Mark(state: MenuBarState) {
    val c = Toon.colors
    when (state) {
        is MenuBarState.Idle -> {
            ToonIcon(ToonIcons.Wave, null, Modifier.size(18.dp), size = 18.dp, color = c.text)
        }

        is MenuBarState.Recording -> {
            Canvas(Modifier.size(18.dp)) {
                val centre = Offset(size.width / 2, size.height / 2)
                drawCircle(c.ink, 6.3.dp.toPx(), centre)
                drawCircle(c.danger, 4.9.dp.toPx(), centre)
            }
        }

        is MenuBarState.Processing -> {
            Canvas(Modifier.size(18.dp)) {
                val r = 6.dp.toPx()
                val stroke = 2.4.dp.toPx()
                drawArc(
                    c.primary,
                    startAngle = -90f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(size.width / 2 - r, size.height / 2 - r),
                    size = Size(2 * r, 2 * r),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

internal fun head(state: MenuBarState): String =
    when (state) {
        is MenuBarState.Idle -> "Записи нет"
        is MenuBarState.Recording -> "Идёт запись"
        is MenuBarState.Processing -> "Обрабатываю запись"
    }

/**
 * The line under the head. The design's idle line says a call is going on; the app knows only what a
 * quick start records, so it names that instead. The design's processing line promises a notification,
 * which the app does not send, so the line stops before it.
 */
internal fun sub(state: MenuBarState): String =
    when (state) {
        is MenuBarState.Idle -> {
            if (state.source != null) {
                "${state.source} · как в прошлый раз. Запись начнётся сразу, без листа: название и участников " +
                    "можно поправить потом."
            } else {
                "Запись начнётся с листа: выберите, что записывать."
            }
        }

        is MenuBarState.Recording -> {
            state.line
        }

        is MenuBarState.Processing -> {
            "${state.line}. Окно можно не открывать."
        }
    }

private val POPOVER_RADII = ToonRadii(8f, 14f, 18f, 12f)
private val HEAD = ToonTypeSpec(12f, 14f, 800, display = false)
private val TIME = ToonTypeSpec(36f, 36f, 800, display = false)
private val STAGE = ToonTypeSpec(13f, 16f, 700, display = false)
private val SUB = ToonTypeSpec(14f, 19.6f, 600, display = false)

/**
 * What the menu bar item shows: a running recording first, then a recording being processed, else idle.
 * [lastSource] is what a quick start records; [processed] is the page of the recording in processing,
 * once read; [busy] is a recording being set up, started or stopped.
 */
fun menuBarState(
    recording: RecordingState,
    processing: ProcessingState,
    lastSource: String?,
    processed: MeetingPage?,
    busy: Boolean,
): MenuBarState {
    val capture = (recording as? RecordingState.Recording)?.capture ?: (recording as? RecordingState.Silent)?.capture
    if (capture !=
        null
    ) {
        return MenuBarState.Recording(capture.startedAtNanos, "${capture.source.name} · ${capture.title}")
    }
    if (processing is ProcessingState.Working) {
        val stage =
            when (processing.stage) {
                PipelineStage.Transcription -> "Распознавание речи"
                PipelineStage.Diarization -> "Разделение по голосам"
                PipelineStage.VoiceMatching -> "Сопоставление голосов"
            }
        val line =
            if (processed != null) {
                "${processed.title} · ${(processed.durationSeconds / 60).roundToInt()} мин"
            } else {
                processing.recording.name
            }
        return MenuBarState.Processing(stage, processing.fraction.toFloat(), line)
    }
    return MenuBarState.Idle(lastSource, canRecord = !busy)
}

/**
 * CSS's line box of [height] around a line whose face is taller: the glyphs' box centred in it, and
 * [height] laid out. The design's 36 px time has `line-height: 1`; Compose lays no line shorter than
 * its face, which put the time 4 px low and everything under it 6 px low.
 */
private fun Modifier.cssLineBox(height: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val box = height.roundToPx()
        layout(placeable.width, box) { placeable.place(0, (box - placeable.height) / 2) }
    }

/** [text] with the design's `font-variant-numeric: tabular-nums`: digits of one width. */
@Composable
private fun Tabular(
    text: String,
    spec: ToonTypeSpec,
    modifier: Modifier = Modifier,
) = BasicText(
    spec.backed(text),
    modifier,
    style = spec.textStyle.copy(color = Toon.colors.text, fontFeatureSettings = "tnum"),
)
