package pisar.rq10

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File
import java.io.RandomAccessFile
import java.lang.management.ManagementFactory
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

/*
 * B-77's spike (RQ10): does Parakeet keep up with a call while it is being recorded?
 *
 *   tail   --dir <recording> --log <dir> [--threads 4] [--models <parakeet dir>] [--text <file>]
 *          reads the call.wav and mic.wav the app is writing into <recording>, cuts each channel into
 *          pieces as they close, recognizes each piece, and logs per piece and per second. It ends when
 *          end.json appears and both files stop growing, after the queue drains. Text goes only to
 *          --text, a file outside the repository; the logs carry counts and times.
 *
 *   replay --call <wav> [--mic <wav>] --dir <recording> [--speed 1]
 *          writes <recording>/call.wav and mic.wav as the app's WavWriter does (a 44-byte header that
 *          claims no data, then samples as they "arrive"), paced at --speed times real time, then end.json.
 *          The stand without a call; at a high speed, the control that must fall behind.
 *
 * Not product code. The live cut here is a candidate for B-78: the product's SpeechRegions takes its floor
 * from the whole call, which a live reader does not have, so this one takes it from the last two minutes.
 */
fun main(args: Array<String>) {
    val o = args.drop(1).chunked(2).associate { (k, v) -> k.removePrefix("--") to v }
    when (args.firstOrNull()) {
        "tail" -> Tail(o).run()
        "replay" -> replay(o)
        else -> error("usage: tail --dir D --log L [--threads N] [--models M] [--text F] | replay --call W [--mic W] --dir D [--speed S]")
    }
}

private val t0 = System.nanoTime()

private fun now(): Long = (System.nanoTime() - t0) / 1_000_000

private const val FRAME_SECONDS = 0.03
private const val ABSOLUTE_FLOOR = 0.003f
private const val ABOVE_FLOOR = 4f
private const val JOIN_FRAMES = 20 // 0.6 s
private const val PAD_FRAMES = 6 // 0.2 s
private const val MIN_FRAMES = 10 // 0.3 s
private const val MAX_FRAMES = 833 // 25 s
private const val SPLIT_FROM_FRAMES = 500 // 15 s
private const val FLOOR_FRAMES = 4000 // 2 minutes
private const val FLOOR_WARMUP = 100 // 3 s

/** A closed piece of one channel, waiting to be recognized. */
class Piece(
    val channel: String,
    val startS: Double,
    val endS: Double,
    val samples: FloatArray,
    val rate: Int,
    val closedMs: Long,
    val lastSpeechMs: Long,
    val queueAtClose: Int,
)

/** The new frames of a WAV the app is still writing; its header's sizes are not trusted. */
class Growing(private val file: File) {
    var rate = 0
        private set
    private var channels = 0
    private var pos = 44L
    var size = 0L
        private set

    fun ready(): Boolean {
        if (rate > 0) return true
        if (!file.isFile || file.length() < 44) return false
        RandomAccessFile(file, "r").use {
            val h = ByteArray(44)
            it.readFully(h)
            val b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN)
            channels = b.getShort(22).toInt()
            rate = b.getInt(24)
        }
        return true
    }

    /** What arrived since the last call, as mono floats. */
    fun read(): FloatArray {
        size = file.length()
        val perFrame = 2L * channels
        val bytes = (size - pos) / perFrame * perFrame
        if (bytes <= 0) return FloatArray(0)
        val buf = ByteArray(bytes.toInt())
        RandomAccessFile(file, "r").use {
            it.seek(pos)
            it.readFully(buf)
        }
        pos += bytes
        val shorts = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray((bytes / perFrame).toInt()) { i ->
            var sum = 0f
            for (c in 0 until channels) sum += shorts.get(i * channels + c) / 32768f
            sum / channels
        }
    }
}

/**
 * The level cut, live: a piece closes after [JOIN_FRAMES] of quiet, or is cut at its quietest frame past
 * [SPLIT_FROM_FRAMES] once it reaches [MAX_FRAMES]. The threshold is [ABOVE_FLOOR] times the tenth
 * percentile of the last [FLOOR_FRAMES], at least [ABSOLUTE_FLOOR] — the product's numbers, over a window.
 */
