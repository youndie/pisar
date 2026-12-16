package io.github.youndie.pisar.app.demo

import io.github.youndie.pisar.app.mcp.RecordingsInProgress
import io.github.youndie.pisar.app.recording.WavWriter
import io.github.youndie.pisar.mcp.PisarMcpServer
import io.github.youndie.pisar.mcp.PisarTools
import io.github.youndie.pisar.pipeline.LiveTranscription
import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.ModelStore
import io.github.youndie.pisar.pipeline.ParakeetRecognizer
import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean

/**
 * B-81's demo call: a WAV pair replayed in real time into a recording directory, as the recorder writes it,
 * with the product's live layer recognizing it and the product's MCP server serving it to agents outside.
 * Not part of the app; `./gradlew :app:demoCall -Pcall=<wav> -Pmic=<wav> -Pout=<dir> [-Pport=<n>]`.
 *
 * Into `<out>` (outside the repository: the token is there) it writes `token`, `meeting-id`, `calls.jsonl`
 * (each tool called, with the time), `visible.jsonl` (when each line could first be read over MCP) and
 * `ended` (when the recording stopped). It serves for [AFTER_END_SECONDS] after the end, then exits.
 */
fun main(args: Array<String>) {
    // The machine's own clock, on purpose: the agents' events are stamped with the same one, and the lag is
    // the difference.
    val wall: () -> Long = System::currentTimeMillis
    val now: () -> Instant = Instant::now

    fun value(name: String) = args[args.indexOf(name) + 1]
    val out = File(value("--out")).apply { mkdirs() }
    val port = args.indexOf("--port").takeIf { it >= 0 }?.let { args[it + 1].toInt() } ?: 54_381
    val call = mono16(File(value("--call")))
    val mic = mono16(File(value("--mic")))
    require(call.first == mic.first) { "the call and the microphone are at different rates" }
    val rate = call.first

    val root = out.resolve("data")
    val store = MeetingStore.open(root.resolve("pisar.db").apply { parentFile.mkdirs() })
    val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(now())
    val id = "$stamp-${"%08x".format(SecureRandom().nextInt())}"
    val directory = root.resolve("recordings/$id").apply { mkdirs() }
    directory.resolve("meta.json").writeText(
        """{"title":"Демо-созвон B-81","source":"demo","startedAt":"${now()}","participants":[]}""",
    )
    out.resolve("meeting-id").writeText(id)

    val recording = AtomicBoolean(true)
    val live = RecordingsInProgress(root.resolve("recordings"), store) { directory.takeIf { recording.get() } }
    val calls = out.resolve("calls.jsonl").printWriter()
    val tools =
        PisarTools(store, live) { tool ->
            synchronized(calls) {
                calls.println("""{"t":${wall()},"tool":"$tool"}""")
                calls.flush()
            }
        }
    val token =
        Base64.getUrlEncoder().withoutPadding().encodeToString(
            ByteArray(32).also { SecureRandom().nextBytes(it) },
        )
    out.resolve("token").writeText(token)
    val server = PisarMcpServer(tools, token, port).also { it.start() }

    // When each line can first be read over MCP: what the agents' lag is measured from.
    val visible = out.resolve("visible.jsonl").printWriter()
    val watcher =
        Thread {
            val seen = mutableSetOf<Int>()
            while (true) {
                live.transcript(id)?.lines?.filter { seen.add(it.index) }?.forEach {
                    visible.println(
                        """{"t":${wall()},"index":${it.index},"speaker":"${it.speakerId}",""" +
                            """"start":${it.start},"end":${it.end},"chars":${it.text.length}}""",
                    )
                    visible.flush()
                }
                Thread.sleep(50)
            }
        }.apply { isDaemon = true }

    val models = ModelStore(File(System.getProperty("user.home"), "Library/Application Support/pisar/models"))
    val layer =
        LiveTranscription(directory, { ParakeetRecognizer(models.directory(ModelManifest.parakeetV3)) })
    val writers =
        listOf(WavWriter(directory.resolve("call.wav"), rate, 1), WavWriter(directory.resolve("mic.wav"), rate, 1))
    layer.start()
    watcher.start()
    println("serving $id on http://127.0.0.1:$port/mcp; replaying ${call.second.size / rate} s")
    out.resolve("started").writeText("${wall()}\n")

    // 20 ms at a time, paced by the clock, as the companion's frames arrive.
    val chunk = rate / 50
    val total = maxOf(call.second.size, mic.second.size)
    val t0 = System.nanoTime()
    var at = 0
    while (at < total) {
        val due = t0 + (at.toDouble() / rate * 1e9).toLong()
        val wait = due - System.nanoTime()
        if (wait > 0) Thread.sleep(wait / 1_000_000, (wait % 1_000_000).toInt())
        val n = minOf(chunk, total - at)
        for ((writer, samples) in writers.zip(listOf(call.second, mic.second))) {
            writer.write(FloatArray(n) { samples.getOrElse(at + it) { 0f } })
        }
        at += n
    }
    // As the app stops: the files closed and end.json written, the meeting no longer current, then the
    // live layer recognizes what was left.
    writers.forEach { it.close() }
    directory.resolve("end.json").writeText("""{"reason":"demo"}""" + "\n")
    recording.set(false)
    out.resolve("ended").writeText("${wall()}\n")
    println("ended; the live layer finishes")
    check(layer.finish()) { "the live layer stopped early: ${layer.failed}" }
    out.resolve("finished").writeText("${wall()}\n")
    Thread.sleep(AFTER_END_SECONDS * 1_000L)
    server.close()
    store.close()
    println("DEMO CALL DONE")
    Runtime.getRuntime().halt(0)
}

private const val AFTER_END_SECONDS = 90

/** A 16-bit PCM mono WAV as written by Python's `wave`: its rate and samples. */
private fun mono16(file: File): Pair<Int, FloatArray> {
    val b = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
    b.position(12)
    var rate = 0
    while (b.remaining() >= 8) {
        val chunk = ByteArray(4).also { b.get(it) }.decodeToString()
        val length = b.int
        val start = b.position()
        when (chunk) {
            "fmt " -> {
                require(
                    b.getShort(start + 2).toInt() == 1 && b.getShort(start + 14).toInt() == 16,
                ) { "$file: not mono 16-bit" }
                rate = b.getInt(start + 4)
            }

            "data" -> {
                val s = b.slice(start, length).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                return rate to FloatArray(length / 2) { s.get(it) / 32768f }
            }
        }
        b.position(start + length + (length and 1))
    }
    error("$file has no data")
}
