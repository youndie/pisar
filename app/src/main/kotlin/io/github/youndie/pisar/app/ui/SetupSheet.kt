package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.recording.DEFAULT_MICROPHONE
import io.github.youndie.pisar.app.recording.Levels
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.pisar.app.recording.meterFraction
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonLevelMeter
import io.github.youndie.toon.component.ToonMenu
import io.github.youndie.toon.component.ToonMenuItem
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonRadioGroup
import io.github.youndie.toon.component.ToonTextField
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeSpec

// B-53: «Новая запись» (`PisarRecordSetup`), the sheet over the window: the call's source, the microphone
// and its level on the left, the title and the people expected on the right; while the companion starts
// the same sheet waits with its button turning, and a refused start says why on it.

/** The sheet's states: the two of setup, the start, the refusal. */
fun isSheet(state: RecordingState): Boolean =
    state is RecordingState.Setup || state is RecordingState.SetupNoSource ||
        state is RecordingState.Starting || state is RecordingState.StartFailed

/** What the sheet was filled with, kept for the start and the refusal, whose states do not carry it. */
private class Filled(
    val sources: List<ControlMessage.Source>?,
    val selected: ControlMessage.Source,
    val title: String,
    val participants: List<String>,
    val inputs: List<ControlMessage.Input>,
    val microphone: String,
)

private fun filled(state: RecordingState): Filled? =
    when (state) {
        is RecordingState.Setup -> {
            Filled(state.sources, state.selected, state.title, state.participants, state.inputs, state.microphone)
        }

        is RecordingState.SetupNoSource -> {
            Filled(null, SystemSource, state.title, state.participants, state.inputs, state.microphone)
        }

        else -> {
            null
        }
    }

private val HEAD = ToonTypeSpec(26f, 30f, 400, display = true)
private val HINT = ToonTypeSpec(13f, 18f, 600, display = false)
private val GROUP = ToonTypeSpec(11f, 14f, 800, display = false)
private val WARN = ToonTypeSpec(15f, 21f, 700, display = false)
private val NOTE = ToonTypeSpec(14f, 20f, 500, display = false)

/**
 * The sheet for [state], [width] wide — 760 at most and 120 narrower than the window, as [NamingOver]
 * places it. [from] is what a start or a refusal shows when the sheet was not on screen before it (a
 * fixture); on screen, the sheet keeps what it was filled with. [onSettings] opens the system's privacy
 * pane from a refusal; without it that button is inert.
 */