class Cutter(
    private val channel: String,
    private val rate: Int,
    private val emit: (Piece) -> Unit,
) {
    private val frame = (rate * FRAME_SECONDS).toInt()
    private var buf = FloatArray(rate * 60)
    private var bufLen = 0
    private var base = 0L // absolute sample index of buf[0]
    private var frames = 0 // frames measured so far
    private val levels = ArrayDeque<Float>()
    private var threshold = ABSOLUTE_FLOOR
    private var start = -1
    private var lastLoud = -1
    private var lastLoudMs = 0L
    private val frameLevels = HashMap<Int, Float>()

    fun process(samples: FloatArray, arrivedMs: Long) {
        append(samples)
        while ((frames + 1L) * frame <= base + bufLen) {
            val f = frames++
            val from = (f.toLong() * frame - base).toInt()
            var sum = 0.0
            for (i in from until from + frame) sum += buf[i] * buf[i]
            val level = sqrt(sum / frame).toFloat()
            frameLevels[f] = level
            levels.addLast(level)
            if (levels.size > FLOOR_FRAMES) levels.removeFirst()
            if (f % 33 == 0 && levels.size >= FLOOR_WARMUP) {
                threshold = maxOf(ABSOLUTE_FLOOR, levels.sorted()[levels.size / 10] * ABOVE_FLOOR)
            }
            if (level >= threshold) {
                if (start < 0) start = f
                lastLoud = f
                lastLoudMs = arrivedMs
            } else if (start >= 0 && f - lastLoud > JOIN_FRAMES) {
                close(start, lastLoud + 1, pad = true)
            }
            if (start >= 0 && f + 1 - start >= MAX_FRAMES) {
                val cut = (start + SPLIT_FROM_FRAMES until f).minBy { frameLevels[it] ?: 0f }
                close(start, cut, pad = false)
                start = cut
            }
            if (start < 0) trim(f - PAD_FRAMES - 1)
        }
    }

    fun flush() {
        if (start >= 0) close(start, lastLoud + 1, pad = true)
    }

    private fun close(a: Int, b: Int, pad: Boolean) {
        val loud = start
        start = -1
        if (pad && b - a < MIN_FRAMES) return
        val from = maxOf(0, if (pad || a == loud) a - PAD_FRAMES else a)
        val to = minOf(frames, if (pad) b + PAD_FRAMES else b)
        val s0 = maxOf(base, from.toLong() * frame)
        val s1 = minOf(base + bufLen, to.toLong() * frame)
        val samples = buf.copyOfRange((s0 - base).toInt(), (s1 - base).toInt())
        emit(Piece(channel, s0.toDouble() / rate, s1.toDouble() / rate, samples, rate, now(), lastLoudMs, 0))
        frameLevels.keys.removeIf { it < from }
    }

    private fun append(samples: FloatArray) {
        if (bufLen + samples.size > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, bufLen + samples.size))
        samples.copyInto(buf, bufLen)
        bufLen += samples.size
    }

    private fun trim(keepFromFrame: Int) {
        val keep = maxOf(0L, keepFromFrame.toLong() * frame)
        val drop = (keep - base).toInt()
        if (drop <= rate * 10) return
        buf.copyInto(buf, 0, drop, bufLen)
        bufLen -= drop
        base += drop
        frameLevels.keys.removeIf { it < keepFromFrame }
    }
}

class Tail(o: Map<String, String>) {
    private val dir = File(o.getValue("dir"))
    private val log = File(o.getValue("log")).apply { mkdirs() }
    private val threads = o["threads"]?.toInt() ?: 4
    private val models =
        File(
            o["models"]
                ?: "${System.getProperty("user.home")}/Library/Application Support/pisar/models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8",
        )
    private val text = o["text"]?.let { File(it) }
    private val queue = LinkedBlockingQueue<Piece>()
    private val queuedAudioMs = AtomicLong()
    private val inQueue = AtomicInteger()

