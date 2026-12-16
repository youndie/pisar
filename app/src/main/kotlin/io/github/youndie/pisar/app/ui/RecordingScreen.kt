package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.Levels
import io.github.youndie.pisar.app.recording.RecordingController
import io.github.youndie.pisar.app.recording.RecordingEnd
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.pisar.app.recording.meterFraction
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonLevelMeter
import io.github.youndie.toon.component.ToonLevelState
import io.github.youndie.toon.component.ToonRecordButton
import io.github.youndie.toon.component.ToonRecordState
import io.github.youndie.toon.component.ToonSidebarRecording
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.theme.backed
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale
import io.github.youndie.toon.tokens.ToonTypeSpec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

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
 * (B-35). [RecordingState.Idle] is `Library_Empty`; [RecordingState.Ended] still stands in for
 * `Meeting_Processing`. The sheet's states ([isSheet]) draw `Library_Empty` with [SetupSheet] over it, or,
 * without [sheet], `Library_Empty` alone for the window to lay the sheet over everything (B-53);
 * [setupFrom] is what a start or a refusal shows that the sheet never had on screen.
 */
@Composable
fun RecordingScreen(
    state: RecordingState,
    actions: RecordingActions,
    modifier: Modifier = Modifier,
    levels: Levels = Levels.None,
    stoppingCapture: Capture? = null,
    sheet: Boolean = true,
    setupFrom: RecordingState? = null,
    live: List<LiveTurn>? = null,
) {
    // The panel is drawn to the design (B-47) and fills the pane; the rest stand in its 24 dp, centred.
    var last by remember { mutableStateOf(stoppingCapture) }
    when (state) {
        is RecordingState.Recording -> last = state.capture
        is RecordingState.Silent -> last = state.capture
        else -> Unit
    }
    when {
        state is RecordingState.Recording -> {
            RecordingPanel(state.capture, silent = false, actions, levels, live = live)
        }

        state is RecordingState.Silent -> {
            RecordingPanel(state.capture, silent = true, actions, levels, live = live)
        }

        state == RecordingState.Stopping && last != null -> {
            RecordingPanel(
                last!!,
                silent = false,
                actions,
                levels,
                stopping = true,
                live = live,
            )
        }

        isSheet(state) -> {
            Box(modifier.fillMaxSize()) {
                PlainStates(RecordingState.Idle, actions, Modifier, levels)
                if (sheet) {
                    NamingOver({ w -> SetupSheet(state, actions, w, levels = levels, from = setupFrom) }, top = 0.dp)
                }
            }
        }

        else -> {
            PlainStates(state, actions, modifier, levels)
        }
    }
}

