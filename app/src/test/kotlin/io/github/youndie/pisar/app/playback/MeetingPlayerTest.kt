package io.github.youndie.pisar.app.playback

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.SourceDataLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A meeting's audio played (B-44): the call and the microphone summed, from any second. */
class MeetingPlayerTest {
    private fun pcm(vararg samples: Int): ByteArray =
        ByteArray(samples.size * 2).also { b ->
            samples.forEachIndexed { i, v ->
                b[2 * i] = v.toByte()
                b[2 * i + 1] = (v shr 8).toByte()
            }
        }

    private fun samples(bytes: ByteArray): List<Int> =
        (0 until bytes.size / 2).map { (bytes[2 * it].toInt() and 0xff) or (bytes[2 * it + 1].toInt() shl 8) }

    @Test
    fun `a mono microphone is heard in both channels of a stereo call, and a sum is held at 16 bits`() {
        val call = Chunk(pcm(100, -100, 30000, 30000), 2)
        val mic = Chunk(pcm(5, 10000), 1)
        assertEquals(listOf(105, -95, 32767, 32767), samples(mix(listOf(call, mic), 2)))
    }

    @Test
    fun `a shorter recording is silence after it ends`() {
        assertEquals(listOf(3, 4, 7), samples(mix(listOf(Chunk(pcm(1, 2, 7), 1), Chunk(pcm(2, 2), 1)), 1)))
    }

    /** A line that keeps what is written to it, and says when the player is done with it. */
    private class Sink {
        val written = ByteArrayOutputStream()
        val closed = CountDownLatch(1)
        val line: SourceDataLine =
            Proxy.newProxyInstance(
                SourceDataLine::class.java.classLoader,
                arrayOf(SourceDataLine::class.java),
            ) { _, m, args ->
                when (m.name) {
                    "write" -> {
                        written.write(args!![0] as ByteArray, args[1] as Int, args[2] as Int)
                        args[2] as Int
                    }

                    "close" -> {
                        closed.countDown().let { null }
                    }

                    "isOpen", "isRunning", "isActive" -> {
                        true
                    }

                    else -> {
                        if (m.returnType ==
                            java.lang.Boolean.TYPE
                        ) {
                            false
                        } else if (m.returnType == Integer.TYPE) {
                            0
                        } else {
                            null
                        }
                    }
                }
            } as SourceDataLine
    }

    private fun wav(
        rate: Float,
        channels: Int,
        vararg samples: Int,
    ): AudioInputStream {
        val bytes = pcm(*samples)
        return AudioInputStream(
            ByteArrayInputStream(bytes),
            AudioFormat(rate, 16, channels, true, false),
            (
                bytes.size /
                    (2 * channels)
            ).toLong(),
        )
    }

    @Test
    fun `playing from a second skips that many frames of each recording and sums the rest`() {
        val sink = Sink()
        val files = listOf(File("call.wav"), File("mic.wav"))
        val player =
            MeetingPlayer(
                open = { f -> if (f.name == "call.wav") wav(2f, 1, 1, 2, 3, 4, 5) else wav(2f, 1, 10, 20, 30, 40, 50) },
                line = { sink.line },
            )
        player.play("m", files, from = 1.0)
        assertTrue(sink.closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(33, 44, 55), samples(sink.written.toByteArray()))
        // The line closes a moment before the player says it has stopped.
        val end = generateSequence { player.state.value }.take(200).onEach { Thread.sleep(10) }.first { !it.playing }
        assertEquals("m", end.meetingId)
        assertFalse(end.playing)
        assertEquals(2.5, end.seconds)
    }

    @Test
    fun `a fragment plays from its second to its end and stops there`() {
        val sink = Sink()
        val player =
            MeetingPlayer(
                open = { f -> if (f.name == "call.wav") wav(2f, 1, 1, 2, 3, 4, 5) else wav(2f, 1, 10, 20, 30, 40, 50) },
                line = { sink.line },
            )
        player.play("m", listOf(File("call.wav"), File("mic.wav")), from = 0.5, until = 1.5)
        assertTrue(sink.closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(22, 33), samples(sink.written.toByteArray()))
        val end = generateSequence { player.state.value }.take(200).onEach { Thread.sleep(10) }.first { !it.playing }
        assertEquals(1.5, end.seconds)
    }

