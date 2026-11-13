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

    /** `Recording_Setup`: the sheet over the window, prefilled; Enter records [selected]. */
    data class Setup(
        val sources: List<ControlMessage.Source>,
        val selected: ControlMessage.Source,
        val title: String,
        val participants: List<String> = emptyList(),
    ) : RecordingState

    /** `Recording_SetupNoSource`: no application is playing sound; all system sound is still offered. */
    data class SetupNoSource(
        val title: String,
        val participants: List<String> = emptyList(),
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
 * [AppEvent]s. [openSetup], [confirm], [quickStart], [start] and [stop] block on the companion and
 * belong off the UI thread; the rest only move the state. The state is read from [state].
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
) {
    private val mutable = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = mutable.asStateFlow()
    private val lock = Any()
    private var handle: RecordingHandle? = null
    private var listing = false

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
        val last = lastSource.read()
        val title = defaultTitle(now())
        synchronized(lock) {
            listing = false
            if (!isClosed(mutable.value)) return
            mutable.value = sheet(listed, last, title)
        }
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

    fun retitle(title: String) {
        synchronized(lock) {
            mutable.value =
                when (val now = mutable.value) {
                    is RecordingState.Setup -> now.copy(title = title)
                    is RecordingState.SetupNoSource -> now.copy(title = title)
                    else -> return
                }
        }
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
        synchronized(lock) {
            mutable.value =
                when (val now = mutable.value) {
                    is RecordingState.Setup -> now.copy(participants = parsed)
                    is RecordingState.SetupNoSource -> now.copy(participants = parsed)
                    else -> return
                }
        }
    }

    /** Closes the sheet without recording. */
    fun cancel() {
        synchronized(lock) {
            val now = mutable.value
            if (now is RecordingState.Setup || now is RecordingState.SetupNoSource) mutable.value = RecordingState.Idle
        }
    }

    /** Leaves `StartFailed` or a finished recording for the empty screen. */
    fun dismiss() {
        synchronized(lock) {
            val now = mutable.value
            if (now is RecordingState.StartFailed || now is RecordingState.Ended) mutable.value = RecordingState.Idle
        }
    }

    /** Enter on the sheet: records the chosen source under the sheet's title. */
    fun confirm() {
        val (source, title, participants) =
            synchronized(lock) {
                when (val now = mutable.value) {
                    is RecordingState.Setup -> Triple(now.selected, now.title, now.participants)
                    is RecordingState.SetupNoSource -> Triple(SystemSource, now.title, now.participants)
                    else -> return
                }
            }
        start(source, title, participants = participants)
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
        val started =
            try {
                starter.start(source.id, title, microphone, participants, ::companionEvent)
            } catch (e: CompanionException) {
                synchronized(lock) { mutable.value = RecordingState.StartFailed(e.code, e.message ?: e.code) }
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

    fun stop() {
        val stopping =
            synchronized(lock) {
                val h = handle ?: return
                handle = null
                mutable.value = RecordingState.Stopping
                h
            }
        val end = stopping.stop()
        synchronized(lock) { mutable.value = RecordingState.Ended(end) }
        onEvent(AppEvent.RecordStop)
        onEnded(end)
    }

    private fun sheet(
        listed: List<ControlMessage.Source>,
        last: ControlMessage.Source?,
        title: String,
    ): RecordingState {
        val apps = listed.filter { it.id != SystemSource.id }
        if (apps.isEmpty()) return RecordingState.SetupNoSource(title)
        val selected = apps.firstOrNull { it.id == last?.id } ?: apps.first()
        val all = if (listed.any { it.id == SystemSource.id }) listed else listOf(SystemSource) + listed
        return RecordingState.Setup(all, selected, title)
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
        onEvent(AppEvent.RecordStop)
        onEnded(end)
    }

    private fun isClosed(state: RecordingState): Boolean =
        state is RecordingState.Idle || state is RecordingState.StartFailed || state is RecordingState.Ended
}
