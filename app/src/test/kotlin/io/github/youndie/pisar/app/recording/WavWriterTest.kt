package io.github.youndie.pisar.app.recording

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class WavWriterTest {
    @Test
    fun `the header describes 16-bit PCM and the data written`() {
        val file = Files.createTempFile("pisar", ".wav").toFile()
        WavWriter(file, 48_000, 2).use {
            it.write(floatArrayOf(1f, -1f, 0.5f, 2f))
            it.writeSilence(3)
        }
        val b = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(file.readBytes(), 0, 4))
        assertEquals(36 + 20, b.getInt(4))
        assertEquals(1, b.getShort(20).toInt()) // PCM
        assertEquals(2, b.getShort(22).toInt())
        assertEquals(48_000, b.getInt(24))
        assertEquals(48_000 * 4, b.getInt(28))
        assertEquals(16, b.getShort(34).toInt())
        assertEquals(20, b.getInt(40)) // 2 frames + 3 silent, 4 bytes each
        assertEquals(Short.MAX_VALUE, b.getShort(44))
        assertEquals((-Short.MAX_VALUE).toShort(), b.getShort(46))
        assertEquals(Short.MAX_VALUE, b.getShort(50)) // 2.0 clamped
        assertEquals(0, b.getShort(62).toInt())
    }
}
