package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage

/**
 * The first run's sound check (B-49): both channels captured as a recording captures them, measured and
 * dropped — nothing is written. Runs until the returned handle is closed.
 */
fun interface CaptureProbe {
    /**
     * [onNames] gets the microphone's name and what plays now, once; [onLevels] each channel's peak a few
     * times a second. [CompanionException] when the capture cannot start.
     */
    fun start(
        onNames: (microphone: String, source: String) -> Unit,
        onLevels: (Levels) -> Unit,
    ): AutoCloseable
}

/** [CaptureProbe] on a companion of its own: `start` with all the system's sound, its frames only measured. */
class CompanionCaptureProbe(
    private val launch: () -> CompanionProcess,
    private val microphones: Microphones,
    private val sources: SourceLister,
) : CaptureProbe {
    override fun start(
        onNames: (microphone: String, source: String) -> Unit,
        onLevels: (Levels) -> Unit,
    ): AutoCloseable {
        val inputs = runCatching { microphones.inputs() }.getOrDefault(emptyList())
        val playing = runCatching { sources.list() }.getOrDefault(emptyList()).firstOrNull { it.id != SystemSource.id }
        onNames(
            inputs.firstOrNull { it.isDefault }?.name ?: "по умолчанию",
            playing?.let { "сейчас: ${it.name}" } ?: "",
        )
        val meters = mapOf(AudioFrame.Channel.Call to LevelMeter(), AudioFrame.Channel.Microphone to LevelMeter())
        val process = launch()
        val client =
            CompanionClient(
                process.stdout,
                process.stdin,
                onAudio = { frame ->
                    val level = meters.getValue(frame.channel).update(peak(frame.samples), frame.hostTimeNanos)
                    if (level != null) {
                        onLevels(
                            if (frame.channel ==
                                AudioFrame.Channel.Call
                            ) {
                                Levels(call = level)
                            } else {
                                Levels(microphone = level)
                            },
                        )
                    }
                },
                onEvent = {},
                onClosed = {},
            )
        try {
            client.handshake()
            client.request { ControlMessage.start(it, SystemSource.id) }
        } catch (e: CompanionException) {
            client.close()
            process.destroy()
            throw e
        }
        return AutoCloseable {
            // Closing stdin ends the capture; the reader is joined, so no level arrives after this.
            client.close()
            process.destroy()
        }
    }
}
