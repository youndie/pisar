package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.RecordingController
import io.github.youndie.pisar.app.recording.RecordingEnd
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonRadioGroup
import io.github.youndie.toon.component.ToonTextField
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the `Recording` screen's controls do. */
interface RecordingActions {
    fun openSetup()

    fun choose(source: String)

    fun retitle(title: String)

    fun expect(names: String)

    fun confirm()

    fun cancel()

    fun dismiss()

    fun stop()

    fun quickStart()
}

/** The [RecordingController] behind the controls; its blocking calls run on [dispatcher], never on a click. */
class ControllerActions(
    private val controller: RecordingController,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RecordingActions {
    override fun openSetup() {
        scope.launch(dispatcher) { controller.openSetup() }
    }

    override fun choose(source: String) = controller.choose(source)

    override fun retitle(title: String) = controller.retitle(title)

    override fun expect(names: String) = controller.expect(names)

    override fun confirm() {
        scope.launch(dispatcher) { controller.confirm() }
    }

    override fun cancel() = controller.cancel()

    override fun dismiss() = controller.dismiss()

    override fun stop() {
        scope.launch(dispatcher) { controller.stop() }
    }

    override fun quickStart() {
        scope.launch(dispatcher) { controller.quickStart() }
    }
}

/**
 * The `Recording` screen with plain controls (B-16): every state of screen-recording, each under a
 * test tag that is its design name, `Recording_<State>`. The drawing is stage 5's; what is here is the
 * states, their words and their ways out. [RecordingState.Idle] stands in for `Library_Empty` and
 * [RecordingState.Ended] for `Meeting_Processing`, neither of which is built.
 */
@Composable
fun RecordingScreen(
    state: RecordingState,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        when (state) {
            RecordingState.Idle -> {
                EmptyLibrary(actions)
            }

            is RecordingState.Setup -> {
                SetupSheet(
                    state.title,
                    actions,
                    sources = state.sources,
                    selected = state.selected,
                )
            }

            is RecordingState.SetupNoSource -> {
                SetupSheet(state.title, actions, sources = null, selected = SystemSource)
            }

            is RecordingState.Starting -> {
                Busy(
                    "Recording_Starting",
                    "Запускаю запись: ${state.source.label()}",
                    "Начать",
                )
            }

            is RecordingState.StartFailed -> {
                StartFailed(state, actions)
            }

            is RecordingState.Recording -> {
                RecordingPanel(state.capture, silent = false, actions)
            }

            is RecordingState.Silent -> {
                RecordingPanel(state.capture, silent = true, actions)
            }

            RecordingState.Stopping -> {
                Busy("Recording_Stopping", "Закрываю запись", "Остановить")
            }

            is RecordingState.Ended -> {
                Ended(state.outcome, actions)
            }
        }
    }
}

/**
 * The title bar's record button: it opens the sheet while nothing is recorded and shows the timer
 * while something is (screen-recording, section 0).
 */
@Composable
fun RecordButton(
    state: RecordingState,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
) {
    val tagged = modifier.testTag("titlebar-record")
    when (state) {
        RecordingState.Idle, is RecordingState.StartFailed, is RecordingState.Ended -> {
            ToonButton(
                "Записать",
                onClick = actions::openSetup,
                modifier = tagged,
                variant = ToonButtonVariant.Outlined,
            )
        }

        is RecordingState.Recording -> {
            ToonButton("● ${rememberElapsed(state.capture.startedAtNanos)}", onClick = {}, modifier = tagged)
        }

        is RecordingState.Silent -> {
            ToonButton("● ${rememberElapsed(state.capture.startedAtNanos)}", onClick = {}, modifier = tagged)
        }

        is RecordingState.Setup, is RecordingState.SetupNoSource -> {
            ToonButton(
                "Записать",
                onClick = {},
                modifier = tagged,
                variant = ToonButtonVariant.Outlined,
                enabled = false,
            )
        }

        is RecordingState.Starting, RecordingState.Stopping -> {
            ToonButton(
                "Записать",
                onClick = {},
                modifier = tagged,
                variant = ToonButtonVariant.Outlined,
                loading = true,
            )
        }
    }
}

/** How the screen names a source: all system sound in the app's words, an application by its name. */
fun ControlMessage.Source.label(): String = if (id == SystemSource.id) "Весь звук системы" else name