    fun run() {
        val recognizer = parakeet(models, threads)
        val pieces = log.resolve("pieces.jsonl").printWriter()
        val texts = text?.printWriter()
        val lags = mutableListOf<Long>()
        val speechLags = mutableListOf<Long>()
        var decodeMs = 0L
        var audioMs = 0L
        var maxQueue = 0
        val worker =
            Thread {
                while (true) {
                    val p = queue.take()
                    if (p.samples.isEmpty() && p.channel == "end") break
                    val begin = now()
                    val stream = recognizer.createStream()
                    stream.acceptWaveform(p.samples, p.rate)
                    recognizer.decode(stream)
                    val said = recognizer.getResult(stream).text.trim()
                    stream.release()
                    val ready = now()
                    val len = ((p.endS - p.startS) * 1000).toLong()
                    inQueue.decrementAndGet()
                    queuedAudioMs.addAndGet(-len)
                    synchronized(lags) {
                        lags += ready - p.closedMs
                        speechLags += ready - p.lastSpeechMs
                        decodeMs += ready - begin
                        audioMs += len
                    }
                    pieces.println(
                        """{"ch":"${p.channel}","start_s":${"%.2f".format(p.startS)},"len_s":${"%.2f".format(len / 1000.0)},""" +
                            """"closed_ms":${p.closedMs},"wait_ms":${begin - p.closedMs},"decode_ms":${ready - begin},""" +
                            """"lag_ms":${ready - p.closedMs},"since_speech_ms":${ready - p.lastSpeechMs},""" +
                            """"queue_at_close":${p.queueAtClose},"chars":${said.length}}""",
                    )
                    pieces.flush()
                    texts?.println("""{"ch":"${p.channel}","start_s":${p.startS},"end_s":${p.endS},"text":${json(said)}}""")
                    texts?.flush()
                }
            }.apply { start() }

        val metrics = log.resolve("metrics.jsonl").printWriter()
        val os = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
        val pid = ProcessHandle.current().pid()
        val cpu = mutableListOf<Double>()
        val rss = mutableListOf<Long>()
        val sampling = java.util.concurrent.atomic.AtomicBoolean(true)
        val sampler =
            Thread {
                var lastCpu = os.processCpuTime
                var lastAt = System.nanoTime()
                while (sampling.get()) {
                    Thread.sleep(1000)
                    val c = os.processCpuTime
                    val at = System.nanoTime()
                    val pct = (c - lastCpu) * 100.0 / (at - lastAt)
                    lastCpu = c
                    lastAt = at
                    val kb = ProcessBuilder("ps", "-o", "rss=", "-p", "$pid").start().inputStream.bufferedReader().readText().trim().toLongOrNull() ?: 0
                    synchronized(cpu) {
                        cpu += pct
                        rss += kb / 1024
                    }
                    metrics.println(
                        """{"t_ms":${now()},"cpu_pct":${"%.1f".format(pct)},"rss_mb":${kb / 1024},"queue":${inQueue.get()},"queued_audio_ms":${queuedAudioMs.get()}}""",
                    )
                    metrics.flush()
                }
            }.apply { start() }

        val channels = listOf("call", "mic").map { it to Growing(dir.resolve("$it.wav")) }
        val cutters = HashMap<String, Cutter>()
        val enqueue = { p: Piece ->
            val q = inQueue.incrementAndGet()
            maxQueue = maxOf(maxQueue, q)
            queuedAudioMs.addAndGet(((p.endS - p.startS) * 1000).toLong())
            queue.put(Piece(p.channel, p.startS, p.endS, p.samples, p.rate, p.closedMs, p.lastSpeechMs, q - 1))
        }
        var quiet = 0
        var endedAt = -1L
        while (true) {
            var got = 0
            val at = now()
            for ((name, g) in channels) {
                if (!g.ready()) continue
                val cutter = cutters.getOrPut(name) { Cutter(name, g.rate, enqueue) }
                val s = g.read()
                got += s.size
                cutter.process(s, at)
            }
            if (dir.resolve("end.json").isFile) quiet = if (got == 0) quiet + 1 else 0
            if (quiet >= 3) {
                endedAt = now()
                break
            }
            Thread.sleep(100)
        }
        cutters.values.forEach { it.flush() }
        queue.put(Piece("end", 0.0, 0.0, FloatArray(0), 16000, now(), now(), 0))
        worker.join()
        val drainMs = now() - endedAt
        sampling.set(false)
        sampler.join()
        pieces.close()
        metrics.close()
        texts?.close()
        recognizer.release()

        val audioS = channels.mapNotNull { (_, g) -> if (g.rate > 0) (g.size - 44) / 2.0 / g.rate else null }.maxOrNull() ?: 0.0
        val summary =
            """{"recording_s":${"%.1f".format(audioS)},"threads":$threads,"pieces":${lags.size},""" +
                """"speech_s":${"%.1f".format(audioMs / 1000.0)},"decode_s":${"%.1f".format(decodeMs / 1000.0)},""" +
                """"rtf_of_speech":${"%.3f".format(if (audioMs > 0) decodeMs.toDouble() / audioMs else 0.0)},""" +
                """"lag_ms":${pct(lags)},"since_speech_ms":${pct(speechLags)},"queue_max":$maxQueue,"drain_ms":$drainMs,""" +
                """"cpu_pct_mean":${"%.1f".format(cpu.average())},"cpu_pct_max":${"%.1f".format(cpu.maxOrNull() ?: 0.0)},"rss_mb_max":${rss.maxOrNull() ?: 0}}"""
        log.resolve("summary.json").writeText(summary + "\n")
        println(summary)
    }

