package io.github.youndie.pisar.pipeline

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File

/**
 * How far a recording has got, per stage of `Meeting_Processing`; [fraction] runs from 0 to 1, or is
 * [UNMEASURED] while a stage runs with no measure of its own yet.
 */
public fun interface Progress {
    public fun report(
        stage: PipelineStage,
        fraction: Double,
    )

    public companion object {
        /**
         * The diarizer's first pass, pyannote's segmentation, reports nothing: on a two-hour call it ran
         * for tens of minutes at 0 % (2026-11-14). Its count starts with the embeddings after it.
         */
        public const val UNMEASURED: Double = -1.0
    }
}

/**
 * A recording of B-14 becomes a transcript with speakers (B-17, B-18):
 *
 * 1. each channel is cut where it has speech ([SpeechRegions]) and each piece is recognized, its words
 *    placed on the call's clock;
 * 2. the microphone's pieces that are the call heard through the loudspeakers are dropped;
 * 3. the call channel is diarized into voices, with the setup sheet's expected participants as the
 *    number of voices when there are any;
 * 4. the microphone is the owner (research D9), and the call's words go to the voices whose turns they
 *    fall in, a piece split where the voice changes.
 *
 * The result is written beside the audio as `transcript.json`. Without a [diarizer] the call's segments
 * carry no speaker.
 *
 * A region the live layer already recognized during the call ([LivePiece.FILE], B-78) is not recognized
 * again: the same frames of the same channel through the same model give the same text (B-77). Any region
 * the two cuts placed differently is recognized here, so the transcript is the one this pipeline would
 * make without a live layer.
 */
