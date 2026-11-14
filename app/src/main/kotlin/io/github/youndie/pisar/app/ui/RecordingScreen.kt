package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.DEFAULT_MICROPHONE
import io.github.youndie.pisar.app.recording.Levels
import io.github.youndie.pisar.app.recording.RecordingController
import io.github.youndie.pisar.app.recording.RecordingEnd
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.pisar.app.recording.meterFraction
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonProgress
import io.github.youndie.toon.component.ToonRadioGroup
import io.github.youndie.toon.component.ToonRecordButton
import io.github.youndie.toon.component.ToonRecordState
import io.github.youndie.toon.component.ToonSidebarRecording
import io.github.youndie.toon.component.ToonTextField
import io.github.youndie.toon.component.ToonTitleCard
import io.github.youndie.toon.component.ToonTitleCardVariant
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.tokens.ToonTypeScale
import io.github.youndie.toon.tokens.ToonTypeSpec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the `Recording` screen's controls do. */
interface RecordingActions {
    fun openSetup()

    fun choose(source: String)

    fun chooseMicrophone(microphone: String)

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

    override fun chooseMicrophone(microphone: String) {
        scope.launch(dispatcher) { controller.chooseMicrophone(microphone) }
    }

    override fun retitle(title: String) = controller.retitle(title)

    override fun expect(names: String) = controller.expect(names)

    override fun confirm() {
        scope.launch(dispatcher) { controller.confirm() }
    }

    override fun cancel() {
        scope.launch(dispatcher) { controller.cancel() }
    }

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
 * test tag that is its design name, `Recording_<State>`, with the [levels] the sheet and the panel show
 * (B-35). The drawing is stage 5's; what is here is the states, their words and their ways out.
 * [RecordingState.Idle] stands in for `Library_Empty` and [RecordingState.Ended] for
 * `Meeting_Processing`, neither of which is built.
 */
@Composable
fun RecordingScreen(
    state: RecordingState,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
    levels: Levels = Levels.None,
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
                    microphone = Microphone(state.inputs, state.microphone, levels.microphone),
                )
            }

            is RecordingState.SetupNoSource -> {
                SetupSheet(
                    state.title,
                    actions,
                    sources = null,
                    selected = SystemSource,
                    microphone = Microphone(state.inputs, state.microphone, levels.microphone),
                )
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
                RecordingPanel(state.capture, silent = false, actions, levels)
            }

            is RecordingState.Silent -> {
                RecordingPanel(state.capture, silent = true, actions, levels)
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
 * The title bar's record button, the kit's (B-26): «Записать» opens the sheet while nothing is recorded,
 * «Стоп» with the time stops what is (screen-recording, section 0). While the sheet is open it does
 * nothing; while the companion starts or stops it is grey and inert, its spinner turning.
 */
@Composable
fun RecordButton(
    state: RecordingState,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
) {
    val tagged = modifier.testTag("titlebar-record")
    val look =
        when (state) {
            RecordingState.Idle, is RecordingState.StartFailed, is RecordingState.Ended -> {
                ToonRecordState.Idle to
                    actions::openSetup
            }

            is RecordingState.Setup, is RecordingState.SetupNoSource -> {
                ToonRecordState.Idle to {}
            }

            is RecordingState.Recording, is RecordingState.Silent -> {
                ToonRecordState.Recording to {}
            }

            is RecordingState.Starting, RecordingState.Stopping -> {
                ToonRecordState.Stopping to {}
            }
        }
    val since =
        when (state) {
            is RecordingState.Recording -> state.capture.startedAtNanos
            is RecordingState.Silent -> state.capture.startedAtNanos
            else -> null
        }
    ToonRecordButton(
        state = look.first,
        onStart = look.second,
        onStop = actions::stop,
        modifier = tagged,
        elapsed = since?.let { rememberClock(it) } ?: "00:00:00",
        recordLabel = "Записать",
        stopLabel = "Стоп",
        savingLabel = if (state is RecordingState.Starting) "Запускаю" else "Сохраняю",
    )
}

/** The pinned recording's id in the sidebar. */
const val PINNED_RECORDING = "recording"

/**
 * The recording as the sidebar pins it while it runs (`Library_Recording`): its title, the time and the
 * app it records; null while nothing does.
 */
@Composable
fun pinnedRecording(state: RecordingState): ToonSidebarRecording? {
    val capture =
        when (state) {
            is RecordingState.Recording -> state.capture
            is RecordingState.Silent -> state.capture
            else -> return null
        }
    return ToonSidebarRecording(
        PINNED_RECORDING,
        capture.title,
        rememberClock(capture.startedAtNanos),
        sourceName(capture.source.id),
    )
}

/** How the screen names a source: all system sound in the app's words, an application by its name. */
fun ControlMessage.Source.label(): String = if (id == SystemSource.id) "Весь звук системы" else name

/**
 * `Library_Empty`'s content, as the design's placeholder draws it (`PisarPlaceholderView`, B-26): the
 * empty title card, a line on what the app does, and the third way into a recording. The paper panel
 * the design lays it on is not in the kit yet, so it stands on the window's stage.
 */
@Composable
private fun EmptyLibrary(actions: RecordingActions) {
    BoxWithConstraints(Modifier.testTag("Library_Empty"), contentAlignment = Alignment.Center) {
        // The design's sizes are taken from the whole pane; this box is inside the screen's 24 dp.
        val card = minOf(420.dp, maxWidth + 48.dp - 80.dp)
        val tall = maxHeight + 48.dp >= 560.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToonTitleCard(
                variant = ToonTitleCardVariant.Empty,
                title = "Пока тихо",
                sub = "Здесь появятся созвоны",
                width = card,
                height = if (tall) 250.dp else 200.dp,
            )
            // The design's note: 15 px at weight 500, a 1.5 line, Cyrillic in the kit's backing face.
            ToonText(
                "pisar записывает Zoom и Google Meet, не подключаясь к звонку. Всё остаётся на этом Mac.",
                ToonTypeSpec(15f, 22.5f, 500, display = false),
                Modifier.widthIn(max = 420.dp),
                textAlign = TextAlign.Center,
            )
            ToonButton(
                "Записать созвон",
                onClick = actions::openSetup,
                modifier = Modifier.padding(top = 6.dp).testTag("library-record"),
                width = 220.dp,
            )
        }
    }
}

