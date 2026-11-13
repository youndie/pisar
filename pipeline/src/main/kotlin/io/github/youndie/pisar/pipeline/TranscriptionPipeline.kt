package io.github.youndie.pisar.pipeline

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File

/** The two channels of a recording (B-14): the call's audio, and the owner's microphone. */
@Serializable
public enum class Channel(
    internal val file: String,
) {
    @SerialName("call")
    Call("call.wav"),

    @SerialName("microphone")
    Microphone("mic.wav"),
}

/** One stretch of speech on one channel; times are seconds from the call channel's first sample. */
@Serializable
public data class TranscriptSegment(
    val channel: Channel,
    val start: Double,
    val end: Double,
    val text: String,
)

/** A recording's transcript, as `transcript.json` holds it. */
@Serializable
public data class Transcript(
    val model: String,
    /** The longer channel's length: the call's duration. */
    val audioSeconds: Double,
    /** Speech found and transcribed, both channels together. */
    val speechSeconds: Double,
    /** Wall time of the whole pass, reading and cutting included. */
    val wallSeconds: Double,
    val segments: List<TranscriptSegment>,
)

/** How far a recording has got, per stage of `Meeting_Processing`; [fraction] runs from 0 to 1. */
public fun interface Progress {
    public fun report(
        stage: PipelineStage,
        fraction: Double,
    )
}

/**
 * A recording of B-14 becomes a transcript (B-17): each channel is cut where it has speech
 * ([SpeechRegions]), each piece is recognized on its own, and the pieces are segments with the time they
 * start and end on the call's clock. The result is written beside the audio as `transcript.json`.
 *
 * The channels are transcribed apart: the microphone is the owner by construction (research D9), and
 * that attribution costs nothing here and cannot be recovered from a mix.
 */
public class TranscriptionPipeline(
    private val recognizer: Recognizer,
    private val nanos: () -> Long = System::nanoTime,
) {
    public fun transcribe(
        recording: File,
        progress: Progress = Progress { _, _ -> },
    ): Transcript {
        val started = nanos()
        val offsets = offsets(recording)
        val channels =
            Channel.entries.mapNotNull { channel ->
                recording.resolve(channel.file).takeIf { it.isFile }?.let { channel to PcmWav(it) }
            }
        require(channels.isNotEmpty()) { "$recording holds neither call.wav nor mic.wav" }
        try {
            val cut = channels.map { (channel, wav) -> Triple(channel, wav, regions(wav)) }
            val frame = { wav: PcmWav -> (wav.sampleRate * SpeechRegions.FRAME_SECONDS).toInt() }
            val seconds = { wav: PcmWav, frames: Int -> frames.toDouble() * frame(wav) / wav.sampleRate }
            val speech = cut.sumOf { (_, wav, regions) -> regions.sumOf { seconds(wav, it.length) } }
            var done = 0.0
            progress.report(PipelineStage.Transcription, 0.0)
            val segments = mutableListOf<TranscriptSegment>()
            for ((channel, wav, regions) in cut) {
                val offset = offsets[channel] ?: 0.0
                for (region in regions) {
                    val samples = wav.mono(region.first.toLong() * frame(wav), region.length * frame(wav))
                    val heard = recognizer.recognize(samples, wav.sampleRate)
                    val from = seconds(wav, region.first)
                    val to = seconds(wav, region.end)
                    if (heard.text.isNotBlank()) {
                        val lead = (heard.tokenStarts.firstOrNull()?.toDouble() ?: 0.0).coerceIn(0.0, to - from)
                        segments += TranscriptSegment(channel, offset + from + lead, offset + to, heard.text)
                    }
                    done += to - from
                    progress.report(
                        PipelineStage.Transcription,
                        if (speech >
                            0
                        ) {
                            (done / speech).coerceAtMost(1.0)
                        } else {
                            1.0
                        },
                    )
                }
            }
            progress.report(PipelineStage.Transcription, 1.0)
            val transcript =
                Transcript(
                    model = recognizer.model,
                    audioSeconds = channels.maxOf { it.second.seconds },
                    speechSeconds = speech,
                    wallSeconds = (nanos() - started) / 1e9,
                    segments = segments.sortedBy { it.start },
                )
            recording.resolve(TRANSCRIPT).writeText(json.encodeToString(Transcript.serializer(), transcript) + "\n")
            return transcript
        } finally {
            channels.forEach { it.second.close() }
        }
    }

    /** The channel's levels, read in blocks of whole frames so an hour never sits in memory. */
    private fun regions(wav: PcmWav): List<Region> {
        val frame = (wav.sampleRate * SpeechRegions.FRAME_SECONDS).toInt()
        val block = frame * BLOCK_FRAMES
        val levels = FloatArray((wav.frames / frame).toInt())
        var at = 0L
        var next = 0
        while (next < levels.size) {
            val chunk = SpeechRegions.levels(wav.mono(at, block), wav.sampleRate)
            chunk.copyInto(levels, next, 0, minOf(chunk.size, levels.size - next))
            next += chunk.size
            at += block
            if (chunk.isEmpty()) break
        }
        return SpeechRegions.regions(levels)
    }

    /**
     * Where each channel's first sample is on the call's clock. The recorder writes each channel's first
     * host time into `end.json`; a recording without it is taken as starting together.
     */
    private fun offsets(recording: File): Map<Channel, Double> {
        val end = recording.resolve("end.json").takeIf { it.isFile } ?: return emptyMap()
        val first =
            json.parseToJsonElement(end.readText()).jsonObject["firstHostTimeNanos"]?.jsonObject ?: return emptyMap()
        val call = first["call"]?.jsonPrimitive?.long ?: return emptyMap()
        val microphone = first["microphone"]?.jsonPrimitive?.long ?: return emptyMap()
        return mapOf(Channel.Call to 0.0, Channel.Microphone to (microphone - call) / 1e9)
    }

    public companion object {
        public const val TRANSCRIPT: String = "transcript.json"
        private const val BLOCK_FRAMES = 1000
        private val json = Json { prettyPrint = false }
    }
}
