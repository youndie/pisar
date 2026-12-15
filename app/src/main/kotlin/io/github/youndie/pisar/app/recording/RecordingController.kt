package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime

/**
 * The `Recording` screen's states (screen-recording, section 1), named as the design names them:
 * `Recording_<State>`. [Idle] and [Ended] are not the screen's: nothing is being set up or recorded,
 * and a finished recording hands over to `Meeting_Processing`, which is not built yet.
 */
sealed interface RecordingState {
    data object Idle : RecordingState

    /**
     * `Recording_Setup`: the sheet over the window, prefilled; Enter records [selected] with [microphone],
     * `default` or one of [inputs] by its device UID.
     */
    data class Setup(
        val sources: List<ControlMessage.Source>,
        val selected: ControlMessage.Source,
        val title: String,
        val participants: List<String> = emptyList(),
        val inputs: List<ControlMessage.Input> = emptyList(),
        val microphone: String = DEFAULT_MICROPHONE,
    ) : RecordingState

    /** `Recording_SetupNoSource`: no application is playing sound; all system sound is still offered. */
    data class SetupNoSource(
        val title: String,
        val participants: List<String> = emptyList(),
        val inputs: List<ControlMessage.Input> = emptyList(),
        val microphone: String = DEFAULT_MICROPHONE,
    ) : RecordingState

    /** `Recording_Starting`: the companion has been asked and has not answered yet. */
    data class Starting(
        val source: ControlMessage.Source,
    ) : RecordingState

    /** `Recording_StartFailed`: the reason in one line, and a way to the permission settings. */
    data class StartFailed(
        val code: String,
        val message: String,
    ) : RecordingState

    /** `Recording_Recording`: the panel of a running recording. */
    data class Recording(
        val capture: Capture,
    ) : RecordingState

    /** `Recording_Silent`: the call has been flat for 10 s; leads to the permission check. */
    data class Silent(
        val capture: Capture,
    ) : RecordingState

    /** `Recording_Stopping`: the companion has been told to stop and the files are being closed. */
    data object Stopping : RecordingState

    /** Over: [outcome] says whether a meeting was stored and why it ended. */
    data class Ended(
        val outcome: RecordingEnd,
    ) : RecordingState
}

/**
 * What the panel shows of a running recording; [startedAtNanos] is on [System.nanoTime]'s clock.
 * [participants] are the expected others; the owner is the microphone channel and is not listed.
 */
data class Capture(
    val source: ControlMessage.Source,
    val title: String,
    val directory: File,
    val startedAtNanos: Long,
    val participants: List<String> = emptyList(),
)

/** The system's default input: what `start` and `monitor` take when no device is chosen. */
const val DEFAULT_MICROPHONE = "default"

/** The design's named events this screen fires (the design brief's event table); FX and sound hang on them. */
enum class AppEvent(
    val wire: String,
) {
    RecordStart("recordStart"),
    RecordStop("recordStop"),
    CaptureSilent("captureSilent"),
}

/**
 * Drives the `Recording` screen through [RecordingState], one recording at a time, and fires
 * [AppEvent]s. [openSetup], [chooseMicrophone], [cancel], [confirm], [quickStart], [start] and [stop]
 * block on a companion and belong off the UI thread; the rest only move the state, or rewrite a running
 * recording's `meta.json`. The state is read from [state], the levels from [levels]: the sheet's
 * microphone from a monitor of its own, both channels from a running recording's frames (B-35).
 *
 * The lock is never held while the companion is asked anything: a companion dying in that moment
 * calls back from its reader thread, and a held lock would make that callback wait for a call that
 * waits for the reader.
 */
