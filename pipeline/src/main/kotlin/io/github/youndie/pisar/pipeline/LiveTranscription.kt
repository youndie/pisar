package io.github.youndie.pisar.pipeline

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.lang.management.ManagementFactory
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * One piece recognized while the call ran, as `live.jsonl` holds it (B-78). [firstFrame] and [endFrame]
 * are the region in frames of [SpeechRegions.FRAME_SECONDS] of its own channel, which is what the
 * after-stop pipeline matches to keep the text; [start] and [end] are seconds on the call's clock.
 */
@Serializable
public data class LivePiece(
    val channel: Channel,
    val firstFrame: Int,
    val endFrame: Int,
    val start: Double,
    val end: Double,
    val text: String,
    val model: String,
    val tokens: List<String> = emptyList(),
    val tokenStarts: List<Float> = emptyList(),
    val tokenDurations: List<Float> = emptyList(),
) {
    internal val recognized: Recognized get() = Recognized(text, tokens, tokenStarts, tokenDurations)

    public companion object {
        /** Beside the recording: the live text, one piece per line, appended as each is recognized. */
        public const val FILE: String = "live.jsonl"

        /** Beside the recording: one line per piece with its times and the queue, and no text (research D18). */
        public const val LOG: String = "live-log.jsonl"

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * The pieces [recording] holds; a line a crash cut short is skipped, the lines before it are kept.
         */
        public fun read(recording: File): List<LivePiece> {
            val file = recording.resolve(FILE).takeIf { it.isFile } ?: return emptyList()
            return file.readLines().mapNotNull { line ->
                runCatching { json.decodeFromString(serializer(), line) }.getOrNull()
            }
        }
    }
}

/**
 * How far the live layer is done with each channel (B-82): seconds on the call's clock before which no piece
 * of that channel can still be written to [LivePiece.FILE]. A piece is written when its region closes, up to
 * [SpeechRegions.MAX_SECONDS] after it starts, so the pieces alone cannot say whether the call may still
 * write words near a microphone piece; this can. Rewritten whole as the layer reads and recognizes.
 */
@Serializable
public data class LiveProgress(
    val call: Double = 0.0,
    val microphone: Double = 0.0,
) {
    public companion object {
        /** Beside the recording. */
        public const val FILE: String = "live-done.json"

        private val json = Json { ignoreUnknownKeys = true }

        /** What [recording] holds, or null when the live layer wrote none (or was cut mid-write). */
        public fun read(recording: File): LiveProgress? =
            runCatching { json.decodeFromString(serializer(), recording.resolve(FILE).readText()) }.getOrNull()
    }
}

/**
 * The live layer's measurement of one piece (research D18): when it closed and when its text was ready,
 * in milliseconds from the live layer's start; how long it waited and how long it took; how many pieces
 * were queued when it closed; and the process's CPU load at that moment, all cores together, 0 to 1. No text.
 */
@Serializable
internal data class LiveLogLine(
    val channel: Channel,
    val start: Double,
    val seconds: Double,
    val closedMs: Long,
    val readyMs: Long,
    val waitMs: Long,
    val decodeMs: Long,
    val queue: Int,
    val processCpuLoad: Double,
)

/**
 * Recognizes a recording's pieces while it is being recorded (B-78). One thread reads the channels the
 * recorder is writing, `call.wav` and `mic.wav`, and cuts each by [LiveRegions]; another recognizes each
 * region as it closes, appends it to [LivePiece.FILE] and [LivePiece.LOG], and hands it to [onPiece].
 * The files are what a crash leaves; the after-stop pipeline keeps the pieces whose frames it cuts the same.
 *
 * [recognizer] is made on the reading thread, so [start] does not wait for a model to load, and it is closed
 * when the layer is. [offset] says where a channel's first sample falls on the call's clock, once the
 * recorder knows; until then a piece is placed as if both channels started together.
 */
