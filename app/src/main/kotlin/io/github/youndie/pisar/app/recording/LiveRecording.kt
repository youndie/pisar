package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.pipeline.Channel
import io.github.youndie.pisar.pipeline.LiveTranscription
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Whether the text is recognized during the call (B-78, research D18): a file in the data directory,
 * off when there is none. Read at each start, so a change applies from the next recording.
 */
class LiveSetting(
    private val file: File,
) {
    fun read(): Boolean = runCatching { file.readText().trim() == "on" }.getOrDefault(false)

    fun write(on: Boolean) {
        file.parentFile?.mkdirs()
        file.writeText(if (on) "on\n" else "off\n")
    }
}

/**
 * Starts the live layer beside each recording [delegate] starts, while [enabled] says so (B-78). [live]
 * makes the layer for a recording, or returns null when it cannot run — the model is not installed — and
 * the recording then goes on as it would without it.
 *
 * The recording is reported ended — by [RecordingHandle.stop] and by [RecordingHandle.ended] — only after
 * the layer has recognized what was left and released its model, so the processing that follows finds
 * every live piece on disk and never holds a second copy of the model.
 */
class LiveRecordingStarter(
    private val delegate: RecordingStarter,
    private val enabled: () -> Boolean,
    private val executor: Executor =
        Executors.newSingleThreadExecutor { Thread(it, "pisar-live-finish").apply { isDaemon = true } },
    private val live: (RecordingHandle) -> LiveTranscription?,
) : RecordingStarter {
    override fun start(
        source: String,
        title: String,
        microphone: String,
        participants: List<String>,
        onEvent: (ControlMessage) -> Unit,
        onLevel: (Levels) -> Unit,
    ): RecordingHandle {
        val handle = delegate.start(source, title, microphone, participants, onEvent, onLevel)
        if (!enabled()) return handle
        val layer = live(handle) ?: return handle
        layer.start()
        return LiveHandle(handle, layer, executor)
    }

    /** Where the layer of a recording in [handle]'s directory places a channel's first sample. */
    companion object {
        fun offset(handle: RecordingHandle): (Channel) -> Double? =
            { channel -> if (channel == Channel.Call) 0.0 else handle.microphoneOffset() }
    }
}

private class LiveHandle(
    private val inner: RecordingHandle,
    private val layer: LiveTranscription,
    executor: Executor,
) : RecordingHandle by inner {
    private var finished = false

    override val ended: CompletableFuture<RecordingEnd> =
        inner.ended.thenApplyAsync({ end -> end.also { finish() } }, executor)

    override fun stop(): RecordingEnd {
        val end = inner.stop()
        finish()
        return end
    }

    @Synchronized
    private fun finish() {
        if (finished) return
        finished = true
        if (!layer.finish()) {
            System.err.println("pisar: the live transcript of ${inner.directory.name} stopped early: ${layer.failed}")
        }
    }
}
