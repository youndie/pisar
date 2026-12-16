package io.github.youndie.pisar.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.youndie.appframe.AppFrame
import io.github.youndie.appframe.TitleBarStyle
import io.github.youndie.pisar.app.mcp.McpAccess
import io.github.youndie.pisar.app.mcp.RecordingsInProgress
import io.github.youndie.pisar.app.playback.MeetingPlayer
import io.github.youndie.pisar.app.processing.ProcessingState
import io.github.youndie.pisar.app.processing.Processor
import io.github.youndie.pisar.app.processing.retitleProcessing
import io.github.youndie.pisar.app.recording.CompanionCaptureProbe
import io.github.youndie.pisar.app.recording.CompanionMicrophones
import io.github.youndie.pisar.app.recording.CompanionSourceLister
import io.github.youndie.pisar.app.recording.CompanionSystemAccess
import io.github.youndie.pisar.app.recording.FileLastSource
import io.github.youndie.pisar.app.recording.LiveRecordingStarter
import io.github.youndie.pisar.app.recording.LiveSetting
import io.github.youndie.pisar.app.recording.OsCompanionProcess
import io.github.youndie.pisar.app.recording.Recorder
import io.github.youndie.pisar.app.recording.RecordingController
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemAccess
import io.github.youndie.pisar.app.storage.AudioRetention
import io.github.youndie.pisar.app.ui.CallEndedDialog
import io.github.youndie.pisar.app.ui.ControllerActions
import io.github.youndie.pisar.app.ui.Host
import io.github.youndie.pisar.app.ui.LibrarySidebar
import io.github.youndie.pisar.app.ui.LiveTurn
import io.github.youndie.pisar.app.ui.LookFile
import io.github.youndie.pisar.app.ui.MEETING_PANEL
import io.github.youndie.pisar.app.ui.McpActions
import io.github.youndie.pisar.app.ui.MeetingAudio
import io.github.youndie.pisar.app.ui.MeetingEdit
import io.github.youndie.pisar.app.ui.MeetingFind
import io.github.youndie.pisar.app.ui.MeetingPage
import io.github.youndie.pisar.app.ui.MeetingProgress
import io.github.youndie.pisar.app.ui.MeetingView
import io.github.youndie.pisar.app.ui.MenuBarActions
import io.github.youndie.pisar.app.ui.MenuBarItem
import io.github.youndie.pisar.app.ui.ModelRow
import io.github.youndie.pisar.app.ui.NAV_SETTINGS
import io.github.youndie.pisar.app.ui.NAV_SPEAKERS
import io.github.youndie.pisar.app.ui.NamingOver
import io.github.youndie.pisar.app.ui.NamingPage
import io.github.youndie.pisar.app.ui.NamingSheet
import io.github.youndie.pisar.app.ui.Onboarding
import io.github.youndie.pisar.app.ui.OnboardingScreen
import io.github.youndie.pisar.app.ui.PENDING_PREFIX
import io.github.youndie.pisar.app.ui.PINNED_RECORDING
import io.github.youndie.pisar.app.ui.PLACEHOLDER_PANEL
import io.github.youndie.pisar.app.ui.PendingRecording
import io.github.youndie.pisar.app.ui.PeopleDialog
import io.github.youndie.pisar.app.ui.PeopleDialogView
import io.github.youndie.pisar.app.ui.PersonRow
import io.github.youndie.pisar.app.ui.ProcessingActions
import io.github.youndie.pisar.app.ui.ProcessingPanel
import io.github.youndie.pisar.app.ui.RECORDING_PANEL
import io.github.youndie.pisar.app.ui.RecordButton
import io.github.youndie.pisar.app.ui.RecordingScreen
import io.github.youndie.pisar.app.ui.SETTINGS_PANEL
import io.github.youndie.pisar.app.ui.SPEAKERS_PANEL
import io.github.youndie.pisar.app.ui.SettingsPermissions
import io.github.youndie.pisar.app.ui.SettingsScreen
import io.github.youndie.pisar.app.ui.SetupSheet
import io.github.youndie.pisar.app.ui.SpeakersView
import io.github.youndie.pisar.app.ui.StorageInfo
import io.github.youndie.pisar.app.ui.WindowBody
import io.github.youndie.pisar.app.ui.WindowLayout
import io.github.youndie.pisar.app.ui.WindowShortcut
import io.github.youndie.pisar.app.ui.audioDeletedLine
import io.github.youndie.pisar.app.ui.copyToClipboard
import io.github.youndie.pisar.app.ui.downloadLine
import io.github.youndie.pisar.app.ui.homeRelative
import io.github.youndie.pisar.app.ui.isSheet
import io.github.youndie.pisar.app.ui.libraryGroups
import io.github.youndie.pisar.app.ui.librarySearch
import io.github.youndie.pisar.app.ui.liveTurns
import io.github.youndie.pisar.app.ui.meetingPage
import io.github.youndie.pisar.app.ui.menuBarState
import io.github.youndie.pisar.app.ui.modelRows
import io.github.youndie.pisar.app.ui.namingPage
import io.github.youndie.pisar.app.ui.onboardingModels
import io.github.youndie.pisar.app.ui.pendingDirectories
import io.github.youndie.pisar.app.ui.pendingGroup
import io.github.youndie.pisar.app.ui.pendingRecording
import io.github.youndie.pisar.app.ui.personRows
import io.github.youndie.pisar.app.ui.pinnedRecording
import io.github.youndie.pisar.app.ui.recordingPage
import io.github.youndie.pisar.app.ui.stagesAt
import io.github.youndie.pisar.app.ui.storageLines
import io.github.youndie.pisar.app.ui.windowShortcut
import io.github.youndie.pisar.pipeline.LiveTranscription
import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.ModelStore
import io.github.youndie.pisar.pipeline.ParakeetRecognizer
import io.github.youndie.pisar.store.Meeting
import io.github.youndie.pisar.store.MeetingStore
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonSidebarGroup
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonStage
import io.github.youndie.toon.theme.ToonTheme
import io.github.youndie.toon.theme.ToonThemes
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.Dimension
import java.io.File
import java.time.Instant
import java.time.ZoneId

