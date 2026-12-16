package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.ControlMessage.Grants

/**
 * What the system lets the app record (B-49): the microphone and the system's audio, as the companion's
 * `checkPermissions` and `requestPermission` report them (protocol 0.4), or a fake in tests.
 */
interface SystemAccess {
    /** Blocks on the companion; null when it has no permissions to report (a 0.3 companion). */
    fun status(): Grants?

    /**
     * Asks the system for [permission], `microphone` or `systemAudio`: its prompt when it has not been
     * decided. Blocks until the person has answered, so it runs off the UI thread; the answer is the
     * status of both then. Null as for [status].
     */
    fun request(permission: String): Grants?

    companion object {
        const val MICROPHONE = "microphone"
        const val SYSTEM_AUDIO = "systemAudio"
    }
}

/** [SystemAccess] from a companion of its own per question, launched and closed like the sources'. */
class CompanionSystemAccess(
    private val launch: () -> CompanionProcess,
    /** How long a request waits for the person to answer the system's prompt. */
    private val answerTimeoutMs: Long = 10 * 60_000L,
) : SystemAccess {
    override fun status(): Grants? = ask(10_000) { ControlMessage.checkPermissions(it) }

    override fun request(permission: String): Grants? =
        ask(answerTimeoutMs) {
            ControlMessage.requestPermission(it, permission)
        }

    private fun ask(
        timeoutMs: Long,
        build: (Int) -> ControlMessage,
    ): Grants? {
        val process = launch()
        val client = CompanionClient(process.stdout, process.stdin, onAudio = {}, onEvent = {}, onClosed = {})
        try {
            client.handshake()
            return client.request(timeoutMs, build).grants
        } catch (e: CompanionException) {
            if (e.code == "unknown_type") return null
            throw e
        } finally {
            client.close()
            process.destroy()
        }
    }
}