@Composable
private fun PlainStates(
    state: RecordingState,
    actions: RecordingActions,
    modifier: Modifier,
    levels: Levels,
) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        when (state) {
            RecordingState.Idle -> {
                EmptyLibrary(actions)
            }

            // Drawn over the window, which the screen chose before this.
            is RecordingState.Setup, is RecordingState.SetupNoSource, is RecordingState.Starting,
            is RecordingState.StartFailed,
            -> {}

            // Drawn by the panel, which the screen chose before this.
            is RecordingState.Recording, is RecordingState.Silent -> {}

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
    // The screen's own 24 dp is the design's padding.
    Placeholder(
        "Пока тихо",
        "Здесь появятся созвоны",
        "pisar записывает Zoom и Google Meet, не подключаясь к звонку. Всё остаётся ${LocalHost.current.onThisMachine}.",
        Modifier.testTag("Library_Empty"),
        button = "Записать созвон",
        onButton = actions::openSetup,
        buttonTag = "library-record",
        inset = 24.dp,
    )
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
    stopping: Boolean = false,
    live: List<LiveTurn>? = null,
) {
    // `PisarRecordingView` (B-47): the state and the stop button, the timer, the title (edited where it
    // stands), the app and when it started; the two meters, the people expected. Roomier above 600 dp.
    // The caret starts where the value-based field started it: before the title.
    val title = remember { TextFieldState(capture.title, TextRange.Zero) }
    val retitle = rememberUpdatedState<(String) -> Unit> { actions.retitle(it) }
    // The title's Cyrillic in the kit's backing face, as `ToonText` sets it (B-39).
    val backed = rememberUpdatedState(TITLE_SPEC.backed(title.text.toString()))
    val c = Toon.colors
    val tag =
        when {
            stopping -> "Recording_Stopping"
            silent -> "Recording_Silent"
            else -> "Recording_Recording"
        }
    BoxWithConstraints(Modifier.fillMaxSize().testTag(tag)) {
        val roomy = maxHeight > 600.dp
        val pane = maxWidth
        val meter = (pane - 64.dp - 24.dp) / 2
        // With the live text on (B-80) the column takes the pane down to the line under it, and the text
        // the room the rest leaves; without it the panel is as the design draws it.
        val footer = if (roomy) 64.dp else 16.dp
        Column(
            Modifier
                .padding(start = 32.dp, end = 32.dp, top = if (roomy) 28.dp else 16.dp)
                .then(if (live != null) Modifier.fillMaxSize().padding(bottom = footer) else Modifier),
            verticalArrangement =
                Arrangement.spacedBy(
                    if (roomy) {
                        22.dp
                    } else if (silent) {
                        8.dp
                    } else {
                        12.dp
                    },
                ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToonIcon(ToonIcons.Rec, contentDescription = null, size = 20.dp, filled = true, color = c.danger)
                ToonText(
                    if (stopping) "СОХРАНЯЮ ЗАПИСЬ" else "ИДЁТ ЗАПИСЬ",
                    ToonTypeSpec(12f, 16f, 800, display = false),
                    Modifier.weight(1f),
                )
                ToonButton(
                    "Остановить · ${LocalHost.current.keys("⌘⇧R")}",
                    onClick = actions::stop,
                    modifier = Modifier.testTag("panel-stop"),
                    variant = ToonButtonVariant.Outlined,
                    // The design's 210 dp holds «⌘⇧R»; «Ctrl+Shift+R» needs more (B-69).
                    width = if (LocalHost.current == Host.Windows) 270.dp else 210.dp,
                    loading = stopping,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val size =
                    if (roomy) {
                        64f
                    } else if (silent) {
                        38f
                    } else {
                        44f
                    }
                // The design's line is the size itself; Compose lays the figures out taller, so they are held to it.
                Box(Modifier.height(size.dp), contentAlignment = Alignment.CenterStart) {
                    ToonText(
                        rememberClock(capture.startedAtNanos),
                        ToonTypeSpec(size, size, 800, display = false),
                        Modifier.wrapContentHeight(unbounded = true),
                    )
                }
                Row(
                    Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.weight(1f, fill = false).testTag("panel-title")) {
                        BasicTextField(
                            state = title,
                            modifier = Modifier,
                            enabled = !stopping,
                            inputTransformation = remember { ReportEdits(retitle) },
                            textStyle = TITLE_SPEC.textStyle.copy(color = c.text),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            outputTransformation = remember { BackedTitle(backed) },
                        )
                    }
                    ToonIcon(ToonIcons.Edit, contentDescription = "Переименовать", size = 20.dp, color = c.textMuted)
                }
                ToonText(
                    "${appOf(capture)} · идёт звонок · " +
                        "начато в ${startedAt(capture)}",
                    ToonTypeSpec(14f, 20f, 600, display = false),
                    color = c.textMuted,
                )
            }
            if (silent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ToonIcon(ToonIcons.Warning, contentDescription = null, size = 22.dp)
                    ToonText(
                        "Звонок молчит 10 секунд. Если в Zoom говорят, macOS могла не дать доступ к звуку.",
                        ToonTypeSpec(15f, 21f, 700, display = false),
                        Modifier.weight(1f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LevelMeter(
                    "Микрофон",
                    "встроенный",
                    ToonIcons.Mic,
                    levels.microphone,
                    meter,
                    "panel-level-microphone",
                    !stopping,
                )
                LevelMeter(
                    "Звонок",
                    appOf(capture),
                    ToonIcons.Wave,
                    levels.call,
                    meter,
                    "panel-level-call",
                    !stopping,
                    silent,
                )
            }
            // A small window with the live text gives the text the participants' room: they are added on
            // the meeting's page too.
            if (live == null || roomy) {
                ParticipantsField(
                    capture.participants,
                    { actions.expect(it.joinToString(", ")) },
                    minOf(520.dp, pane - 64.dp),
                    Modifier.testTag("panel-participants"),
                    helper = if (roomy) "Помогают сопоставить голоса с именами после обработки." else "",
                    enabled = !stopping,
                )
            }
            if (live != null) LiveTextPanel(live, Modifier.weight(1f))
        }
        if (roomy) {
            ToonText(
                if (live != null) {
                    "Полный транскрипт с голосами — после остановки. Аудио и текст остаются ${LocalHost.current.onThisMachine}."
                } else {
                    "Транскрипт появится после остановки. Аудио и текст остаются ${LocalHost.current.onThisMachine}."
                },
                ToonTypeSpec(14f, 20f, 500, display = false),
                Modifier.align(Alignment.BottomStart).padding(start = 32.dp, end = 32.dp, bottom = 22.dp),
                color = c.textMuted,
            )
        }
    }
}

/** The kit's meter at [peak], its fraction also told to tests and assistive technology. */
@Composable
private fun LevelMeter(
    label: String,
    source: String,
    icon: io.github.youndie.toon.icon.ToonIconGlyph,
    peak: Float?,
    width: androidx.compose.ui.unit.Dp,
    tag: String,
    live: Boolean,
    silent: Boolean = false,
) {
    val fraction = meterFraction(peak)
    Box(Modifier.testTag(tag).semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }) {
        ToonLevelMeter(
            label,
            source = source,
            icon = icon,
            state = if (silent) ToonLevelState.Silent else ToonLevelState.Live,
            level = if (live) fraction else 0f,
            animate = false,
            width = width,
            silentLabel = "Тишина",
            clipLabel = "Слишком громко",
        )
    }
}

private val TITLE_SPEC = ToonTypeSpec(26f, 31f, 400, display = true)

/** The app the capture records, as the library names it: «Zoom» for `app:us.zoom.xos`. */
private fun appOf(capture: Capture): String =
    sourceName(capture.source.id).takeIf { it != capture.source.id } ?: capture.source.label()

/** This Mac's wall clock and zone, which a fixture stops, as it stops [LocalNanoClock]. */
val LocalWallClock = staticCompositionLocalOf<() -> ZonedDateTime> { ZonedDateTime::now }

/** When the capture started, on this Mac's clock: «18:10». */
@Composable
private fun startedAt(capture: Capture): String {
    val ago = (LocalNanoClock.current() - capture.startedAtNanos) / 1_000_000_000
    return LocalWallClock.current().minusSeconds(ago).format(DateTimeFormatter.ofPattern("HH:mm"))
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
                Line(LocalHost.current.silentCallHint, ToonTypeScale.Body)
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
