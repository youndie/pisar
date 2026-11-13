package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.AudioFrame
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.WireFrame
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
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

/**
 * The companion as a child process; its stderr goes to [log]. A binary that cannot be started is a
 * [CompanionException] like any other refusal, so the screen says why instead of the app failing.
 */
class OsCompanionProcess(
    binary: File,
    log: File,
) : CompanionProcess {
    private val process =
        try {
            log.parentFile?.mkdirs()
            ProcessBuilder(binary.absolutePath)
                .redirectError(ProcessBuilder.Redirect.appendTo(log))
                .start()
        } catch (e: IOException) {
            throw CompanionException("no_companion", "the companion cannot be started: ${e.message}")
        }
    override val stdout: InputStream get() = process.inputStream
    override val stdin: OutputStream get() = process.outputStream

    override fun destroy() {
        process.destroy()
    }
}

/** Something that starts recordings: the [Recorder], or a fake in tests. */
interface RecordingStarter {
    /** [participants] are the expected others, by name; the owner is the microphone channel and is not listed. */
    fun start(
        source: String,
        title: String,
        microphone: String = "default",
        participants: List<String> = emptyList(),
        onEvent: (ControlMessage) -> Unit = {},
    ): RecordingHandle
}

/** A recording in progress. */
interface RecordingHandle {
    val directory: File

    /** Completes when the recording has ended, for whatever reason. */
    val ended: CompletableFuture<RecordingEnd>

    /** Stops the capture, waits for the companion's last frame, closes the files. */
    fun stop(): RecordingEnd
}

/**
 * How a recording ended, as `end.json` says it. [DISCARDED_SILENT] means the call channel never had a
 * level: nothing was stored, the directory is gone (B-15).
 */
data class RecordingEnd(
    val directory: File,
    val reason: String,
    val callFrames: Long,
    val microphoneFrames: Long,
    val gaps: Int,
) {
    /** Whether a meeting was stored. */
    val stored: Boolean get() = reason != DISCARDED_SILENT

    companion object {
        const val DISCARDED_SILENT = "discarded_silent"
    }
}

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
) : RecordingStarter {
    override fun start(
        source: String,
        title: String,
        microphone: String,
        participants: List<String>,
        onEvent: (ControlMessage) -> Unit,
    ): ActiveRecording {
        // Launched first: a companion that cannot start leaves no empty directory behind.
        val process = launch()
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(now())
        val directory = root.resolve("recordings/$stamp-${UUID.randomUUID().toString().take(8)}")
        directory.mkdirs()
        val recording = ActiveRecording(directory, now, onEvent)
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
            recording.meta(source, title, microphone, participants, version.toString())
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
    override val directory: File,
    private val now: () -> Instant,
    private val listener: (ControlMessage) -> Unit,
) : RecordingHandle {
    private var client: CompanionClient? = null
    private var process: CompanionProcess? = null
    private val writers = mutableMapOf<AudioFrame.Channel, WavWriter>()
    private val expected = mutableMapOf<AudioFrame.Channel, Long>()

    /** Each channel's first sample on the host clock: where its file's time 0 is (research risk 5). */
    private val firstHost = mutableMapOf<AudioFrame.Channel, Long>()
    private var gaps = 0
    private var callHeard = false
    private val done = CompletableFuture<RecordingEnd>()

    override val ended: CompletableFuture<RecordingEnd> get() = done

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
        participants: List<String>,
        protocol: String,
    ) {
        directory.resolve("meta.json").writeText(
            buildJsonObject {
                put("title", title)
                put("source", source)
                put("microphone", microphone)
                // The expected others: a hint for matching voices later (B-18), not a list of voices.
                put("participants", JsonArray(participants.map(::JsonPrimitive)))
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
        firstHost.putIfAbsent(frame.channel, frame.hostTimeNanos)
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
        if (frame.channel == AudioFrame.Channel.Call && !callHeard) {
            callHeard = frame.samples.any { it >= FLOOR || it <= -FLOOR }
        }
    }

    internal fun event(message: ControlMessage) {
        synchronized(this) {
            if (done.isDone) return
            val fields = WireFrame.json.encodeToJsonElement(ControlMessage.serializer(), message).jsonObject
            append("events.jsonl", JsonObject(mapOf("at" to JsonPrimitive(now().toString())) + fields).toString())
        }
        listener(message)
    }

    override fun stop(): RecordingEnd {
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
        if (!callHeard) {
            // A call that never had a level is a capture that did not work — a denied permission
            // delivers exactly that (research §1.6, consequence 3). No empty meeting is stored (B-15).
            directory.deleteRecursively()
            done.complete(RecordingEnd(directory, RecordingEnd.DISCARDED_SILENT, 0, 0, gaps))
            if (reason != "stopped") process?.destroy()
            return
        }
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
                // The pipeline lines the channels up by these: the microphone runs on a clock of its own.
                put(
                    "firstHostTimeNanos",
                    buildJsonObject { firstHost.forEach { (channel, nanos) -> put(channel.name.lowercase(), nanos) } },
                )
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

/** The level under which a buffer is flat: the companion's own floor (`SilenceWatcher.floor`). */
private const val FLOOR = 1e-5f
