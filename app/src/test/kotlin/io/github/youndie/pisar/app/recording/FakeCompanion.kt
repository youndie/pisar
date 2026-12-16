package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.ProtocolVersion
import io.github.youndie.pisar.app.companion.WireFrame
import io.github.youndie.pisar.app.companion.WireReader
import io.github.youndie.pisar.app.companion.encoded
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.concurrent.thread

/**
 * A companion in a thread, speaking the protocol over pipes: on `start` it answers `started` and
 * sends [frames]; on `stop`, `stopped`. [dieAfterFrames] makes it close its stdout instead, as a crash.
 */
internal class FakeCompanion(
    private val frames: List<AudioFrame>,
    private val version: ProtocolVersion = ProtocolVersion.CURRENT,
    private val refuseStart: Boolean = false,
    private val dieAfterFrames: Boolean = false,
    private val events: List<ControlMessage> = emptyList(),
    private val sources: List<ControlMessage.Source> = listOf(SystemSource),
    private val inputs: List<ControlMessage.Input> = emptyList(),
    private val monitorLevels: List<Float> = emptyList(),
    /** Null: a 0.3 companion, which answers the permissions' messages with `unknown_type`. */
    private val grants: ControlMessage.Grants? = null,
) : CompanionProcess {
    private val appToCompanion = PipedInputStream(1 shl 20)
    private val companionToApp = PipedOutputStream()
    override val stdin: OutputStream = PipedOutputStream(appToCompanion)
    override val stdout: InputStream = PipedInputStream(companionToApp, 1 shl 20)
    var destroyed = false
    val monitored = mutableListOf<String>()
    val requested = mutableListOf<String>()

    init {
        thread(isDaemon = true) {
            val reader = WireReader()
            val buffer = ByteArray(4096)

            fun send(frame: WireFrame) = companionToApp.write(frame.encoded())
            while (true) {
                val n =
                    try {
                        appToCompanion.read(buffer)
                    } catch (e: java.io.IOException) {
                        -1 // the app closed its end: a fake companion just stops
                    }
                if (n < 0) break
                for (frame in reader.feed(buffer.copyOf(n))) {
                    val m = (frame as WireFrame.Control).message
                    when (m.type) {
                        "hello" -> {
                            send(WireFrame.Control(ControlMessage.companionHello(version)))
                        }

                        "start" -> {
                            if (refuseStart) {
                                send(
                                    WireFrame.Control(
                                        ControlMessage.error("capture_failed", "no permission", id = m.id),
                                    ),
                                )
                            } else {
                                send(WireFrame.Control(ControlMessage.started(m.id!!)))
                                frames.forEach { send(WireFrame.Audio(it)) }
                                events.forEach { send(WireFrame.Control(it)) }
                                if (dieAfterFrames) {
                                    companionToApp.close()
                                    return@thread
                                }
                            }
                        }

                        "stop" -> {
                            send(WireFrame.Control(ControlMessage.stopped(m.id!!)))
                        }

                        "listSources" -> {
                            send(WireFrame.Control(ControlMessage.sources(m.id!!, sources)))
                        }

                        "listInputs" -> {
                            send(WireFrame.Control(ControlMessage.inputs(m.id!!, inputs)))
                        }

                        "checkPermissions", "requestPermission" -> {
                            if (m.type == "requestPermission") requested += m.permission ?: "nil"
                            send(
                                WireFrame.Control(
                                    if (grants == null) {
                                        ControlMessage.error(
                                            "unknown_type",
                                            "unknown message type ${m.type}",
                                            id = m.id,
                                        )
                                    } else {
                                        ControlMessage.permissions(m.id!!, grants)
                                    },
                                ),
                            )
                        }

                        "monitor" -> {
                            monitored += m.microphone ?: "default"
                            send(WireFrame.Control(ControlMessage.monitoring(m.id!!)))
                            monitorLevels.forEach { send(WireFrame.Control(ControlMessage.level("microphone", it))) }
                        }
                    }
                }
            }
            companionToApp.close()
        }
    }

    override fun destroy() {
        destroyed = true
    }
}

internal fun frame(
    channel: AudioFrame.Channel,
    first: Long,
    frames: Int,
    channels: Int = 1,
    level: Float = 0.5f,
) = AudioFrame(channel, 16_000, channels, first, first * 62_500, FloatArray(frames * channels) { level })