@Composable
private fun EmptyLibrary(actions: RecordingActions) {
    Column(Modifier.testTag("Library_Empty"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Line("Записей пока нет", ToonTypeScale.Title)
        ToonButton("Записать", onClick = actions::openSetup, modifier = Modifier.testTag("library-record"))
    }
}

@Composable
private fun SetupSheet(
    title: String,
    actions: RecordingActions,
    sources: List<ControlMessage.Source>?,
    selected: ControlMessage.Source,
) {
    val focus = remember { FocusRequester() }
    // The fields are driven from here, so typing never waits for the state to come back round.
    var typed by remember { mutableStateOf(title) }
    var names by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .testTag(if (sources == null) "Recording_SetupNoSource" else "Recording_Setup")
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.key == Key.Enter && e.type == KeyEventType.KeyDown) {
                    actions.confirm()
                    true
                } else {
                    false
                }
            },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Line("Новая запись", ToonTypeScale.Title)
        Line("Источник", ToonTypeScale.Label)
        if (sources == null) {
            Line("Ни одно приложение сейчас не звучит. Можно записать весь звук системы.", ToonTypeScale.Body)
            Line(selected.label(), ToonTypeScale.Body)
        } else {
            ToonRadioGroup(
                options = sources.map { it.label() },
                selected = sources.indexOfFirst { it.id == selected.id },
                onSelectedChange = { actions.choose(sources[it].id) },
                modifier = Modifier.testTag("setup-source"),
            )
        }
        Line("Микрофон: по умолчанию", ToonTypeScale.Body)
        ToonTextField(
            value = typed,
            onValueChange = {
                typed = it
                actions.retitle(it)
            },
            label = "Название",
            modifier = Modifier.testTag("setup-title"),
        )
        Line("Участники: я, и кого ещё ждать", ToonTypeScale.Label)
        ToonTextField(
            value = names,
            onValueChange = {
                names = it
                actions.expect(it)
            },
            label = "Через запятую",
            modifier = Modifier.testTag("setup-participants"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ToonButton("Начать", onClick = actions::confirm, modifier = Modifier.testTag("setup-start"))
            ToonButton(
                "Отмена",
                onClick = actions::cancel,
                modifier = Modifier.testTag("setup-cancel"),
                variant = ToonButtonVariant.Text,
            )
        }
    }
}

@Composable
private fun Busy(
    tag: String,
    line: String,
    button: String,
) {
    Column(Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Line(line, ToonTypeScale.Title)
        ToonButton(button, onClick = {}, loading = true)
    }
}

@Composable
private fun StartFailed(
    state: RecordingState.StartFailed,
    actions: RecordingActions,
) {
    Column(Modifier.testTag("Recording_StartFailed"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Line("Запись не началась", ToonTypeScale.Title)
        Line(state.message, ToonTypeScale.Body)
        // Settings_PermissionMissing is not built; until it is, the way there is the system's own pane.
        Line("Проверьте разрешения на захват звука и микрофон в Системных настройках.", ToonTypeScale.Body)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ToonButton("Ещё раз", onClick = actions::openSetup, modifier = Modifier.testTag("failed-retry"))
            ToonButton(
                "Закрыть",
                onClick = actions::dismiss,
                modifier = Modifier.testTag("failed-close"),
                variant = ToonButtonVariant.Text,
            )
        }
    }
}

@Composable
private fun RecordingPanel(
    capture: Capture,
    silent: Boolean,
    actions: RecordingActions,
) {
    Column(
        Modifier.testTag(if (silent) "Recording_Silent" else "Recording_Recording"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Line(rememberElapsed(capture.startedAtNanos), ToonTypeScale.Display)
        Line(capture.title, ToonTypeScale.Title)
        Line("Источник: ${capture.source.label()}", ToonTypeScale.Body)
        Line("Участники: ${(listOf("я") + capture.participants).joinToString()}", ToonTypeScale.Body)
        if (silent) {
            Line(
                "Звонок молчит уже 10 секунд. Если в нём говорят — у pisar нет разрешения на захват звука.",
                ToonTypeScale.Body,
            )
        }
        ToonButton("Остановить", onClick = actions::stop, modifier = Modifier.testTag("panel-stop"))
    }
}

@Composable
private fun Ended(
    outcome: RecordingEnd,
    actions: RecordingActions,
) {
    Column(Modifier.testTag("RecordingEnded"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when {
            !outcome.stored -> {
                Line("Звонок так и не прозвучал — запись не сохранена", ToonTypeScale.Title)
                Line("Проверьте разрешение на захват звука в Системных настройках.", ToonTypeScale.Body)
            }

            outcome.reason == "stopped" -> {
                Line("Запись сохранена", ToonTypeScale.Title)
                Line(outcome.directory.path, ToonTypeScale.Body)
            }

            else -> {
                Line("Запись прервалась, сохранено то, что успело записаться", ToonTypeScale.Title)
                Line("Причина: ${outcome.reason}", ToonTypeScale.Body)
                Line(outcome.directory.path, ToonTypeScale.Body)
            }
        }
        ToonButton("Закрыть", onClick = actions::dismiss, modifier = Modifier.testTag("ended-close"))
    }
}

@Composable
private fun Line(
    text: String,
    type: io.github.youndie.toon.tokens.ToonTypeSpec,
) {
    BasicText(text, style = type.textStyle.copy(color = Toon.colors.text))
}

/** `mm:ss` since [since], on [System.nanoTime]'s clock, once a second. */
@Composable
private fun rememberElapsed(since: Long): String {
    val text by produceState(elapsed(since), since) {
        while (true) {
            delay(1_000)
            value = elapsed(since)
        }
    }
    return text
}

private fun elapsed(since: Long): String {
    val seconds = ((System.nanoTime() - since) / 1_000_000_000).coerceAtLeast(0)
    val minutes = seconds / 60
    val hours = minutes / 60
    val mmss = "${(minutes % 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
    return if (hours > 0) "$hours:$mmss" else mmss
}
