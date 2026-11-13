package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage

/**
 * The setup sheet's microphone (B-35): the inputs to choose from, and a chosen one's level before
 * anything is recorded. The companion's `listInputs` and `monitor` (protocol 0.2), or a fake in tests.
 */
interface Microphones {
    /** Blocks on the companion; [CompanionException] when it cannot be asked. */
    fun inputs(): List<ControlMessage.Input>

    /**
     * Starts reporting [microphone]'s level — `default` or a device UID — to [onLevel], a few times a
     * second, until the returned monitor is closed; after [AutoCloseable.close] returns, [onLevel] is
     * not called again. [CompanionException] when it cannot start.
     */
    fun monitor(
        microphone: String,
        onLevel: (Float) -> Unit,
    ): AutoCloseable

    /** No inputs and no monitor: the sheet offers the default microphone alone, with no level. */
    object None : Microphones {
        override fun inputs(): List<ControlMessage.Input> = emptyList()

        override fun monitor(
            microphone: String,
            onLevel: (Float) -> Unit,
        ): AutoCloseable = AutoCloseable {}
    }
}

/**
 * [Microphones] from companions of their own, like the sources: one launched for the list and closed,
 * one per monitor, closed with it. A recording starts another companion, so the sheet's monitor is
 * closed before it — two processes would otherwise hold the same microphone.
 */
class CompanionMicrophones(
    private val launch: () -> CompanionProcess,
) : Microphones {
    override fun inputs(): List<ControlMessage.Input> {
        val process = launch()
        val client = CompanionClient(process.stdout, process.stdin, onAudio = {}, onEvent = {}, onClosed = {})
        try {
            client.handshake()
            return client.request { ControlMessage.listInputs(it) }.inputs.orEmpty()
        } finally {
            client.close()
            process.destroy()
        }
    }

    override fun monitor(
        microphone: String,
        onLevel: (Float) -> Unit,
    ): AutoCloseable {
        val process = launch()
        val client =
            CompanionClient(
                process.stdout,
                process.stdin,
                onAudio = {},
                onEvent = { message ->
                    if (message.type == "level" && message.channel == "microphone") message.peak?.let(onLevel)
                },
                onClosed = {},
            )
        try {
            client.handshake()
            client.request { ControlMessage.monitor(it, microphone) }
        } catch (e: CompanionException) {
            client.close()
            process.destroy()
            throw e
        }
        return AutoCloseable {
            // Closing stdin stops the monitor; the reader is joined, so no level arrives after this.
            client.close()
            process.destroy()
        }
    }
}
