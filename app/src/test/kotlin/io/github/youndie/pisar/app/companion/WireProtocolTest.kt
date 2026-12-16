package io.github.youndie.pisar.app.companion

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// The app's half of the cross-check (endpoint-companion-protocol): it writes
// protocol/fixtures/app-to-companion.bin, which the companion's tests read, and it reads
// companion-to-app.bin, which the companion's encoder writes. PISAR_WRITE_FIXTURES=1 rewrites this
// side's file instead of comparing with it.
class WireProtocolTest {
    private val fixtures = File(System.getProperty("user.dir")).parentFile.resolve("protocol/fixtures")

    private val appStream: List<WireFrame> =
        listOf(
            WireFrame.Control(ControlMessage.hello()),
            WireFrame.Control(ControlMessage.listSources(id = 1)),
            WireFrame.Control(ControlMessage.start(id = 2, source = "app:us.zoom.xos")),
            WireFrame.Control(ControlMessage.stop(id = 3)),
            WireFrame.Control(ControlMessage.listInputs(id = 4)),
            WireFrame.Control(ControlMessage.monitor(id = 5, microphone = "AppleUSBAudioEngine:Jabra")),
            WireFrame.Control(ControlMessage.checkPermissions(id = 6)),
            WireFrame.Control(ControlMessage.requestPermission(id = 7, permission = "systemAudio")),
        )

    private val companionStream: List<WireFrame> =
        listOf(
            WireFrame.Control(ControlMessage.companionHello()),
            WireFrame.Control(
                ControlMessage.sources(
                    id = 1,
                    listOf(
                        ControlMessage.Source("system", "All system sound"),
                        ControlMessage.Source("app:us.zoom.xos", "zoom.us", "us.zoom.xos"),
                    ),
                ),
            ),
            WireFrame.Control(ControlMessage.started(id = 2)),
            WireFrame.Audio(
                AudioFrame(
                    AudioFrame.Channel.Call,
                    48_000,
                    2,
                    0,
                    1_000_000_000,
                    floatArrayOf(0f, 0.25f, -0.25f, 0.5f, -0.5f, 1f, -1f, 0.125f),
                ),
            ),
            WireFrame.Audio(
                AudioFrame(
                    AudioFrame.Channel.Microphone,
                    48_000,
                    1,
                    0,
                    1_000_000_000,
                    floatArrayOf(0.1f, 0.2f, 0.3f, 0.4f),
                ),
            ),
            WireFrame.Control(ControlMessage.silent(channel = "call", flatSinceNanos = 2_000_000_000)),
            WireFrame.Control(ControlMessage.error(code = "capture_failed", message = "the tap delivered nothing")),
            WireFrame.Control(ControlMessage.stopped(id = 3)),
            WireFrame.Control(
                ControlMessage.inputs(
                    id = 4,
                    listOf(
                        ControlMessage.Input("BuiltInMicrophoneDevice", "MacBook Pro Microphone", isDefault = true),
                        ControlMessage.Input("AppleUSBAudioEngine:Jabra", "Jabra Evolve2"),
                    ),
                ),
            ),
            WireFrame.Control(ControlMessage.monitoring(id = 5)),
            WireFrame.Control(ControlMessage.level(channel = "microphone", peak = 0.5f)),
            WireFrame.Control(ControlMessage.micReleased()),
            WireFrame.Control(ControlMessage.micTaken()),
            WireFrame.Control(ControlMessage.permissions(id = 6, ControlMessage.Grants("granted", "undetermined"))),
        )

    private fun List<WireFrame>.bytes(): ByteArray = fold(ByteArray(0)) { acc, frame -> acc + frame.encoded() }

    @Test
    fun `the app writes the recorded stream`() {
        val file = fixtures.resolve("app-to-companion.bin")
        if (System.getenv("PISAR_WRITE_FIXTURES") == "1") {
            fixtures.mkdirs()
            file.writeBytes(appStream.bytes())
        }
        assertContentEquals(file.readBytes(), appStream.bytes())
    }

    @Test
    fun `the app reads what the companion wrote`() {
        val frames = WireReader().feed(fixtures.resolve("companion-to-app.bin").readBytes())
        assertEquals(companionStream, frames)
    }

    @Test
    fun `frames split at every byte still arrive whole`() {
        val reader = WireReader()
        val frames = companionStream.bytes().flatMap { reader.feed(byteArrayOf(it)) }
        assertEquals(companionStream, frames)
    }

    @Test
    fun `a frame of length zero stops the reader`() {
        assertFailsWith<WireException> { WireReader().feed(byteArrayOf(0, 0, 0, 0, 1)) }
    }

    @Test
    fun `a frame above 16 MiB stops the reader`() {
        val length =
            ByteBuffer
                .allocate(4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(WireFrame.MAX_LENGTH + 1)
                .array()
        assertFailsWith<WireException> { WireReader().feed(length) }
    }

    @Test
    fun `an unknown kind stops the reader`() {
        assertFailsWith<WireException> { WireReader().feed(byteArrayOf(2, 0, 0, 0, 9, 0)) }
    }

    @Test
    fun `a newer minor version's unknown field is ignored`() {
        val payload = """{"type":"started","id":7,"future":"field"}""".encodeToByteArray()
        val frame =
            ByteBuffer
                .allocate(
                    5 + payload.size,
                ).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(payload.size + 1)
                .put(1)
                .put(payload)
                .array()
        assertEquals(listOf<WireFrame>(WireFrame.Control(ControlMessage.started(id = 7))), WireReader().feed(frame))
    }

    @Test
    fun `majors decide whether two ends can talk`() {
        assertEquals(true, ProtocolVersion(0, 1).isCompatibleWith(ProtocolVersion(0, 2)))
        assertEquals(false, ProtocolVersion(0, 1).isCompatibleWith(ProtocolVersion(1, 0)))
        assertEquals(ProtocolVersion(0, 1), ProtocolVersion.parse("0.1"))
        assertEquals(null, ProtocolVersion.parse("one"))
    }
}
