package io.github.youndie.pisar.pipeline

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A processed recording's channels moved from WAV to Ogg Opus at [OggOpus.BITRATE] (B-55): two hours of a
 * call, 2 GB as WAV, are 170 MB so. The recorder keeps writing WAV — a file it appends to as the call goes,
 * which the pipeline reads — and a recording is compressed only once it is a meeting, so a recording that
 * failed to process keeps its WAV for the retry.
 */
public object RecordingCompression {
    /** Whether [recording] still holds a channel as WAV that [compress] would take. */
    public fun pending(recording: File): Boolean = Channel.entries.any { OggOpus.canEncode(recording.resolve(it.file)) }

    /**
     * Each channel's WAV in [recording] encoded beside it, checked whole, and only then deleted; [moved] is
     * told each channel's new file between the two, so whoever lists the audio follows it before the WAV
     * goes. A WAV Opus does not take (a rate it has no mode for) is left as it is. Running it again after
     * an interruption finishes what is left.
     */
    public fun compress(
        recording: File,
        moved: (Channel, File) -> Unit = { _, _ -> },
    ) {
        for (channel in Channel.entries) {
            val wav = recording.resolve(channel.file)
            if (!OggOpus.canEncode(wav)) continue
            val opus = recording.resolve(channel.compressed)
            val part = recording.resolve(channel.compressed + ".part")
            try {
                val frames = OggOpus.encode(wav, part)
                val rate = PcmWav(wav).use { it.sampleRate }
                val back = OggOpusReader(part).use { it.frames }
                if (back !=
                    frames * (OggOpus.RATE / rate)
                ) {
                    throw IOException("$part holds $back samples, not ${frames * (OggOpus.RATE / rate)}")
                }
                Files.move(
                    part.toPath(),
                    opus.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } finally {
                part.delete()
            }
            moved(channel, opus)
            if (!wav.delete()) throw IOException("could not delete $wav")
        }
    }
}