/**
 * The window, on the shell research D6 settled, at the design's reference size, and the menu bar
 * item. Both drive one [RecordingController]: the title bar's button and the empty library open the
 * setup sheet, the menu bar's «Записать» starts with the last source and no sheet (B-16).
 */
fun main() {
    // The menu bar glyphs are template images, tinted by the system; read once, when the first tray icon is made.
    System.setProperty("apple.awt.enableTemplateImages", "true")
    val paths = AppPaths.fromEnvironment()
    val companion = BundledCompanion.runnable(paths.companion, paths.data)
    // One line a person reads when capture does not start: which companion, and whether it can run.
    System.err.println("pisar: companion $companion (${if (companion.canExecute()) "found" else "missing"})")
    val launch = { OsCompanionProcess(companion, paths.companionLog) }
    val store = MeetingStore.open(paths.store)
    // Audio past the chosen days goes at launch; by default it is kept (B-22).
    val retention = AudioRetention(paths.data.resolve("audio-retention-days")).also { it.apply(store) }
    // A stored recording becomes a meeting by itself: transcribed, diarized, imported (B-36).
    val processor =
        Processor(ModelStore(paths.models), store).also {
            it.resume(paths.data.resolve("recordings"))
            it.compressStored()
        }
    val processingActions =
        object : ProcessingActions {
            override fun installModels() = processor.installModels()

            override fun retry() = processor.retry()
        }
    // Off until the owner turns it on in Settings (B-78, research D18): then each recording is recognized
    // while it runs, if the speech model is installed.
    val liveSetting = LiveSetting(paths.data.resolve("live-transcript"))
    val liveModels = ModelStore(paths.models)
    val starter =
        LiveRecordingStarter(Recorder(paths.data, launch), liveSetting::read) { handle ->
            if (!liveModels.isInstalled(ModelManifest.parakeetV3)) {
                null
            } else {
                LiveTranscription(
                    handle.directory,
                    { ParakeetRecognizer(liveModels.directory(ModelManifest.parakeetV3)) },
                    LiveRecordingStarter.offset(handle),
                )
            }
        }
    val lastSource = FileLastSource(paths.lastSource)
    val controller =
        RecordingController(
            starter = starter,
            sources = CompanionSourceLister(launch),
            microphones = CompanionMicrophones(launch),
            lastSource = lastSource,
            onEnded = { end -> if (end.stored) processor.process(end.directory) },
        )
    val models = ModelStore(paths.models)
    // What the system allows the app, asked of a companion of its own (B-49); nothing is asked on Windows.
    val access = if (Host.current == Host.Mac) CompanionSystemAccess(launch) else null
    // The first run (B-49): before anything was recorded, until the owner has been through it once.
    val onboarded = paths.data.resolve("onboarded")
    val firstRun = MutableStateFlow(!onboarded.exists() && store.meetings().isEmpty())
    val onboarding =
        if (!firstRun.value) {
            null
        } else {
            Onboarding(
                access = access,
                models = ModelManifest.all,
                modelLines = onboardingModels(),
                isInstalled = models::isInstalled,
                installer = { model, progress -> models.install(model, progress) },
                probe = CompanionCaptureProbe(launch, CompanionMicrophones(launch), CompanionSourceLister(launch)),
                openSystemSettings = ::openPrivacy,
                finished = {
                    onboarded.writeText("")
                    firstRun.value = false
                },
            )
        }
    val lookFile = LookFile(paths.data.resolve("look"))
    // A meeting's audio, played from the meeting's view (B-44).
    val player = MeetingPlayer()
    // Off until the owner turns it on in Settings; then on at every launch (B-24).
    val unstored =
        RecordingsInProgress(paths.data.resolve("recordings"), store) {
            when (val now = controller.state.value) {
                is RecordingState.Recording -> now.capture.directory
                is RecordingState.Silent -> now.capture.directory
                else -> null
            }
        }
    val mcp = McpAccess(paths.data, store, live = unstored).also { it.restore() }
    val mcpActions =
        object : McpActions {
            override fun turnOn() = mcp.turnOn()

            override fun turnOff() = mcp.turnOff()

            override fun newToken() = mcp.newToken()

            override fun copy(text: String) = copyToClipboard(text)
        }
    application {
        val scope = rememberCoroutineScope()
        val actions = remember { ControllerActions(controller, scope) }
        val state by controller.state.collectAsState()
        val levels by controller.levels.collectAsState()
        val callEnded by controller.callEnded.collectAsState()
        // The live text on the recording panel (B-80), read as get_live_transcript reads it, once a second,
        // while the live layer runs for this recording: on when it started, with the model installed.
        var liveDirectory by remember { mutableStateOf<File?>(null) }
        when (val now = state) {
            is RecordingState.Recording -> liveDirectory = now.capture.directory
            is RecordingState.Silent -> liveDirectory = now.capture.directory
            RecordingState.Stopping -> Unit
            else -> liveDirectory = null
        }
        val liveRuns =
            remember(liveDirectory) {
                liveDirectory != null && liveSetting.read() && liveModels.isInstalled(ModelManifest.parakeetV3)
            }
        val liveText by produceState<List<LiveTurn>?>(null, liveDirectory, liveRuns) {
            val directory = liveDirectory ?: return@produceState
            if (!liveRuns) return@produceState
            value = emptyList()
            while (true) {
                // A recording being stored leaves the list as it last stood, not empty, until the panel goes.
                val read = withContext(Dispatchers.IO) { unstored.transcript(directory.name) }
                if (read != null) value = liveTurns(read.lines)
                delay(1_000)
            }
        }
        var windowVisible by remember { mutableStateOf(true) }
        var settingsOpen by remember { mutableStateOf(false) }
        val mcpState by mcp.state.collectAsState()
        val processing by processor.state.collectAsState()
        val firstRunOpen by firstRun.collectAsState()
        var retentionDays by remember { mutableStateOf(retention.days()) }
        var query by remember { mutableStateOf("") }
        // The look (B-48), kept in the data directory; what Settings shows of the models and the data.
        var look by remember { mutableStateOf(lookFile.read()) }
        var liveOn by remember { mutableStateOf(liveSetting.read()) }
        var storageInfo by remember { mutableStateOf<StorageInfo?>(null) }
        var modelList by remember { mutableStateOf(emptyList<ModelRow>()) }
        // The people screen (B-46): its rows, a row's open menu, and a dialog over the window.
        var speakersOpen by remember { mutableStateOf(false) }
        var people by remember { mutableStateOf(emptyList<PersonRow>()) }
        var personMenu by remember { mutableStateOf<String?>(null) }
        var peopleDialog by remember { mutableStateOf<PeopleDialog?>(null) }
        var peopleEdits by remember { mutableStateOf(0) }
        val zone = remember { ZoneId.systemDefault() }
        // The library's «Сегодня» and «Вчера» are this Mac's days.
        val clock: () -> Instant = Instant::now
        val today = { clock().atZone(zone).toLocalDate() }
        // The library is read again whenever processing moves, so a meeting appears once it is imported.
        var meetings by remember { mutableStateOf(emptyList<Meeting>()) }
        LaunchedEffect(processing) { meetings = withContext(Dispatchers.IO) { store.meetings() } }
        // The meeting open beside the sidebar: the one chosen, else the newest (Library_Content).
        var chosen by remember { mutableStateOf<String?>(null) }
        val open = chosen?.takeIf { id -> meetings.any { it.id == id } } ?: meetings.maxByOrNull { it.startedAt }?.id
        var page by remember { mutableStateOf<MeetingPage?>(null) }
        // A meeting read while something records (Library_Recording); the pinned row goes back.
        var reading by remember { mutableStateOf(false) }
        // The find in the open meeting (Meeting_Find): ⌘F opens it, Escape empties and closes it; a search
        // in the sidebar opens the meeting with the same words found.
        var findQuery by remember { mutableStateOf<String?>(null) }
        var findAt by remember { mutableStateOf(0) }
        val findFocus = remember { FocusRequester() }
        // The library's search field, which ⌘K / Ctrl+K focuses as its hint says (B-73).
        val searchFocus = remember { FocusRequester() }
        LaunchedEffect(query) {
            findQuery = query.ifBlank { null }
            findAt = 0
        }
        // The sidebar's search (Library_SearchResults, Library_NoResults): null while the field is empty.
        var results by remember { mutableStateOf<List<ToonSidebarGroup>?>(null) }
        LaunchedEffect(query, meetings) {
            results =
                query.takeIf { it.isNotBlank() }?.let { q ->
                    withContext(
                        Dispatchers.IO,
                    ) { librarySearch(store.search(q, limit = 500), meetings, q, today(), zone) }
                }
        }
        // The open meeting's recordings, or the line that says when and why they went (B-44).
        var audioFiles by remember { mutableStateOf(emptyList<File>()) }
        var audioGone by remember { mutableStateOf<String?>(null) }
        // An edit of the open meeting's people (B-45) reads it again.
        var edits by remember { mutableStateOf(0) }
        var adding by remember { mutableStateOf<String?>(null) }
        var reassigning by remember { mutableStateOf<Int?>(null) }
        // The voice being named (Speakers_Naming, B-52), and its sheet's page.
        var naming by remember { mutableStateOf<NamingPage?>(null) }
        var known by remember { mutableStateOf(emptyList<String>()) }
        LaunchedEffect(open, meetings, edits) {
            adding = null
            reassigning = null
            withContext(Dispatchers.IO) {
                known = store.profiles().map { it.name }
                page =
                    open?.let { id ->
                        store.meeting(id)?.let { meetingPage(it, store.speakers(id), store.segments(id), zone) }
                    }
                audioFiles = open?.let { id -> store.audio(id).map { it.file }.filter { it.isFile } }.orEmpty()
                audioGone =
                    open?.takeIf { audioFiles.isEmpty() }?.let { id ->
                        store.audioDeletion(id)?.let { audioDeletedLine(it, zone) }
                            ?: "Аудио этого созвона нет. Текст и имена остаются."
                    }
            }
        }
        val heard by player.state.collectAsState()
        LaunchedEffect(meetings, peopleEdits, speakersOpen) {
            if (!speakersOpen) return@LaunchedEffect
            people =
                withContext(Dispatchers.IO) {
                    personRows(
                        meetings,
                        meetings.associate { it.id to store.speakers(it.id) },
                        store.profiles(),
                        today(),
                        zone,
                    )
                }
        }
        // Read each time Settings opens: the owner may have changed them in the system's settings since.
        var permissions by remember { mutableStateOf<SettingsPermissions?>(null) }
        LaunchedEffect(settingsOpen) {
            if (!settingsOpen || access == null) return@LaunchedEffect
            val grants = withContext(Dispatchers.IO) { access.status() }
            permissions = grants?.let { g -> SettingsPermissions(g.microphone, g.systemAudio) { openPrivacy(it) } }
        }
        LaunchedEffect(settingsOpen, meetings, processing) {
            if (!settingsOpen) return@LaunchedEffect
            withContext(Dispatchers.IO) {
                modelList = modelRows(models::isInstalled)
                val audio = meetings.sumOf { m -> store.audio(m.id).sumOf { it.bytes } }
                val total =
                    paths.data
                        .walkTopDown()
                        .filter { it.isFile }
                        .sumOf { it.length() }
                val (used, detail) = storageLines(total, audio, meetings.size)
                storageInfo = StorageInfo(homeRelative(paths.data), used, detail) { openLog(paths.data) }
            }
        }
        // Recordings ended but not yet meetings, listed above the days with where their processing is.
        val waiting by processor.waiting.collectAsState()
        val pendingDirs = pendingDirectories(processing, waiting)
        var pending by remember { mutableStateOf(emptyList<PendingRecording>()) }
        // A recording renamed before it is a meeting (B-75) reads its meta.json again, here and in its page.
        var recordingTitles by remember { mutableStateOf(0) }
        LaunchedEffect(pendingDirs, recordingTitles) {
            pending =
                withContext(Dispatchers.IO) { pendingDirs.mapNotNull(::pendingRecording) }
        }
        val running = state is RecordingState.Recording || state is RecordingState.Silent
        LaunchedEffect(running) { if (!running) reading = false }
        // A recording being processed, or whose processing failed, stands in the meeting's place
        // (Meeting_Processing, Meeting_Failed) until the owner opens a meeting instead.
        val inProgress =
            (processing as? ProcessingState.Working)?.recording ?: (processing as? ProcessingState.Failed)?.recording
        var setAside by remember { mutableStateOf<File?>(null) }
        var progressPage by remember { mutableStateOf<MeetingPage?>(null) }
        LaunchedEffect(inProgress, recordingTitles) {
            progressPage =
                inProgress?.let { withContext(Dispatchers.IO) { recordingPage(it, zone) } }
        }
        val showProgress =
            inProgress != null && inProgress != setAside && progressPage != null && !settingsOpen && !speakersOpen &&
                (state == RecordingState.Idle || isSheet(state))
        var lastSourceName by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(state) { lastSourceName = withContext(Dispatchers.IO) { lastSource.read()?.name } }
        val menuBar = menuBarState(state, processing, lastSourceName, progressPage, isBusy(state))
        val onMeeting = showProgress || showMeeting(state, settingsOpen || speakersOpen, page, reading)

        // The quick start with no last source opens the sheet, which needs the window.
        LaunchedEffect(state) {
            if (state is RecordingState.Setup || state is RecordingState.SetupNoSource) windowVisible = true
        }

        // A recording is closed before the app goes: its WAV headers are patched on close (B-14).
        fun quit() {
            scope.launch(Dispatchers.IO) {
                controller.stop()
                player.close()
                mcp.close()
                processor.close()
                store.close()
                withContext(Dispatchers.Main) { exitApplication() }
            }
        }

        ToonTheme(LOOK_TOKENS[look.theme], reduceMotion = look.reduceMotion) {
            MenuBarItem(
                state = menuBar,
                actions =
                    object : MenuBarActions {
                        override fun record() = actions.quickStart()

                        override fun stop() = actions.stop()

                        override fun openWindow() {
                            windowVisible = true
                        }

                        override fun quit() = quit()
                    },
                tooltip = if (running) "pisar — идёт запись" else "pisar",
            )
            ToonTitleBarColors {
                AppFrame(
                    // Closing the window while recording keeps the recording: it stays in the menu bar.
                    onCloseRequest = { if (running) windowVisible = false else quit() },
                    state = rememberWindowState(size = WindowLayout.Default),
                    visible = windowVisible,
                    title = "pisar",
                    // macOS's own 28 dp clips the kit's 48 dp buttons; the design's bar is 52 dp (RQ8).
                    style = TitleBarStyle.forHost().copy(height = 52.dp),
                    // The design lays the bar on the window's stage and writes no title in it (B-26); the
                    // window keeps "pisar" for the system.
                    showTitle = false,
                    background = { ToonStage(Modifier.matchParentSize()) },
                    // AppFrame lays its actions flush with the window's edge; the design (and the kit's
                    // ToonTitleBar the fixtures draw) ends them 20 dp before it.
                    actions = {
                        if (!firstRunOpen) RecordButton(state, actions, Modifier.padding(end = TITLE_ACTIONS_END))
                    },
                    onPreviewKeyEvent = { e ->
                        when (
                            windowShortcut(
                                e.key,
                                down = e.type == KeyEventType.KeyDown,
                                command = e.isMetaPressed || e.isCtrlPressed,
                                shift = e.isShiftPressed,
                            )
                        ) {
                            WindowShortcut.Find -> {
                                if (page != null) {
                                    findQuery = findQuery ?: ""
                                    scope.launch { findFocus.requestFocus() }
                                }
                                true
                            }

                            // The sidebar's search field, whose hint reads «⌘K» (B-73).
                            WindowShortcut.Search -> {
                                scope.launch { searchFocus.requestFocus() }
                                true
                            }

                            // The recording panel's «Остановить · ⌘⇧R» (B-73).
                            WindowShortcut.Stop -> {
                                val live = state is RecordingState.Recording || state is RecordingState.Silent
                                if (live) actions.stop()
                                live
                            }

                            null -> {
                                false
                            }
                        }
                    },
                ) {
                    // «Созвон закончен?» (B-76): the window is usually hidden while a call runs, so it comes
                    // forward to ask.
                    LaunchedEffect(callEnded) {
                        if (callEnded) {
                            windowVisible = true
                            bringForward(window)
                        }
                    }
                    LaunchedEffect(window) {
                        val min = WindowLayout.Minimum
                        window.minimumSize = Dimension(min.width.value.toInt(), min.height.value.toInt())
                    }
                    Box(Modifier.weight(1f)) {
                        if (firstRunOpen && onboarding != null) {
                            val first by onboarding.state.collectAsState()
                            OnboardingScreen(first, onboarding)
                            return@Box
                        }
                        WindowBody(
                            modifier = Modifier.fillMaxSize(),
                            panelSeed =
                                when {
                                    speakersOpen && people.isNotEmpty() -> SPEAKERS_PANEL

                                    settingsOpen -> SETTINGS_PANEL

                                    !settingsOpen && !speakersOpen && !reading &&
                                        (running || state == RecordingState.Stopping) -> RECORDING_PANEL

                                    onMeeting -> MEETING_PANEL

                                    else -> PLACEHOLDER_PANEL
                                },
                            sidebar = { width ->
                                LibrarySidebar(
                                    groups =
                                        listOfNotNull(pendingGroup(pending, processing, zone)) +
                                            libraryGroups(meetings, today(), zone),
                                    width = width,
                                    query = query,
                                    onQuery = { query = it },
                                    searchFocus = searchFocus,
                                    settingsOpen = settingsOpen,
                                    onNav = { id ->
                                        when (id) {
                                            NAV_SETTINGS -> {
                                                settingsOpen = !settingsOpen
                                                speakersOpen = false
                                            }

                                            NAV_SPEAKERS -> {
                                                speakersOpen = !speakersOpen
                                                settingsOpen = false
                                            }
                                        }
                                    },
                                    speakersOpen = speakersOpen,
                                    selected =
                                        when {
                                            settingsOpen || speakersOpen -> null
                                            running && !reading -> PINNED_RECORDING
                                            showProgress -> PENDING_PREFIX + inProgress.name
                                            else -> open
                                        },
                                    onSelect = { id ->
                                        if (id == PINNED_RECORDING) {
                                            reading = false
                                        } else if (id.startsWith(PENDING_PREFIX)) {
                                            // The recording being processed takes the meeting's place again.
                                            setAside = null
                                            reading = running
                                        } else {
                                            chosen = id
                                            reading = running
                                            setAside = inProgress
                                        }
                                        settingsOpen = false
                                        speakersOpen = false
                                    },
                                    recording = pinnedRecording(state),
                                    results = results,
                                )
                            },
                        ) {
                            Column {
                                // Models and downloads stay here until Settings_ModelDownloading (B-48).
                                if (processing !is ProcessingState.Working && processing !is ProcessingState.Failed) {
                                    ProcessingPanel(processing, processingActions)
                                }
                                if (speakersOpen) {
                                    SpeakersView(
                                        people,
                                        menuFor = personMenu,
                                        onMenu = { personMenu = it },
                                        onMerge = { from, into ->
                                            peopleDialog =
                                                PeopleDialog.Merge(from.name, into.name) {
                                                    scope.launch(Dispatchers.IO) {
                                                        store.mergeProfiles(
                                                            from.profileId ?: return@launch,
                                                            into.profileId ?: return@launch,
                                                        )
                                                        peopleEdits++
                                                    }
                                                    peopleDialog = null
                                                }
                                        },
                                        onDelete = { p ->
                                            peopleDialog =
                                                PeopleDialog.Delete(p.name) {
                                                    scope.launch(Dispatchers.IO) {
                                                        p.profileId?.let(store::deleteProfile)
                                                        peopleEdits++
                                                    }
                                                    peopleDialog = null
                                                }
                                        },
                                    )
                                } else if (settingsOpen) {
                                    SettingsScreen(
                                        mcpState,
                                        mcpActions,
                                        retentionDays = retentionDays,
                                        onRetention = { days ->
                                            retention.set(days)
                                            retentionDays = days
                                            scope.launch(Dispatchers.IO) { retention.apply(store) }
                                        },
                                        models = modelList,
                                        downloading =
                                            (processing as? ProcessingState.Downloading)?.let {
                                                downloadLine(
                                                    it.done,
                                                    it.total,
                                                )
                                            },
                                        storage = storageInfo,
                                        live = liveOn,
                                        onLive = {
                                            liveOn = it
                                            liveSetting.write(it)
                                        },
                                        look = look,
                                        onLook = {
                                            look = it
                                            scope.launch(Dispatchers.IO) { lookFile.write(it) }
                                        },
                                        permissions = permissions,
                                    )
                                } else if (showProgress) {
                                    val recording = inProgress
                                    MeetingView(
                                        progressPage!!,
                                        edit =
                                            MeetingEdit(
                                                onRetitle = { title ->
                                                    scope.launch(Dispatchers.IO) {
                                                        retitleProcessing(store, recording, title)
                                                        recordingTitles++
                                                        // Processing may have ended meanwhile: the list reads it again.
                                                        meetings = store.meetings()
                                                    }
                                                },
                                            ),
                                        progress =
                                            when (val p = processing) {
                                                is ProcessingState.Working -> {
                                                    stagesAt(p.stage, p.fraction)
                                                }

                                                is ProcessingState.Failed -> {
                                                    MeetingProgress.Failed(
                                                        p.reason,
                                                        processor::retry,
                                                    ) { openLog(p.recording) }
                                                }

                                                else -> {
                                                    null
                                                }
                                            },
                                    )
                                } else if (showMeeting(state, settingsOpen || speakersOpen, page, reading)) {
                                    val shown = page!!
                                    val id = open!!
                                    val mine = heard.meetingId == id
                                    MeetingView(
                                        shown,
                                        audio =
                                            MeetingAudio(
                                                playing = mine && heard.playing,
                                                seconds = if (mine) heard.seconds else 0.0,
                                                // Read again at play: the recording may have moved to Ogg Opus since the meeting opened (B-55).
                                                onPlay = { from ->
                                                    player.play(
                                                        id,
                                                        store.audio(id).map { it.file }.filter { it.isFile },
                                                        from,
                                                    )
                                                },
                                                onPause = player::pause,
                                                onSeek = { player.seek(id, it) },
                                                deleted = audioGone,
                                            ),
                                        edit =
                                            MeetingEdit(
                                                adding = adding,
                                                onAdding = { adding = it },
                                                suggestions =
                                                    known.filter { name ->
                                                        shown.people.none { it.name == name }
                                                    },
                                                onAdd = { name ->
                                                    scope.launch(Dispatchers.IO) {
                                                        store.addParticipant(id, name)
                                                        edits++
                                                    }
                                                },
                                                reassigning = reassigning,
                                                onReassigning = { reassigning = it },
                                                onRetitle = { title ->
                                                    scope.launch(Dispatchers.IO) {
                                                        store.retitle(id, title)
                                                        // The list and the open meeting read it again.
                                                        meetings = store.meetings()
                                                    }
                                                },
                                                onNameVoice = { voice ->
                                                    scope.launch(Dispatchers.IO) {
                                                        naming =
                                                            namingPage(
                                                                shown,
                                                                voice,
                                                                store.candidates(id, voice),
                                                                store.nearVoice,
                                                            )
                                                    }
                                                },
                                                onUndoAutoName = { voice ->
                                                    scope.launch(Dispatchers.IO) {
                                                        store.undoAutoName(id, voice)
                                                        edits++
                                                    }
                                                },
                                                onReassign = { turn, name ->
                                                    val from = shown.turns[turn].seconds
                                                    val until =
                                                        shown.turns.getOrNull(turn + 1)?.seconds ?: Double.MAX_VALUE
                                                    scope.launch(Dispatchers.IO) {
                                                        store.reassign(id, from, until, name)
                                                        edits++
                                                    }
                                                },
                                            ),
                                        find =
                                            findQuery?.let { q ->
                                                MeetingFind(
                                                    q,
                                                    findAt,
                                                    onQuery = { findQuery = it.ifEmpty { null }.also { findAt = 0 } },
                                                    onStep = { findAt += it },
                                                    focus = findFocus,
                                                )
                                            },
                                    )
                                } else {
                                    RecordingScreen(state, actions, levels = levels, sheet = false, live = liveText)
                                }
                            }
                        }
                        peopleDialog?.let { PeopleDialogView(it, onCancel = { peopleDialog = null }) }
                        if (callEnded && running) {
                            CallEndedDialog(onStop = actions::stop, onKeep = controller::keepRecording)
                        }
                        naming?.let { sheet ->
                            val id = open
                            // The voice's fragment plays on the meeting's own player (B-58): the sheet reads
                            // where it is while it is inside the fragment, and stops it when it closes.
                            val clip = sheet.clip
                            val inClip =
                                id != null && clip != null && heard.meetingId == id &&
                                    heard.seconds >= clip.from && heard.seconds <= clip.until
                            val clipAt = if (inClip) heard.seconds - clip.from else 0.0
                            val close = {
                                if (inClip && heard.playing) player.pause()
                                naming = null
                            }
                            NamingOver(
                                { w ->
                                    NamingSheet(
                                        sheet,
                                        w,
                                        onName = { name ->
                                            close()
                                            if (id != null) {
                                                scope.launch(Dispatchers.IO) {
                                                    store.nameSpeaker(id, sheet.voice.id, name)
                                                    edits++
                                                }
                                            }
                                        },
                                        onSkip = close,
                                        clipPlaying = inClip && heard.playing,
                                        clipAt = clipAt,
                                        onPlay = {
                                            if (id != null && clip != null) {
                                                // A paused fragment goes on where it stopped; a finished one starts again.
                                                val at = if (clipAt < clip.length - 0.25) clipAt else 0.0
                                                player.play(
                                                    id,
                                                    store.audio(id).map { it.file }.filter { it.isFile },
                                                    clip.from + at,
                                                    clip.until,
                                                )
                                            }
                                        },
                                        onPause = player::pause,
                                        onSeek = { at ->
                                            if (id != null &&
                                                clip != null
                                            ) {
                                                player.seek(id, clip.from + at)
                                            }
                                        },
                                    )
                                },
                                top = 0.dp,
                            )
                        }
                        if (isSheet(state)) {
                            NamingOver(
                                { w -> SetupSheet(state, actions, w, levels = levels, onSettings = ::openPrivacy) },
                                top = 0.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** How far before the window's edge the title bar's actions end: the design's 20 dp. */
private val TITLE_ACTIONS_END = 20.dp

/** The kit's themes in the order Settings offers them. */
private val LOOK_TOKENS = listOf(ToonThemes.InkGouacheLight, ToonThemes.InkGouacheNight, ToonThemes.BrightCel)

/**
 * The system's privacy pane a refused start needs: on macOS where screen and system audio recording is
 * allowed; on Windows the microphone's, the one permission capture asks for there (B-69).
 */
private fun openPrivacy() = openPrivacy(SystemAccess.SYSTEM_AUDIO)

/** The system's privacy pane of [permission] on macOS, `microphone` or `systemAudio`; Windows has one. */
private fun openPrivacy(permission: String) {
    val pane = if (permission == SystemAccess.MICROPHONE) "Privacy_Microphone" else "Privacy_ScreenCapture"
    runCatching {
        when (Host.current) {
            Host.Windows -> {
                ProcessBuilder("cmd", "/c", "start", "", "ms-settings:privacy-microphone").start()
            }

            Host.Mac -> {
                ProcessBuilder(
                    "open",
                    "x-apple.systempreferences:com.apple.preference.security?$pane",
                ).start()
            }
        }
    }.onFailure { System.err.println("pisar: cannot open the privacy settings: ${it.message}") }
}

/** The recording's own log, `events.jsonl`, in the system's viewer; its directory when there is none. */
private fun openLog(recording: File) {
    val log = recording.resolve("events.jsonl").takeIf { it.isFile } ?: recording
    runCatching { Desktop.getDesktop().open(log) }
        .onFailure { System.err.println("pisar: cannot open $log: ${it.message}") }
}

/**
 * The meeting stands in the content while the settings are closed and nothing records — under the
 * setup sheet too (B-53) — or something does and the owner went to read a meeting.
 */
private fun showMeeting(
    state: RecordingState,
    settingsOpen: Boolean,
    page: MeetingPage?,
    reading: Boolean,
): Boolean = page != null && !settingsOpen && (state == RecordingState.Idle || isSheet(state) || reading)

private fun isBusy(state: RecordingState): Boolean =
    state is RecordingState.Starting || state is RecordingState.Stopping ||
        state is RecordingState.Setup || state is RecordingState.SetupNoSource

/**
 * appframe's title bar takes its colours and title type from `MaterialTheme` only; this one is
 * built from toon-ui's tokens, so no Material look reaches the screen (research §1.4, consequence 6).
 */
@Composable
internal fun ToonTitleBarColors(content: @Composable () -> Unit) {
    val c = Toon.colors
    val scheme =
        lightColorScheme(
            // The bar draws no colour of its own over the frame's background; its glyphs take onSurfaceVariant.
            surfaceVariant = c.stage,
            onSurfaceVariant = c.text,
            surface = c.surface,
            onSurface = c.text,
            primary = c.primary,
            onPrimary = c.onPrimary,
        )
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(labelLarge = ToonTypeScale.Title.textStyle.copy(fontSize = 15.sp)),
        content = content,
    )
}

/**
 * The window in front of the call application. macOS brings a background application forward only when
 * it asks as an application; on Windows a background process may not take the foreground, so the window
 * is put on top for a moment instead.
 */
private fun bringForward(window: java.awt.Window) {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_REQUEST_FOREGROUND)) {
        Desktop.getDesktop().requestForeground(true)
    }
    (window as? java.awt.Frame)?.let {
        if (it.extendedState and java.awt.Frame.ICONIFIED !=
            0
        ) {
            it.extendedState = java.awt.Frame.NORMAL
        }
    }
    window.isAlwaysOnTop = true
    window.toFront()
    window.isAlwaysOnTop = false
    window.requestFocus()
}
