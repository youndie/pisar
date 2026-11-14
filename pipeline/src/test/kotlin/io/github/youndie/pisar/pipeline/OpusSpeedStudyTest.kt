package io.github.youndie.pisar.pipeline

import java.io.File
import kotlin.test.Test

/**
 * B-55's measurement, run by hand on a real recording: how long Concentus takes to encode a channel,
 * to decode it whole, and to seek near its end. `OPUS_STUDY_WAV=<wav> OPUS_STUDY_OUT=<dir>`.
 */
class OpusSpeedStudyTest {
    @Test
    fun study() {
        val wav = File(System.getenv("OPUS_STUDY_WAV") ?: return)
        val out = File(System.getenv("OPUS_STUDY_OUT")).resolve(wav.nameWithoutExtension + ".opus")
        var t = System.nanoTime()
        val frames = OggOpus.encode(wav, out)
        val encode = (System.nanoTime() - t) / 1e9
        t = System.nanoTime()
        var decoded = 0L
        OggOpusReader(out).use { r -> generateSequence { r.read() }.forEach { decoded += it.size / r.channels } }
        val decode = (System.nanoTime() - t) / 1e9
        t = System.nanoTime()
        val seekTo =
            OggOpusReader(out).use { r ->
                r.seek(r.seconds - 60)
                r.read()!!.size
            }
        val seek = (System.nanoTime() - t) / 1e9
        println(
            "STUDY ${wav.name}: ${wav.length()} bytes -> ${out.length()} bytes; frames $frames, decoded $decoded; " +
                "encode ${"%.1f".format(
                    encode,
                )} s, decode ${"%.1f".format(decode)} s, open+seek ${"%.3f".format(seek)} s ($seekTo)",
        )
    }
}
