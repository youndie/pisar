package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.ProtocolVersion
import io.github.youndie.pisar.app.companion.WireException
import io.github.youndie.pisar.app.companion.WireFrame
import io.github.youndie.pisar.app.companion.WireReader
import io.github.youndie.pisar.app.companion.encoded
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class CompanionException(
    val code: String,
    message: String,
) : Exception(message)

/**
 * The app's side of a conversation with one companion process (endpoint-companion-protocol): requests
 * matched to answers by `id`, audio and events handed on as they come. One reader thread owns the
 * companion's stdout; [onAudio], [onEvent] and [onClosed] run on it.
 */
class CompanionClient(
    private val fromCompanion: InputStream,
    private val toCompanion: OutputStream,
    private val onAudio: (AudioFrame) -> Unit,
    private val onEvent: (ControlMessage) -> Unit,
    private val onClosed: (reason: String) -> Unit,
) : AutoCloseable {
    private val pending = ConcurrentHashMap<Int, CompletableFuture<ControlMessage>>()
    private val hello = CompletableFuture<ControlMessage>()
    private val ids = AtomicInteger(0)

    @Volatile private var closedReason: String? = null

    private val reader = thread(name = "companion-reader", isDaemon = true) { readLoop() }

    /** Exchanges `hello`; the companion's version, or [CompanionException] if the majors differ. */
    fun handshake(timeoutMs: Long = 5_000): ProtocolVersion {
        send(ControlMessage.hello())
        val answer = await(hello, timeoutMs)
        val theirs =
            answer.protocol?.let(ProtocolVersion::parse)
                ?: throw CompanionException("bad_hello", "the companion's hello names no version")
        if (!ProtocolVersion.CURRENT.isCompatibleWith(theirs)) {
            throw CompanionException("version", "the companion speaks $theirs, the app ${ProtocolVersion.CURRENT}")
        }
        return theirs
    }

    /** Sends a request built with a fresh `id` and waits for the answer carrying it. */
    fun request(
        timeoutMs: Long = 10_000,
        build: (id: Int) -> ControlMessage,
    ): ControlMessage {
        val id = ids.incrementAndGet()
        val answer = CompletableFuture<ControlMessage>()
        pending[id] = answer
        send(build(id))
        val message = await(answer, timeoutMs)
        if (message.type ==
            "error"
        ) {
            throw CompanionException(message.code ?: "error", message.message ?: "the companion refused")
        }
        return message
    }

    @Synchronized
    private fun send(message: ControlMessage) {
        closedReason?.let { throw CompanionException("closed", "the companion is gone: $it") }
        toCompanion.write(WireFrame.Control(message).encoded())
        toCompanion.flush()
    }

    private fun await(
        future: CompletableFuture<ControlMessage>,
        timeoutMs: Long,
    ): ControlMessage =
        try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            throw CompanionException("timeout", "the companion did not answer in $timeoutMs ms")
        } catch (e: ExecutionException) {
            throw e.cause as? CompanionException ?: CompanionException("failed", e.cause?.message ?: "failed")
        }

    private fun readLoop() {
        val wire = WireReader()
        val buffer = ByteArray(64 * 1024)
        val reason =
            try {
                while (true) {
                    val n = fromCompanion.read(buffer)
                    if (n < 0) break
                    wire.feed(buffer.copyOf(n)).forEach(::dispatch)
                }
                "companion_exited"
            } catch (e: WireException) {
                "broken_stream: ${e.message}"
            } catch (e: java.io.IOException) {
                "companion_exited"
            }
        closedReason = reason
        val failure = CompanionException("closed", "the companion is gone: $reason")
        hello.completeExceptionally(failure)
        pending.values.forEach { it.completeExceptionally(failure) }
        onClosed(reason)
    }

    private fun dispatch(frame: WireFrame) {
        when (frame) {
            is WireFrame.Audio -> {
                onAudio(frame.frame)
            }

            is WireFrame.Control -> {
                val message = frame.message
                val id = message.id
                when {
                    message.type == "hello" -> hello.complete(message)
                    id != null && pending.containsKey(id) -> pending.remove(id)?.complete(message)
                    else -> onEvent(message)
                }
            }
        }
    }

    /** Closes the companion's stdin: the companion stops any capture and exits. */
    override fun close() {
        try {
            toCompanion.close()
        } catch (e: java.io.IOException) {
            // The pipe is already gone with the companion; the reader reports that as the close reason.
            if (closedReason == null) throw e
        }
        reader.join(5_000)
    }
}