    @Test
    fun `an Ogg Opus recording opens at the second asked and is not skipped into again`() {
        val sink = Sink()
        val asked = mutableListOf<Double>()
        val player =
            MeetingPlayer(
                open = { wav(2f, 1, 1, 2, 3, 4, 5) },
                openOpus = { _, from ->
                    asked += from
                    wav(2f, 1, 30, 40, 50)
                },
                line = { sink.line },
            )
        player.play("m", listOf(File("call.wav"), File("mic.opus")), from = 1.0)
        assertTrue(sink.closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(1.0), asked)
        assertEquals(listOf(33, 44, 55), samples(sink.written.toByteArray()))
    }

    @Test
    fun `a recording at another rate is not summed in, and seeking moves without playing`() {
        val sink = Sink()
        val player =
            MeetingPlayer(
                open = { f -> if (f.name == "call.wav") wav(4f, 1, 1, 2) else wav(8f, 1, 100, 100) },
                line = { sink.line },
            )
        player.play("m", listOf(File("call.wav"), File("mic.wav")), from = 0.0)
        assertTrue(sink.closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(1, 2), samples(sink.written.toByteArray()))
        player.seek("m", 7.0)
        assertEquals(PlayerState("m", playing = false, seconds = 7.0), player.state.value)
    }

    /**
     * A line like a real device: a write takes its time, and an interrupt during it is swallowed, its flag
     * cleared — so a player that relies on the interrupt flag keeps writing (live test, 2026-11-14: a
     * click on a turn while playing left the old playback running beside the new one).
     */
    private class SlowLine {
        val writes =
            java.util.concurrent.atomic
                .AtomicInteger()
        val line: SourceDataLine =
            Proxy.newProxyInstance(
                SourceDataLine::class.java.classLoader,
                arrayOf(SourceDataLine::class.java),
            ) { _, m, args ->
                when (m.name) {
                    "write" -> {
                        writes.incrementAndGet()
                        try {
                            Thread.sleep(10)
                        } catch (_: InterruptedException) {
                            // swallowed, the flag cleared, as a blocking native write may do
                        }
                        args!![2] as Int
                    }

                    "isOpen", "isRunning", "isActive" -> {
                        true
                    }

                    else -> {
                        if (m.returnType == java.lang.Boolean.TYPE) {
                            false
                        } else if (m.returnType == Integer.TYPE) {
                            0
                        } else {
                            null
                        }
                    }
                }
            } as SourceDataLine
    }

    @Test
    fun `playing from another second stops the playback before it, even through a write that swallows the interrupt`() {
        val lines = mutableListOf<SlowLine>()
        val player =
            MeetingPlayer(
                open = { wav(1000f, 1, *IntArray(4_000_000) { 1 }) },
                line = { SlowLine().also { lines += it }.line },
            )

        // Each playback is waited for until it writes: on a slow machine the first one could still be
        // building its stream when the second began, stop before it had a line, and leave lines[0] to the
        // second one (CI, 2026-12-01).
        fun writing(n: Int) {
            val deadline = System.nanoTime() + 10_000_000_000
            while (!(lines.size > n && lines[n].writes.get() > 0)) {
                check(System.nanoTime() < deadline) { "playback $n never wrote" }
                Thread.sleep(5)
            }
        }
        player.play("m", listOf(File("call.wav")), from = 0.0)
        writing(0)
        player.play("m", listOf(File("call.wav")), from = 50.0)
        writing(1)
        val before = lines[0].writes.get()
        Thread.sleep(200)
        assertEquals(before, lines[0].writes.get(), "the first playback still writes")
        assertTrue(lines[1].writes.get() > 0)
        assertTrue(player.state.value.seconds >= 50.0, "the position is the first playback's: ${player.state.value}")
        player.close()
    }
}