@Composable
fun SetupSheet(
    state: RecordingState,
    actions: RecordingActions,
    width: Dp,
    modifier: Modifier = Modifier,
    levels: Levels = Levels.None,
    from: RecordingState? = null,
    onSettings: (() -> Unit)? = null,
) {
    // Read only when the state changes, so it need not be observed.
    val kept = remember { arrayOfNulls<Filled>(1).also { it[0] = from?.let(::filled) } }
    filled(state)?.let { kept[0] = it }
    val sheet =
        kept[0] ?: Filled(
            (state as? RecordingState.Starting)?.source?.let(::listOf),
            (state as? RecordingState.Starting)?.source ?: SystemSource,
            "",
            emptyList(),
            emptyList(),
            DEFAULT_MICROPHONE,
        )
    val busy = state is RecordingState.Starting
    val failed = state as? RecordingState.StartFailed
    val c = Toon.colors
    val focus = remember { FocusRequester() }
    // The fields are driven from here, so typing never waits for the state to come back round.
    var typed by remember { mutableStateOf(sheet.title) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val col = (width - 56.dp - 28.dp) / 2
    val tag =
        when {
            busy -> "Recording_Starting"
            failed != null -> "Recording_StartFailed"
            sheet.sources == null -> "Recording_SetupNoSource"
            else -> "Recording_Setup"
        }
    val go = if (failed != null) actions::openSetup else actions::confirm
    val close = if (failed != null) actions::dismiss else actions::cancel
    ToonPanel(
        modifier
            .width(width)
            .testTag(tag)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || busy) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.Enter -> {
                        go()
                        true
                    }

                    Key.Escape -> {
                        close()
                        true
                    }

                    else -> {
                        false
                    }
                }
            },
        seed = 6,
    ) {
        Column(
            Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The design's line is 30 dp; Compose lays the display face out taller, so it is held to it.
            Row(Modifier.fillMaxWidth().height(30.dp)) {
                ToonText(
                    "Новая запись",
                    HEAD,
                    Modifier.weight(1f).wrapContentHeight(Alignment.Top, unbounded = true),
                )
                ToonText("Enter — начать · Esc — закрыть", HINT, Modifier.padding(top = 7.dp), color = c.textMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(Modifier.width(col), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToonText("ИСТОЧНИК ЗВОНКА", GROUP, color = c.textMuted)
                    if (sheet.sources == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ToonIcon(ToonIcons.Info, contentDescription = null, size = 22.dp, color = c.text)
                            ToonText("Ни одно приложение сейчас не звучит.", WARN)
                        }
                    }
                    val sources = sheet.sources ?: listOf(SystemSource)
                    ToonRadioGroup(
                        options = sources.map { it.offered() },
                        selected = sources.indexOfFirst { it.id == sheet.selected.id }.coerceAtLeast(0),
                        onSelectedChange = { actions.choose(sources[it].id) },
                        modifier = Modifier.offset(x = (-10).dp).testTag("setup-source"),
                        enabled = !busy,
                    )
                    if (sheet.sources == null) {
                        ToonText(
                            "Как только в Zoom или Google Meet появится звук, приложение появится в списке.",
                            NOTE,
                            color = c.textMuted,
                        )
                    }
                    Spacer(Modifier.heightIn(min = 6.dp))
                    ToonText("МИКРОФОН", GROUP, color = c.textMuted)
                    Microphone(
                        sheet,
                        levels.microphone,
                        col,
                        live = !busy,
                        open = menu,
                        onOpen = { menu = it },
                        actions,
                    )
                }
                Column(Modifier.width(col).padding(top = 4.dp)) {
                    ToonTextField(
                        value = typed,
                        onValueChange = {
                            typed = it
                            actions.retitle(it)
                        },
                        label = "Название",
                        modifier = Modifier.offset(x = (-14).dp).testTag("setup-title"),
                        width = col,
                        enabled = !busy,
                    )
                    ParticipantsField(
                        sheet.participants,
                        { actions.expect(it.joinToString(", ")) },
                        col,
                        Modifier.testTag("setup-participants"),
                        // The design leaves the people editable while the companion starts, as the panel does.
                        helper = "Необязательно. Помогает сопоставить голоса с именами.",
                    )
                }
            }
            if (failed != null) {
                Row(
                    Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ToonIcon(ToonIcons.Warning, contentDescription = null, size = 22.dp, color = c.dangerText)
                    ToonText(refusal(failed), WARN, Modifier.weight(1f), color = c.dangerText)
                    ToonButton(
                        "Открыть настройки",
                        onClick = { onSettings?.invoke() },
                        modifier = Modifier.testTag("failed-settings"),
                        variant = ToonButtonVariant.Outlined,
                        width = 200.dp,
                        enabled = onSettings != null,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                ToonButton(
                    "Отмена",
                    onClick = close,
                    modifier = Modifier.testTag(if (failed != null) "failed-close" else "setup-cancel"),
                    variant = ToonButtonVariant.Text,
                    width = 130.dp,
                    enabled = !busy,
                )
                ToonButton(
                    if (failed != null) "Попробовать снова" else "Начать запись",
                    onClick = go,
                    modifier = Modifier.testTag(if (failed != null) "failed-retry" else "setup-start"),
                    width = 220.dp,
                    loading = busy,
                )
            }
        }
    }
}

/**
 * A source as the sheet offers it: Zoom with its call, Chrome as the Meet tab the app takes it for (the
 * library names it «Google Meet» too), anything else by its name.
 */
private fun ControlMessage.Source.offered(): String =
    when (id) {
        "app:us.zoom.xos" -> "Zoom · идёт звонок"
        "app:com.google.Chrome" -> "Chrome · вкладка Google Meet"
        else -> label()
    }

/** Why the start was refused, in the design's words when it was the system's permission. */
private fun refusal(failed: RecordingState.StartFailed): String =
    if ("permission" in failed.message.lowercase()) {
        "Нет доступа к звуку системы: macOS не дала разрешение на запись."
    } else {
        "Запись не началась: ${failed.message}"
    }

/**
 * The design's meter for the chosen microphone; a click on it lists «По умолчанию» and every input, as
 * the kit's menu, to choose another (B-35). Its fraction is told to tests and assistive technology.
 */
@Composable
private fun Microphone(
    sheet: Filled,
    peak: Float?,
    width: Dp,
    live: Boolean,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    actions: RecordingActions,
) {
    val default = sheet.inputs.firstOrNull { it.isDefault }?.name
    val chosen = sheet.inputs.firstOrNull { it.id == sheet.microphone }
    val shown = chosen ?: sheet.inputs.firstOrNull { it.isDefault }
    val fraction = meterFraction(peak)
    Box {
        Box(
            Modifier
                .testTag("setup-level-microphone")
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }
                .clickable(enabled = live && sheet.inputs.isNotEmpty()) { onOpen(!open) },
        ) {
            ToonLevelMeter(
                shown?.name ?: "Микрофон",
                source =
                    when {
                        // Core Audio's own device ids: `BuiltInMicrophoneDevice` is the Mac's.
                        shown?.id?.startsWith("BuiltIn") == true -> "встроенный"

                        chosen == null -> "по умолчанию"

                        else -> ""
                    },
                icon = ToonIcons.Mic,
                level = if (live) fraction else 0f,
                animate = false,
                width = width,
                seed = 1,
                silentLabel = "Тишина",
                clipLabel = "Слишком громко",
            )
        }
        if (open && sheet.inputs.isNotEmpty()) {
            val ids = listOf(DEFAULT_MICROPHONE) + sheet.inputs.map { it.id }
            ToonMenu(
                listOf(
                    ToonMenuItem(
                        if (default ==
                            null
                        ) {
                            "По умолчанию"
                        } else {
                            "По умолчанию ($default)"
                        },
                        ToonIcons.Mic,
                    ),
                ) +
                    sheet.inputs.map { ToonMenuItem(it.name) },
                Modifier.floatingMenu().padding(top = 54.dp).testTag("setup-microphone"),
                selected = ids.indexOf(sheet.microphone).coerceAtLeast(0),
                width = width,
                onSelect = {
                    onOpen(false)
                    actions.chooseMicrophone(ids[it])
                },
            )
        }
    }
}