/** The sheet's microphone: the inputs to choose from, the chosen one, its level. */
private class Microphone(
    val inputs: List<ControlMessage.Input>,
    val chosen: String,
    val level: Float?,
)

@Composable
private fun SetupSheet(
    title: String,
    actions: RecordingActions,
    sources: List<ControlMessage.Source>?,
    selected: ControlMessage.Source,
    microphone: Microphone,
) {
    val focus = remember { FocusRequester() }
    // The fields are driven from here, so typing never waits for the state to come back round.
    var typed by remember { mutableStateOf(title) }
    var names by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .testTag(if (sources == null) "Recording_SetupNoSource" else "Recording_Setup")
            // Taller than a small window once the microphones are listed (B-35).
            .verticalScroll(rememberScrollState())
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
        MicrophoneChoice(microphone, actions)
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

/**
 * «По умолчанию» and every input by name, the default one named in brackets, and the chosen one's level.
 * With no inputs listed — an older companion, or none to be had — the default alone, as before B-35.
 */
@Composable
private fun MicrophoneChoice(
    microphone: Microphone,
    actions: RecordingActions,
) {
    Line("Микрофон", ToonTypeScale.Label)
    if (microphone.inputs.isEmpty()) {
        Line("По умолчанию", ToonTypeScale.Body)
    } else {
        val default = microphone.inputs.firstOrNull { it.isDefault }?.name
        val options = listOf(DEFAULT_MICROPHONE) + microphone.inputs.map { it.id }
        ToonRadioGroup(
            options =
                listOf(if (default == null) "По умолчанию" else "По умолчанию ($default)") +
                    microphone.inputs.map { it.name },
            selected = options.indexOf(microphone.chosen).coerceAtLeast(0),
            onSelectedChange = { actions.chooseMicrophone(options[it]) },
            modifier = Modifier.testTag("setup-microphone"),
        )
    }
    Meter("Уровень", microphone.level, "setup-level-microphone")
}

/** A channel's level as a plain bar, in decibels; the design's meter is stage 5's. */
@Composable
private fun Meter(
    label: String,
    peak: Float?,
    tag: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Line(label, ToonTypeScale.Label)
        ToonProgress(value = meterFraction(peak), modifier = Modifier.testTag(tag).width(200.dp))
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

/**
 * The panel of a running recording: the timer, both levels, and the title and the participants, edited
 * here as on the sheet — a quick start begins with neither (B-35).
 */
@Composable
private fun RecordingPanel(
    capture: Capture,
    silent: Boolean,
    actions: RecordingActions,
    levels: Levels,
) {
    // Driven from here, like the sheet's fields; Silent and Recording are separate branches, so a switch
    // between them starts these again from the capture, which already holds what was typed.
    var typed by remember { mutableStateOf(capture.title) }
    var names by remember { mutableStateOf(capture.participants.joinToString(", ")) }
    Column(
        Modifier
            .testTag(if (silent) "Recording_Silent" else "Recording_Recording")
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Line(rememberElapsed(capture.startedAtNanos), ToonTypeScale.Display)
        ToonTextField(
            value = typed,
            onValueChange = {
                typed = it
                actions.retitle(it)
            },
            label = "Название",
            modifier = Modifier.testTag("panel-title"),
        )
        Line("Источник: ${capture.source.label()}", ToonTypeScale.Body)
        Meter("Звонок", levels.call, "panel-level-call")
        Meter("Микрофон", levels.microphone, "panel-level-microphone")
        Line("Участники: я, и кого ещё ждать", ToonTypeScale.Label)
        ToonTextField(
            value = names,
            onValueChange = {
                names = it
                actions.expect(it)
            },
            label = "Через запятую",
            modifier = Modifier.testTag("panel-participants"),
        )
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
    ToonText(text, type, color = Toon.colors.text)
}

/**
 * The clock a recording's timer reads, in [System.nanoTime]'s units. A screenshot fixture stops it:
 * read off the machine, a timer set half a second short of a second's edge turned over while the
 * fixture rendered, and the golden flipped between 12:07 and 12:08 (B-39).
 */
val LocalNanoClock = staticCompositionLocalOf<() -> Long> { System::nanoTime }

/** The time since [since] as the kit's record button shows it, «00:12:07», on [LocalNanoClock], each second. */
@Composable
internal fun rememberClock(since: Long): String {
    val now = LocalNanoClock.current
    val text by produceState(clock(now() - since), since, now) {
        while (true) {
            delay(1_000)
            value = clock(now() - since)
        }
    }
    return text
}

private fun clock(nanos: Long): String {
    val seconds = (nanos / 1_000_000_000).coerceAtLeast(0)
    return listOf(seconds / 3600, seconds / 60 % 60, seconds % 60).joinToString(":") { it.toString().padStart(2, '0') }
}

/** `mm:ss` since [since], on [LocalNanoClock], once a second. */
@Composable
private fun rememberElapsed(since: Long): String {
    val now = LocalNanoClock.current
    val text by produceState(elapsed(now() - since), since, now) {
        while (true) {
            delay(1_000)
            value = elapsed(now() - since)
        }
    }
    return text
}

private fun elapsed(nanos: Long): String {
    val seconds = (nanos / 1_000_000_000).coerceAtLeast(0)
    val minutes = seconds / 60
    val hours = minutes / 60
    val mmss = "${(minutes % 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
    return if (hours > 0) "$hours:$mmss" else mmss
}
