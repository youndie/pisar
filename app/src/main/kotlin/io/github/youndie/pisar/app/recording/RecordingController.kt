package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * The recording phase of the `Recording` screen (screen-recording, section 1): what the panel shows
 * while a call is being captured. The setup sheet's states come with the screen (B-16).
 */
sealed interface RecordingState {
    data object Idle : RecordingState

    data class Starting(
        val source: String,
    ) : RecordingState

    /** `Recording_StartFailed`: the reason in one line, and a way to the permission settings. */
    data class StartFailed(
        val code: String,
        val message: String,
    ) : RecordingState

    data class Recording(
        val source: String,
        val directory: File,
    ) : RecordingState

    /** `Recording_Silent`: the call has been flat for 10 s; leads to the permission check. */
    data class Silent(
        val source: String,
        val directory: File,
    ) : RecordingState

    data object Stopping : RecordingState

    /** Over: [outcome] says whether a meeting was stored and why it ended. */
    data class Ended(
        val outcome: RecordingEnd,
    ) : RecordingState
}

/** The design's named events this phase fires (the design brief's event table); FX and sound hang on them. */
enum class AppEvent(
    val wire: String,
) {
    RecordStart("recordStart"),
    RecordStop("recordStop"),
    CaptureSilent("captureSilent"),
}

/**
 * Drives one recording at a time through [RecordingState] and fires [AppEvent]s. [start] and [stop]
 * block on the companion and belong off the UI thread; the state is read from [state].
 *
 * The lock is never held while the recorder stops: a companion dying in that moment calls back from its
 * reader thread, and a held lock would make that callback wait for a stop that waits for the reader.
 */
class RecordingController(
    private val starter: RecordingStarter,
    private val onEvent: (AppEvent) -> Unit = {},
) {
    private val mutable = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = mutable.asStateFlow()
    private val lock = Any()
    private var handle: RecordingHandle? = null

    fun start(
        source: String,
        title: String,
        microphone: String = "default",
    ) {
        synchronized(lock) {
            val now = mutable.value
            if (now !is RecordingState.Idle && now !is RecordingState.StartFailed &&
                now !is RecordingState.Ended
            ) {
                return
            }
            mutable.value = RecordingState.Starting(source)
        }
        val started =
            try {
                starter.start(source, title, microphone, ::companionEvent)
            } catch (e: CompanionException) {
                synchronized(lock) { mutable.value = RecordingState.StartFailed(e.code, e.message ?: e.code) }
                return
            }
        synchronized(lock) {
            handle = started
            mutable.value = RecordingState.Recording(source, started.directory)
        }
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
    }

    private fun companionEvent(message: ControlMessage) {
        if (message.channel != "call") return
        var silent = false
        synchronized(lock) {
            when (val now = mutable.value) {
                is RecordingState.Recording -> {
                    if (message.type == "silent") {
                        mutable.value = RecordingState.Silent(now.source, now.directory)
                        silent = true
                    }
                }

                is RecordingState.Silent -> {
                    if (message.type == "sound") mutable.value = RecordingState.Recording(now.source, now.directory)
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
    }
}