public class TranscriptionPipeline(
    private val recognizer: Recognizer,
    private val diarizer: Diarizer? = null,
    private val nanos: () -> Long = System::nanoTime,
    private val mergeDistance: Double = Attribution.MERGE_DISTANCE,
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
            val live =
                LivePiece
                    .read(recording)
                    .filter { it.model == recognizer.model }
                    .associateBy { Triple(it.channel, it.firstFrame, it.endFrame) }
            val (pieces, speech, reused) = recognize(channels, offsets, progress, live)
            val recognized = nanos()
            val call = pieces.filter { it.channel == Channel.Call }
            val callWav = channels.firstOrNull { it.first == Channel.Call }?.second
            val micWav = channels.firstOrNull { it.first == Channel.Microphone }?.second
            val levels =
                if (callWav != null && micWav != null) {
                    LevelEcho(callWav, micWav, offsets[Channel.Microphone] ?: 0.0)
                } else {
                    null
                }
            val (microphone, echoes) =
                Attribution.withoutEcho(
                    pieces.filter { it.channel == Channel.Microphone },
                    call,
                    levels?.let { l -> { p: Piece -> l.correlation(p.start, p.end) } },
                )
            val turns: List<VoiceTurn>
            val voices: List<Voice>
            if (diarizer != null && callWav != null && call.isNotEmpty()) {
                val samples = Resampler.toRate(callWav)
                progress.report(PipelineStage.Diarization, Progress.UNMEASURED)
                // The expected participants' count is not given to the clusterer: told two, it gave one of
                // the two places to a two-second crumb and put host and guest together (B-06, 2026-11-14).
                // The threshold separates them; the crumbs are folded in after, and the clusters one person
                // was split into are merged back by their own embeddings.
                val found = diarizer.diarize(samples, null) { progress.report(PipelineStage.Diarization, it) }
                val embed = { own: List<Turn> -> embedding(own.map { VoiceTurn("", it.start, it.end) }, samples) }
                turns =
                    Attribution.name(
                        Attribution.mergeVoices(Attribution.foldCrumbs(found, embed), mergeDistance, embed),
                    )
                voices = voices(turns, samples)
                progress.report(PipelineStage.Diarization, 1.0)
            } else {
                turns = emptyList()
                voices = emptyList()
            }
            val diarized = nanos()
            val segments =
                microphone.map { TranscriptSegment(it.channel, it.start, it.end, it.text, TranscriptSegment.ME) } +
                    call.flatMap { Attribution.split(it, turns) }
            val transcript =
                Transcript(
                    model = recognizer.model,
                    audioSeconds = channels.maxOf { it.second.seconds },
                    speechSeconds = speech,
                    wallSeconds = (nanos() - started) / 1e9,
                    segments = segments.sortedBy { it.start },
                    diarizer = diarizer?.takeIf { turns.isNotEmpty() }?.model,
                    voices = voices,
                    turns = turns,
                    echoDropped = echoes,
                    liveReused = reused,
                    stageSeconds =
                        buildMap {
                            put(PipelineStage.Transcription, (recognized - started) / 1e9)
                            if (turns.isNotEmpty()) put(PipelineStage.Diarization, (diarized - recognized) / 1e9)
                        },
                )
            recording.resolve(TRANSCRIPT).writeText(json.encodeToString(Transcript.serializer(), transcript) + "\n")
            return transcript
        } finally {
            channels.forEach { it.second.close() }
        }
    }

    /**
     * Every channel's pieces, recognized; the speech they cover, both channels together; how many regions
     * were taken from [live] instead of being recognized.
     */
    private fun recognize(
        channels: List<Pair<Channel, PcmWav>>,
        offsets: Map<Channel, Double>,
        progress: Progress,
        live: Map<Triple<Channel, Int, Int>, LivePiece>,
    ): Triple<List<Piece>, Double, Int> {
        val frame = { wav: PcmWav -> (wav.sampleRate * SpeechRegions.FRAME_SECONDS).toInt() }
        val seconds = { wav: PcmWav, frames: Int -> frames.toDouble() * frame(wav) / wav.sampleRate }
        val cut = channels.map { (channel, wav) -> Triple(channel, wav, regions(wav)) }
        val speech = cut.sumOf { (_, wav, regions) -> regions.sumOf { seconds(wav, it.length) } }
        var done = 0.0
        progress.report(PipelineStage.Transcription, 0.0)
        val pieces = mutableListOf<Piece>()
        var reused = 0
        for ((channel, wav, regions) in cut) {
            val offset = offsets[channel] ?: 0.0
            for (region in regions) {
                val from = seconds(wav, region.first)
                val to = seconds(wav, region.end)
                val heard =
                    live[Triple(channel, region.first, region.end)]?.recognized?.also { reused++ }
                        ?: recognizer.recognize(
                            wav.mono(region.first.toLong() * frame(wav), region.length * frame(wav)),
                            wav.sampleRate,
                        )
                val words =
                    heard.words(to - from).map {
                        Word(
                            it.text,
                            offset + from + it.start.coerceIn(0.0, to - from),
                            offset + from + it.end.coerceIn(0.0, to - from),
                        )
                    }
                if (words.isNotEmpty()) {
                    pieces +=
                        Piece(channel, words.first().start, maxOf(words.first().start, words.last().end), words)
                }
                done += to - from
                progress.report(PipelineStage.Transcription, if (speech > 0) (done / speech).coerceAtMost(1.0) else 1.0)
            }
        }
        progress.report(PipelineStage.Transcription, 1.0)
        return Triple(pieces, speech, reused)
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

    /** Each voice with an embedding from its longest turns, up to [EMBED_SECONDS] of them. */
    private fun voices(
        turns: List<VoiceTurn>,
        samples: FloatArray,
    ): List<Voice> =
        turns
            .groupBy { it.voice }
            .map { (id, own) ->
                Voice(id, own.sumOf { it.end - it.start }, embedding(own, samples)?.toList().orEmpty())
            }

    /** The embedding of [own]'s longest turns, up to [EMBED_SECONDS]; null under a second of speech. */
    private fun embedding(
        own: List<VoiceTurn>,
        samples: FloatArray,
    ): FloatArray? {
        val rate = Resampler.DIARIZER_RATE
        val pieces = mutableListOf<FloatArray>()
        var total = 0
        for (t in own.sortedByDescending { it.end - it.start }) {
            if (total >= EMBED_SECONDS * rate) break
            val from = (t.start * rate).toInt().coerceIn(0, samples.size)
            val to = (t.end * rate).toInt().coerceIn(from, samples.size)
            pieces += samples.copyOfRange(from, minOf(to, from + EMBED_SECONDS * rate - total))
            total += pieces.last().size
        }
        if (total < rate) return null
        val audio = FloatArray(total)
        var at = 0
        for (piece in pieces) {
            piece.copyInto(audio, at)
            at += piece.size
        }
        return diarizer!!.embed(audio)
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
        private const val EMBED_SECONDS = 20

        // Every field is written, a missing speaker as null: a reader of the file should not need the defaults.
        private val json = Json { encodeDefaults = true }
    }
}