public class LiveTranscription(
    private val recording: File,
    private val recognizer: () -> Recognizer,
    private val offset: (Channel) -> Double? = { 0.0 },
    private val onPiece: (LivePiece) -> Unit = {},
    private val pollMillis: Long = 200,
    private val millis: () -> Long = { System.nanoTime() / 1_000_000 },
) : AutoCloseable {
    private class Job(
        val channel: Channel,
        val wav: PcmWav?,
        val region: Region,
        val closedMs: Long,
        val queued: Int,
    )

    private val queue = LinkedBlockingQueue<Job>()
    private val queued = AtomicInteger()
    private val ending = AtomicBoolean()
    private val stopped = AtomicBoolean()
    private val ready = java.util.concurrent.CountDownLatch(1)
    private val started = millis()
    private var model: Recognizer? = null
    private val opened = java.util.concurrent.CopyOnWriteArrayList<PcmWav>()
    private val json = Json { encodeDefaults = true }

    /** Per channel, the first frames of the regions closed and not yet written, in order (B-82). */
    private val pending = Channel.entries.associateWith { ConcurrentLinkedQueue<Int>() }

    /** Per channel, [LiveRegions.done] in seconds of its own clock, as the reader last saw it. */
    private val regionsDone = ConcurrentHashMap<Channel, Double>()

    /** Per channel, the seconds one level frame takes, once its file is open. */
    private val frameSeconds = ConcurrentHashMap<Channel, Double>()
    private var progress: LiveProgress? = null

    @Volatile
    private var failure: Throwable? = null

    private val reader = Thread(::read, "pisar-live-read").apply { isDaemon = true }
    private val worker = Thread(::work, "pisar-live-recognize").apply { isDaemon = true }

    /** Why the layer stopped early, if it did: a model that did not load, a file it could not read. */
    public val failed: Throwable? get() = failure

    public fun start() {
        reader.start()
        worker.start()
    }

    /**
     * The recording has ended and its files are closed: the rest is read and cut, every piece left is
     * recognized, and the model is released. Waits at most [timeoutMillis]; returns whether it got through.
     */
    public fun finish(timeoutMillis: Long = 120_000): Boolean {
        ending.set(true)
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis)
        reader.join(timeoutMillis)
        worker.join(maxOf(1, TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())))
        val through = !reader.isAlive && !worker.isAlive && failure == null
        close()
        return through
    }

    /** Stops at once: what is queued is not recognized. */
    override fun close() {
        if (!stopped.compareAndSet(false, true)) return
        ending.set(true)
        reader.interrupt()
        worker.interrupt()
        reader.join(5_000)
        worker.join(5_000)
        // A worker still inside the recognizer closes the model itself when it comes out (see work()).
        if (!worker.isAlive) opened.forEach { it.close() }
    }

    private fun read() {
        val channels = mutableMapOf<Channel, Pair<PcmWav, LiveRegions>>()
        val read = mutableMapOf<Channel, Long>()
        try {
            val made = recognizer()
            synchronized(this) {
                if (stopped.get()) made.close() else model = made
            }
            ready.countDown()
            while (!stopped.get()) {
                val last = ending.get()
                for (channel in Channel.entries) {
                    val (wav, regions) =
                        channels[channel] ?: open(channel)?.also { channels[channel] = it } ?: continue
                    wav.refresh()
                    val frame = (wav.sampleRate * SpeechRegions.FRAME_SECONDS).toInt()
                    var at = read[channel] ?: 0L
                    while (at + frame <= wav.frames) {
                        val count = minOf(BLOCK_FRAMES.toLong(), (wav.frames - at) / frame).toInt() * frame
                        SpeechRegions.levels(wav.mono(at, count), wav.sampleRate).forEach(regions::add)
                        at += count
                    }
                    read[channel] = at
                    if (last) regions.finish()
                    regionsDone[channel] = regions.done * frameSeconds.getValue(channel)
                }
                writeProgress()
                if (last) break
                Thread.sleep(pollMillis)
            }
        } catch (_: InterruptedException) {
            return
        } catch (e: Exception) {
            failure = e
        } finally {
            ready.countDown()
            queue.put(END)
        }
    }

    private fun open(channel: Channel): Pair<PcmWav, LiveRegions>? {
        val file = recording.resolve(channel.file)
        if (!file.isFile || file.length() < HEADER) return null
        val wav = PcmWav(file).also(opened::add)
        frameSeconds[channel] = (wav.sampleRate * SpeechRegions.FRAME_SECONDS).toInt().toDouble() / wav.sampleRate
        val regions =
            LiveRegions { region ->
                pending.getValue(channel).add(region.first)
                val q = queued.incrementAndGet()
                queue.put(Job(channel, wav, region, millis() - started, q - 1))
            }
        return wav to regions
    }

    private fun work() {
        try {
            ready.await()
            val out = recording.resolve(LivePiece.FILE)
            val log = recording.resolve(LivePiece.LOG)
            val os = ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
            while (true) {
                val job = queue.take()
                if (job === END || stopped.get()) return
                val wav = job.wav ?: return
                val recognizer = synchronized(this) { model } ?: return
                val began = millis() - started
                val frame = (wav.sampleRate * SpeechRegions.FRAME_SECONDS).toInt()
                val samples = wav.mono(job.region.first.toLong() * frame, job.region.length * frame)
                val heard = recognizer.recognize(samples, wav.sampleRate)
                val done = millis() - started
                queued.decrementAndGet()
                val from = job.region.first.toDouble() * frame / wav.sampleRate
                val to = job.region.end.toDouble() * frame / wav.sampleRate
                val shift = if (job.channel == Channel.Call) 0.0 else offset(job.channel) ?: 0.0
                val piece =
                    LivePiece(
                        job.channel,
                        job.region.first,
                        job.region.end,
                        shift + from,
                        shift + to,
                        heard.text,
                        recognizer.model,
                        heard.tokens,
                        heard.tokenStarts,
                        heard.tokenDurations,
                    )
                val line =
                    LiveLogLine(
                        job.channel,
                        piece.start,
                        to - from,
                        job.closedMs,
                        done,
                        began - job.closedMs,
                        done - began,
                        job.queued,
                        os?.processCpuLoad ?: -1.0,
                    )
                try {
                    out.appendText(json.encodeToString(LivePiece.serializer(), piece) + "\n")
                    log.appendText(json.encodeToString(LiveLogLine.serializer(), line) + "\n")
                } catch (e: IOException) {
                    failure = e
                    return
                }
                // Only once the piece is in the file may the channel be done past it.
                pending.getValue(job.channel).remove(job.region.first)
                writeProgress()
                onPiece(piece)
            }
        } catch (_: InterruptedException) {
            return
        } catch (e: Exception) {
            failure = e
        } finally {
            synchronized(this) {
                model?.close()
                model = null
            }
        }
    }

    /**
     * Rewrites [LiveProgress.FILE] when it changed: a channel is done up to where its reader's regions are
     * done and before its first region not yet written. Called by the reader after each pass and by the
     * worker after each piece, so it never runs ahead of [LivePiece.FILE].
     */
    private fun writeProgress() {
        synchronized(pending) {
            fun done(channel: Channel): Double {
                val seconds = frameSeconds[channel] ?: return 0.0
                val waiting = pending.getValue(channel).peek()?.let { it * seconds } ?: Double.MAX_VALUE
                val shift = if (channel == Channel.Call) 0.0 else offset(channel) ?: 0.0
                return shift + minOf(regionsDone[channel] ?: 0.0, waiting)
            }
            val now = LiveProgress(done(Channel.Call), done(Channel.Microphone))
            if (now == progress) return
            val file = recording.resolve(LiveProgress.FILE)
            val next = recording.resolve(LiveProgress.FILE + ".next")
            next.writeText(json.encodeToString(LiveProgress.serializer(), now))
            // Windows refuses to replace a file a reader has open. The progress left behind is older, which
            // only holds lines back, so a refused replace is tried again and then left to the next call.
            repeat(MOVE_TRIES) { attempt ->
                try {
                    Files.move(
                        next.toPath(),
                        file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                    progress = now
                    return
                } catch (_: FileSystemException) {
                    if (attempt < MOVE_TRIES - 1) Thread.sleep(MOVE_PAUSE_MILLIS)
                }
            }
        }
    }

    private companion object {
        /** The recorder's header: RIFF, fmt and the data chunk's head (`WavWriter`). */
        const val HEADER = 44L

        /** Frames of [SpeechRegions.FRAME_SECONDS] read at once: 30 s. */
        const val BLOCK_FRAMES = 1000

        val END = Job(Channel.Call, null, Region(0, 0), 0, 0)

        /** Tries at replacing [LiveProgress.FILE] while a reader holds it, and the pause between them. */
        const val MOVE_TRIES = 20
        const val MOVE_PAUSE_MILLIS = 5L
    }
}