class RecordingController(
    private val starter: RecordingStarter,
    private val sources: SourceLister = SourceLister { listOf(SystemSource) },
    private val lastSource: LastSource = LastSource.None,
    private val onEvent: (AppEvent) -> Unit = {},
    private val now: () -> ZonedDateTime = ZonedDateTime::now,
    private val nanos: () -> Long = System::nanoTime,
    /** Told how each recording ended, once, whichever way: what hands a stored one to processing (B-36). */
    private val onEnded: (RecordingEnd) -> Unit = {},
    /** The sheet's inputs and its microphone's level (B-35). */
    private val microphones: Microphones = Microphones.None,
) {
    private val mutable = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = mutable.asStateFlow()
    private val mutableLevels = MutableStateFlow(Levels.None)
    val levels: StateFlow<Levels> = mutableLevels.asStateFlow()
    private val mutableCallEnded = MutableStateFlow(false)

    /**
     * True while the window should ask «Созвон закончен?» (B-76): during this recording every other process
     * that held a microphone let go of it (`micReleased`), and none has taken it again (`micTaken`).
     */
    val callEnded: StateFlow<Boolean> = mutableCallEnded.asStateFlow()
    private val lock = Any()
    private var handle: RecordingHandle? = null
    private var listing = false

    /** The sheet's microphone monitor; closed outside [lock], since closing joins its reader thread. */
    private var monitor: AutoCloseable? = null

    /**
     * Opens the setup sheet: asks for the sources, then `Setup` with an application preselected — the
     * last one recorded if it is playing, else the first — or `SetupNoSource` when none is. A list that
     * cannot be had is `StartFailed`: the recording it was for could not start either.
     */
    fun openSetup() {
        synchronized(lock) {
            if (!isClosed(mutable.value) || listing) return
            listing = true
        }
        val listed =
            try {
                sources.list()
            } catch (e: CompanionException) {
                synchronized(lock) {
                    listing = false
                    if (isClosed(mutable.value)) mutable.value = RecordingState.StartFailed(e.code, e.message ?: e.code)
                }
                return
            }
        val inputs =
            try {
                microphones.inputs()
            } catch (e: CompanionException) {
                // The recording can still take the default microphone; the sheet offers it alone.
                System.err.println("pisar: the inputs were not listed: ${e.message}")
                emptyList()
            }
        val last = lastSource.read()
        val title = defaultTitle(now())
        synchronized(lock) {
            listing = false
            if (!isClosed(mutable.value)) return
            mutable.value = sheet(listed, last, title, inputs)
        }
        listen(DEFAULT_MICROPHONE)
    }

    /**
     * Picks the sheet's microphone, `default` or an input's UID, and moves the level to it. One the sheet
     * does not list is ignored.
     */
    fun chooseMicrophone(microphone: String) {
        synchronized(lock) {
            val now = mutable.value
            val inputs =
                when (now) {
                    is RecordingState.Setup -> now.inputs
                    is RecordingState.SetupNoSource -> now.inputs
                    else -> return
                }
            if (!offers(inputs, microphone)) return
            mutable.value =
                when (now) {
                    is RecordingState.Setup -> now.copy(microphone = microphone)
                    is RecordingState.SetupNoSource -> now.copy(microphone = microphone)
                }
        }
        listen(microphone)
    }

    /** Picks another source on the sheet; one the sheet does not list is ignored. */
    fun choose(source: String) {
        synchronized(lock) {
            val now = mutable.value
            if (now !is RecordingState.Setup) return
            val chosen = now.sources.firstOrNull { it.id == source } ?: return
            mutable.value = now.copy(selected = chosen)
        }
    }

    /** The title, on the sheet or in the panel of a running recording, where it goes into `meta.json` at once. */
    fun retitle(title: String) {
        val running =
            synchronized(lock) {
                when (val now = mutable.value) {
                    is RecordingState.Setup -> mutable.value = now.copy(title = title)
                    is RecordingState.SetupNoSource -> mutable.value = now.copy(title = title)
                    is RecordingState.Recording -> mutable.value = now.copy(capture = now.capture.copy(title = title))
                    is RecordingState.Silent -> mutable.value = now.copy(capture = now.capture.copy(title = title))
                    else -> return
                }
                running()
            }
        running?.let { (h, capture) -> h.describe(capture.title, capture.participants) }
    }

    /**
     * The expected participants as typed on the sheet, names separated by commas. A hint for matching
     * voices later (B-18), so a blank or repeated name is dropped, not refused.
     */
    fun expect(names: String) {
        val parsed =
            names
                .split(',', ';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        val running =
            synchronized(lock) {
                when (val now = mutable.value) {
                    is RecordingState.Setup -> {
                        mutable.value = now.copy(participants = parsed)
                    }

                    is RecordingState.SetupNoSource -> {
                        mutable.value = now.copy(participants = parsed)
                    }

                    is RecordingState.Recording -> {
                        mutable.value =
                            now.copy(capture = now.capture.copy(participants = parsed))
                    }

                    is RecordingState.Silent -> {
                        mutable.value =
                            now.copy(capture = now.capture.copy(participants = parsed))
                    }

                    else -> {
                        return
                    }
                }
                running()
            }
        running?.let { (h, capture) -> h.describe(capture.title, capture.participants) }
    }

    /** Closes the sheet without recording, and its microphone monitor with it. */
    fun cancel() {
        synchronized(lock) {
            val now = mutable.value
            if (now is RecordingState.Setup || now is RecordingState.SetupNoSource) mutable.value = RecordingState.Idle
        }
        quiet()
    }

    /** Leaves `StartFailed` or a finished recording for the empty screen. */
    fun dismiss() {
        synchronized(lock) {
            val now = mutable.value
            if (now is RecordingState.StartFailed || now is RecordingState.Ended) mutable.value = RecordingState.Idle
        }
    }

    /** Enter on the sheet: records the chosen source and microphone under the sheet's title. */
    fun confirm() {
        val sheet =
            synchronized(lock) {
                when (val now = mutable.value) {
                    is RecordingState.Setup -> Sheet(now.selected, now.title, now.participants, now.microphone)
                    is RecordingState.SetupNoSource -> Sheet(SystemSource, now.title, now.participants, now.microphone)
                    else -> return
                }
            }
        start(sheet.source, sheet.title, sheet.microphone, sheet.participants)
    }

    /**
     * The menu bar's quick start: the last source, the default title, no sheet. With no recording
     * before it there is no last source to take, and the sheet opens instead.
     */
    fun quickStart() {
        val last = lastSource.read() ?: return openSetup()
        start(last, defaultTitle(now()))
    }

    fun start(
        source: ControlMessage.Source,
        title: String,
        microphone: String = "default",
        participants: List<String> = emptyList(),
    ) {
        synchronized(lock) {
            val now = mutable.value
            if (!isClosed(now) && now !is RecordingState.Setup && now !is RecordingState.SetupNoSource) return
            mutable.value = RecordingState.Starting(source)
        }
        // The sheet's monitor, if one runs, holds the microphone the recording is about to open.
        quiet()
        val started =
            try {
                starter.start(source.id, title, microphone, participants, ::companionEvent) { mutableLevels.value = it }
            } catch (e: CompanionException) {
                synchronized(lock) { mutable.value = RecordingState.StartFailed(e.code, e.message ?: e.code) }
                mutableLevels.value = Levels.None
                return
            }
        synchronized(lock) {
            handle = started
            mutable.value = RecordingState.Recording(Capture(source, title, started.directory, nanos(), participants))
        }
        keepAsLast(source)
        onEvent(AppEvent.RecordStart)
        started.ended.thenAccept { end -> endedByItself(started, end) }
    }

    /** «Отмена» on «Созвон закончен?»: the recording goes on, and a later `micReleased` asks again. */
    fun keepRecording() {
        mutableCallEnded.value = false
    }

    fun stop() {
        val stopping =
            synchronized(lock) {
                val h = handle ?: return
                handle = null
                mutable.value = RecordingState.Stopping
                h
            }
        mutableCallEnded.value = false
        val end = stopping.stop()
        synchronized(lock) { mutable.value = RecordingState.Ended(end) }
        mutableLevels.value = Levels.None
        onEvent(AppEvent.RecordStop)
        onEnded(end)
    }

    private fun sheet(
        listed: List<ControlMessage.Source>,
        last: ControlMessage.Source?,
        title: String,
        inputs: List<ControlMessage.Input>,
    ): RecordingState {
        val apps = listed.filter { it.id != SystemSource.id }
        if (apps.isEmpty()) return RecordingState.SetupNoSource(title, inputs = inputs)
        val all = if (listed.any { it.id == SystemSource.id }) listed else listOf(SystemSource) + listed
        // All system sound unless the last recording chose otherwise: a tap on one app is silent when the
        // app plays from a helper (a browser's call, research §1.1 consequence 3), and the first real call
        // through Chrome's helper came back empty (2026-11-14). The global tap is what other tools default to.
        val selected = all.firstOrNull { it.id == last?.id } ?: all.first { it.id == SystemSource.id }
        return RecordingState.Setup(all, selected, title, inputs = inputs)
    }

    private fun offers(
        inputs: List<ControlMessage.Input>,
        microphone: String,
    ) = microphone == DEFAULT_MICROPHONE || inputs.any { it.id == microphone }

    /** The running recording's handle and what its panel says now; called under [lock]. */
    private fun running(): Pair<RecordingHandle, Capture>? {
        val h = handle ?: return null
        return when (val now = mutable.value) {
            is RecordingState.Recording -> h to now.capture
            is RecordingState.Silent -> h to now.capture
            else -> null
        }
    }

    /**
     * Moves the sheet's level to [microphone]: the old monitor closed, a new one started. A monitor that
     * cannot start leaves the sheet without a level; the recording can still start.
     */
    private fun listen(microphone: String) {
        quiet()
        val started =
            try {
                microphones.monitor(microphone) { peak -> mutableLevels.value = Levels(microphone = peak) }
            } catch (e: CompanionException) {
                System.err.println("pisar: the microphone's level is not shown: ${e.message}")
                return
            }
        val stale =
            synchronized(lock) {
                val now = mutable.value
                val still = now is RecordingState.Setup || now is RecordingState.SetupNoSource
                if (still && monitor == null) {
                    monitor = started
                    null
                } else {
                    started // the sheet closed, or another monitor won, while this one started
                }
            }
        stale?.close()
    }

    /** Closes the sheet's monitor, if one runs, and empties the level it drove. */
    private fun quiet() {
        val running =
            synchronized(lock) {
                val m = monitor
                monitor = null
                m
            } ?: return
        running.close()
        mutableLevels.value = Levels.None
    }

    private fun keepAsLast(source: ControlMessage.Source) {
        try {
            lastSource.write(source)
        } catch (e: IOException) {
            // The recording runs either way; the next quick start opens the sheet instead.
            System.err.println("pisar: the last source was not remembered: ${e.message}")
        }
    }

    private fun companionEvent(message: ControlMessage) {
        when (message.type) {
            "micReleased" -> synchronized(lock) { if (running() != null) mutableCallEnded.value = true }
            "micTaken" -> mutableCallEnded.value = false
        }
        if (message.channel != "call") return
        var silent = false
        synchronized(lock) {
            when (val now = mutable.value) {
                is RecordingState.Recording -> {
                    if (message.type == "silent") {
                        mutable.value = RecordingState.Silent(now.capture)
                        silent = true
                    }
                }

                is RecordingState.Silent -> {
                    if (message.type == "sound") mutable.value = RecordingState.Recording(now.capture)
                }

                else -> {
                    Unit
                }
            }
        }
        if (silent) onEvent(AppEvent.CaptureSilent)
    }

    /** The recording ended without [stop]: the companion died, or the stream broke. */
    private fun endedByItself(
        which: RecordingHandle,
        end: RecordingEnd,
    ) {
        synchronized(lock) {
            if (handle !== which) return
            handle = null
            mutable.value = RecordingState.Ended(end)
        }
        mutableCallEnded.value = false
        mutableLevels.value = Levels.None
        onEvent(AppEvent.RecordStop)
        onEnded(end)
    }

    private fun isClosed(state: RecordingState): Boolean =
        state is RecordingState.Idle || state is RecordingState.StartFailed || state is RecordingState.Ended
}

/** What the sheet hands to [RecordingController.start]. */
private data class Sheet(
    val source: ControlMessage.Source,
    val title: String,
    val participants: List<String>,
    val microphone: String,
)
