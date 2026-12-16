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
    /**
     * [participants] are the expected others, by name; the owner is the microphone channel and is not
     * listed. [onLevel] gets both channels' levels a few times a second, from the frames as they arrive.
     */
    fun start(
        source: String,
        title: String,
        microphone: String = "default",
        participants: List<String> = emptyList(),
        onEvent: (ControlMessage) -> Unit = {},
        onLevel: (Levels) -> Unit = {},
    ): RecordingHandle
}

/** A recording in progress. */
interface RecordingHandle {
    val directory: File

    /** Completes when the recording has ended, for whatever reason. */
    val ended: CompletableFuture<RecordingEnd>

    /** Stops the capture, waits for the companion's last frame, closes the files. */
    fun stop(): RecordingEnd

    /**
     * The title and the expected participants as edited in the panel (B-35): `meta.json` is rewritten in
     * place, so a quick start can be named while it runs. Ignored once the recording has ended.
     */
    fun describe(
        title: String,
        participants: List<String>,
    )

    /**
     * Where the microphone's first sample falls on the call's clock, in seconds, once both channels have
     * sent a frame; null before that. What the live layer places the microphone's pieces by (B-78).
     */
    fun microphoneOffset(): Double? = null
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
        onLevel: (Levels) -> Unit,
    ): ActiveRecording {
        // Launched first: a companion that cannot start leaves no empty directory behind.
        val process = launch()
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(now())
        val directory = root.resolve("recordings/$stamp-${UUID.randomUUID().toString().take(8)}")
        directory.mkdirs()
        val recording = ActiveRecording(directory, now, onEvent, onLevel, root.resolve(JOURNAL))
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
    private val onLevel: (Levels) -> Unit = {},
    /** Where one line per ended recording goes, kept when the recording itself is discarded. */
    private val journal: File? = null,
) : RecordingHandle {
    private var client: CompanionClient? = null
    private var process: CompanionProcess? = null
    private val writers = mutableMapOf<AudioFrame.Channel, WavWriter>()
    private val expected = mutableMapOf<AudioFrame.Channel, Long>()

    /** Each channel's first sample on the host clock: where its file's time 0 is (research risk 5). */
    private val firstHost = mutableMapOf<AudioFrame.Channel, Long>()
    private var gaps = 0
    private var callHeard = false
    private val peaks = mutableMapOf<AudioFrame.Channel, Float>()
    private val meters = mutableMapOf<AudioFrame.Channel, LevelMeter>()
    private var levels = Levels.None

    /** What `meta.json` says, kept so an edit rewrites the file whole. */
    private var described: JsonObject? = null
    private val done = CompletableFuture<RecordingEnd>()

    override val ended: CompletableFuture<RecordingEnd> get() = done

    @Synchronized
    override fun microphoneOffset(): Double? {
        val call = firstHost[AudioFrame.Channel.Call] ?: return null
        val microphone = firstHost[AudioFrame.Channel.Microphone] ?: return null
        return (microphone - call) / 1e9
    }

    internal fun attach(
        client: CompanionClient,
        process: CompanionProcess,
    ) {
        this.client = client
        this.process = process
    }

    @Synchronized
    internal fun meta(
        source: String,
        title: String,
        microphone: String,
        participants: List<String>,
        protocol: String,
    ) {
        writeMeta(
            buildJsonObject {
                put("title", title)
                put("source", source)
                put("microphone", microphone)
                // The expected others: a hint for matching voices later (B-18), not a list of voices.
                put("participants", JsonArray(participants.map(::JsonPrimitive)))
                put("startedAt", now().toString())
                put("companionProtocol", protocol)
            },
        )
    }

    @Synchronized
    override fun describe(
        title: String,
        participants: List<String>,
    ) {
        // After the end the directory may be gone (a silent call) or handed to processing: left alone.
        val meta = described ?: return
        if (done.isDone) return
        writeMeta(
            JsonObject(
                meta +
                    mapOf(
                        "title" to JsonPrimitive(title),
                        "participants" to JsonArray(participants.map(::JsonPrimitive)),
                    ),
            ),
        )
    }

    private fun writeMeta(meta: JsonObject) {
        replaceMeta(directory, meta)
        described = meta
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
        val framePeak = peak(frame.samples)
        peaks[frame.channel] = maxOf(peaks[frame.channel] ?: 0f, framePeak)
        meters.getOrPut(frame.channel) { LevelMeter() }.update(framePeak, frame.hostTimeNanos)?.let { level ->
            levels =
                if (frame.channel ==
                    AudioFrame.Channel.Call
                ) {
                    levels.copy(call = level)
                } else {
                    levels.copy(microphone = level)
                }
            onLevel(levels)
        }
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
        journal(reason)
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

    /**
     * One line for this recording in [journal]: what was asked for and what arrived. A discarded call
     * leaves nothing else behind, so this line is the only way to tell a silent tap from a quiet call.
     */
    private fun journal(reason: String) {
        val file = journal ?: return
        val line =
            buildJsonObject {
                put("endedAt", now().toString())
                put("recording", directory.name)
                put("reason", reason)
                put("stored", callHeard)
                described?.get("source")?.let { put("source", it) }
                described?.get("microphone")?.let { put("microphone", it) }
                put("callFrames", writers[AudioFrame.Channel.Call]?.frames ?: 0)
                put("microphoneFrames", writers[AudioFrame.Channel.Microphone]?.frames ?: 0)
                put("callPeak", peaks[AudioFrame.Channel.Call] ?: 0f)
                put("microphonePeak", peaks[AudioFrame.Channel.Microphone] ?: 0f)
                put("gaps", gaps)
            }
        try {
            file.parentFile?.mkdirs()
            file.appendText(line.toString() + "\n")
        } catch (e: IOException) {
            System.err.println("pisar: the recording journal was not written: ${e.message}")
        }
    }
}

/** The journal of ended recordings, under the data directory. */
const val JOURNAL = "logs/recordings.log"

/** The level under which a buffer is flat: the companion's own floor (`SilenceWatcher.floor`). */
private const val FLOOR = 1e-5f