    private fun pct(xs: List<Long>): String {
        if (xs.isEmpty()) return "null"
        val s = xs.sorted()
        fun at(q: Double) = s[minOf(s.size - 1, (q * s.size).toInt())]
        return """{"p50":${at(0.5)},"p95":${at(0.95)},"max":${s.last()}}"""
    }
}

fun parakeet(directory: File, threads: Int): OfflineRecognizer {
    fun part(name: String) = directory.resolve(name).also { require(it.isFile) { "$it is missing" } }.absolutePath
    val model =
        OfflineModelConfig
            .builder()
            .setTransducer(
                OfflineTransducerModelConfig
                    .builder()
                    .setEncoder(part("encoder.int8.onnx"))
                    .setDecoder(part("decoder.int8.onnx"))
                    .setJoiner(part("joiner.int8.onnx"))
                    .build(),
            ).setTokens(part("tokens.txt"))
            .setModelType("nemo_transducer")
            .setNumThreads(threads)
            .setDebug(false)
            .build()
    return OfflineRecognizer(OfflineRecognizerConfig.builder().setOfflineModelConfig(model).setDecodingMethod("greedy_search").build())
}

private fun json(s: String): String =
    buildString {
        append('"')
        for (c in s) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

/** A PCM 16-bit WAV, any chunk layout, as mono floats. */
fun readWav(file: File): Pair<Int, FloatArray> {
    val b = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
    b.position(12)
    var rate = 0
    var channels = 0
    var bits = 0
    while (b.remaining() >= 8) {
        val id = ByteArray(4).also { b.get(it) }.decodeToString()
        val len = b.int
        val at = b.position()
        when (id) {
            "fmt " -> {
                channels = b.getShort(at + 2).toInt()
                rate = b.getInt(at + 4)
                bits = b.getShort(at + 14).toInt()
            }
            "data" -> {
                require(bits == 16) { "$file: $bits-bit, not 16" }
                val frames = len / (2 * channels)
                val s = b.slice(at, len).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                return rate to FloatArray(frames) { i -> (0 until channels).sumOf { c -> s.get(i * channels + c) / 32768.0 }.toFloat() / channels }
            }
        }
        b.position(at + len + (len and 1))
    }
    error("$file has no data chunk")
}

/** The app's WavWriter, paced: the header first, claiming no data, then the samples as they arrive. */
fun replay(o: Map<String, String>) {
    val dir = File(o.getValue("dir")).apply { mkdirs() }
    val speed = o["speed"]?.toDouble() ?: 1.0
    val (rate, call) = readWav(File(o.getValue("call")))
    val mic = o["mic"]?.let { readWav(File(it)) }
    require(mic == null || mic.first == rate) { "call and mic at different rates" }
    val micSamples = mic?.second ?: FloatArray(0)
    val outs = listOf(dir.resolve("call.wav"), dir.resolve("mic.wav")).map { RandomAccessFile(it, "rw").apply { setLength(0); write(header(rate, 0)) } }
    val chunk = rate / 50 // 20 ms
    val total = maxOf(call.size, micSamples.size)
    val start = System.nanoTime()
    var i = 0
    while (i < total) {
        val due = start + (i.toDouble() / rate * 1e9 / speed).toLong()
        val wait = due - System.nanoTime()
        if (wait > 0) Thread.sleep(wait / 1_000_000, (wait % 1_000_000).toInt())
        val n = minOf(chunk, total - i)
        for ((k, src) in listOf(call, micSamples).withIndex()) {
            val buf = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (j in 0 until n) buf.putShort(((src.getOrNull(i + j) ?: 0f).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort())
            outs[k].write(buf.array())
        }
        i += n
    }
    outs.forEach {
        val data = it.length() - 44
        it.seek(0)
        it.write(header(rate, data))
        it.close()
    }
    dir.resolve("end.json").writeText("""{"reason":"replay","speed":$speed}""" + "\n")
    println("replayed ${"%.1f".format(total.toDouble() / rate)} s at ${speed}x into $dir")
}

private fun header(rate: Int, data: Long): ByteArray =
    ByteBuffer
        .allocate(44)
        .order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray())
        .putInt((36 + data).toInt())
        .put("WAVE".toByteArray())
        .put("fmt ".toByteArray())
        .putInt(16)
        .putShort(1)
        .putShort(1)
        .putInt(rate)
        .putInt(rate * 2)
        .putShort(2)
        .putShort(16)
        .put("data".toByteArray())
        .putInt(data.toInt())
        .array()
