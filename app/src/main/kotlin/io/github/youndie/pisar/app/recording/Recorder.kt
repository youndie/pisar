package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.WireFrame
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.CompletableFuture

/** A companion the app can talk to: a real child process, or a fake in tests. */
interface CompanionProcess {
    val stdout: InputStream
    val stdin: OutputStream

    fun destroy()
}

/** The companion as a child process; its stderr goes to [log]. */
class OsCompanionProcess(
    binary: File,
    log: File,
) : CompanionProcess {
    private val process =
        ProcessBuilder(binary.absolutePath)
            .redirectError(ProcessBuilder.Redirect.appendTo(log))
            .start()
    override val stdout: InputStream get() = process.inputStream
    override val stdin: OutputStream get() = process.outputStream

    override fun destroy() {
        process.destroy()
    }
}

/** How a recording ended, as `end.json` says it. */
data class RecordingEnd(
    val directory: File,
    val reason: String,
    val callFrames: Long,
    val microphoneFrames: Long,
    val gaps: Int,
)

/**
 * Records a call to a directory of its own under [root] (B-14): the call and the microphone as WAV
 * files, written as the frames arrive and never held in memory; every gap the companion's sample
 * counters show, kept as silence of its length and listed in `gaps.jsonl`; the companion's events in
 * `events.jsonl`; and `end.json` with why it ended. A companion that dies ends the recording with what
 * was captured; it is never restarted into the same files.
 */
class Recorder(
    private val root: File,
    private val launch: () -> CompanionProcess,
    private val now: () -> Instant = Instant::now,
) {
    fun start(
        source: String,
        title: String,
        microphone: String = "default",
    ): ActiveRecording {
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(now())
        val directory = root.resolve("recordings/$stamp-${UUID.randomUUID().toString().take(8)}")
        directory.mkdirs()
        val recording = ActiveRecording(directory, now)
        val process = launch()
        val client =
            CompanionClient(
                process.stdout,
                process.stdin,
                onAudio = recording::audio,
                onEvent = recording::event,
                onClosed = { recording.finish(it) },
            )
        recording.attach(client, process)
        try {
            val version = client.handshake()
            recording.meta(source, title, microphone, version.toString())
            client.request { ControlMessage.start(it, source, microphone) }
        } catch (e: CompanionException) {
            client.close()
            process.destroy()
            directory.deleteRecursively()
            throw e
        }
        return recording
    }
}

class ActiveRecording internal constructor(
    val directory: File,
    private val now: () -> Instant,
) {
    private var client: CompanionClient? = null
    private var process: CompanionProcess? = null
    private val writers = mutableMapOf<AudioFrame.Channel, WavWriter>()
    private val expected = mutableMapOf<AudioFrame.Channel, Long>()
    private var gaps = 0
    private val done = CompletableFuture<RecordingEnd>()

    /** Completes when the recording has ended, for whatever reason. */
    val ended: CompletableFuture<RecordingEnd> get() = done

    internal fun attach(
        client: CompanionClient,
        process: CompanionProcess,
    ) {
        this.client = client
        this.process = process
    }

    internal fun meta(
        source: String,
        title: String,
        microphone: String,
        protocol: String,
    ) {
        directory.resolve("meta.json").writeText(
            buildJsonObject {
                put("title", title)
                put("source", source)
                put("microphone", microphone)
                put("startedAt", now().toString())
                put("companionProtocol", protocol)
            }.toString() + "\n",
        )
    }

    @Synchronized
    internal fun audio(frame: AudioFrame) {
        if (done.isDone) return
        val writer =
            writers.getOrPut(frame.channel) {
                WavWriter(
                    directory.resolve(
                        if (frame.channel ==
                            AudioFrame.Channel.Call
                        ) {
                            "call.wav"
                        } else {
                            "mic.wav"
                        },
                    ),
                    frame.sampleRate,
                    frame.channels,
                )
            }
        val next = expected[frame.channel] ?: frame.firstSample
        if (frame.firstSample > next) {
            val missing = frame.firstSample - next
            writer.writeSilence(missing)
            gaps++
            append(
                "gaps.jsonl",
                buildJsonObject {
                    put("channel", frame.channel.name.lowercase())
                    put("atSample", next)
                    put("missingFrames", missing)
                    put("missingMs", missing * 1000.0 / frame.sampleRate)
                    put("hostTimeNanos", frame.hostTimeNanos)
                }.toString(),
            )
        }
        writer.write(frame.samples)
        expected[frame.channel] = maxOf(next, frame.firstSample) + frame.frameCount
    }

    @Synchronized
    internal fun event(message: ControlMessage) {
        if (done.isDone) return
        val fields = WireFrame.json.encodeToJsonElement(ControlMessage.serializer(), message).jsonObject
        append("events.jsonl", JsonObject(mapOf("at" to JsonPrimitive(now().toString())) + fields).toString())
    }

    /** Stops the capture, waits for the companion's last frame, closes the files. */
    fun stop(): RecordingEnd {
        val client = client ?: return done.get()
        try {
            client.request { ControlMessage.stop(it) }
            finish("stopped")
        } catch (e: CompanionException) {
            finish("stop_failed: ${e.message}")
        } finally {
            client.close()
        }
        return done.get()
    }

    @Synchronized
    internal fun finish(reason: String) {
        if (done.isDone) return
        writers.values.forEach { it.close() }
        val end =
            RecordingEnd(
                directory,
                reason,
                writers[AudioFrame.Channel.Call]?.frames ?: 0,
                writers[AudioFrame.Channel.Microphone]?.frames ?: 0,
                gaps,
            )
        directory.resolve("end.json").writeText(
            buildJsonObject {
                put("reason", reason)
                put("endedAt", now().toString())
                put("callFrames", end.callFrames)
                put("microphoneFrames", end.microphoneFrames)
                put("gaps", gaps)
            }.toString() + "\n",
        )
        done.complete(end)
        if (reason != "stopped") process?.destroy()
    }

    private fun append(
        name: String,
        line: String,
    ) {
        directory.resolve(name).appendText(line + "\n")
    }
}
