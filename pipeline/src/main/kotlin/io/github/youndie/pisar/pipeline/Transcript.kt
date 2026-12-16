package io.github.youndie.pisar.pipeline

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The two channels of a recording (B-14): the call's audio, and the owner's microphone. [file] is the WAV
 * the recorder writes, [compressed] the Ogg Opus file a processed recording keeps instead (B-55), [key]
 * the name the store and the transcript give the channel.
 */
@Serializable
public enum class Channel(
    internal val file: String,
    internal val compressed: String,
    public val key: String,
) {
    @SerialName("call")
    Call("call.wav", "call.opus", "call"),

    @SerialName("microphone")
    Microphone("mic.wav", "mic.opus", "microphone"),
}

/**
 * One stretch of one speaker's speech; times are seconds from the call channel's first sample.
 * [speaker] is [ME] on the microphone, a voice's id on the call — `voice-1` for the first voice heard —
 * or null where nobody was diarized.
 */
@Serializable
public data class TranscriptSegment(
    val channel: Channel,
    val start: Double,
    val end: Double,
    val text: String,
    val speaker: String? = null,
) {
    public companion object {
        /** The owner: the microphone channel, by construction (research D9). */
        public const val ME: String = "me"
    }
}

/**
 * A voice: one cluster of the call channel in this meeting, unnamed until somebody names it. Not a
 * participant (a named person) and not a profile (a voice carried across meetings, B-19) — the three
 * words stay apart. [embedding] is taken from its longest turns, for B-19 to match.
 */
@Serializable
public data class Voice(
    val id: String,
    val seconds: Double,
    val embedding: List<Float>,
)

/** A diarized turn of a voice, kept as the diarizer gave it: what attribution was made from. */
@Serializable
public data class VoiceTurn(
    val voice: String,
    val start: Double,
    val end: Double,
)

/** A recording's transcript, as `transcript.json` holds it. */
@Serializable
public data class Transcript(
    val model: String,
    /** The longer channel's length: the call's duration. */
    val audioSeconds: Double,
    /** Speech found and transcribed, both channels together. */
    val speechSeconds: Double,
    /** Wall time of the whole pass, reading, cutting and diarizing included. */
    val wallSeconds: Double,
    val segments: List<TranscriptSegment>,
    /** The diarizer, when the call channel was diarized. */
    val diarizer: String? = null,
    /** The voices of the call channel, in the order they were first heard. */
    val voices: List<Voice> = emptyList(),
    val turns: List<VoiceTurn> = emptyList(),
    /** Microphone pieces dropped as the call heard through the loudspeakers (research risk 4). */
    val echoDropped: Int = 0,
    /** Regions whose text the live layer recognized during the call and this pass kept (B-78). */
    val liveReused: Int = 0,
    /** Wall time per stage that ran. */
    val stageSeconds: Map<PipelineStage, Double> = emptyMap(),
)
