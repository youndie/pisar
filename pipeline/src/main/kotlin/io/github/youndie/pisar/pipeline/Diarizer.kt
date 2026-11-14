package io.github.youndie.pisar.pipeline

import com.k2fsa.sherpa.onnx.FastClusteringConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarization
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarizationConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationPyannoteModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import java.io.File

/** One stretch of one cluster's speech; [speaker] is the diarizer's own number, meaningful in one call. */
public data class Turn(
    val start: Double,
    val end: Double,
    val speaker: Int,
)

/** Who speaks when on one channel at 16 kHz: pyannote and an embedding behind sherpa-onnx, or a fake in tests. */
public interface Diarizer : AutoCloseable {
    /** Which models these are, as the transcript records them. */
    public val model: String

    /**
     * The turns of [samples] at 16 kHz. [speakers], when known, is the number of clusters; otherwise the
     * diarizer finds it by its threshold. [progress] runs from 0 to 1.
     */
    public fun diarize(
        samples: FloatArray,
        speakers: Int?,
        progress: (Double) -> Unit = {},
    ): List<Turn>

    /** A voice's embedding from some of its speech at 16 kHz: what a profile is made of (B-19). */
    public fun embed(samples: FloatArray): FloatArray
}

/**
 * pyannote segmentation 3.0 and a speaker embedding — [embeddingPackage], TitaNet small by default — with
 * fast clustering (research §1.2, consequence 7). [threshold] is a cosine distance: clusters nearer than it
 * merge, and its scale is the embedding's own. With WeSpeaker the pre-run's 0.9, tuned on one AMI meeting,
 * merged a podcast's host and guest, and 0.4 separated them; with TitaNet 0.6 did the same, both with
 * crumbs left to fold and, on a long call, one person split into several clusters (B-06, 2026-11-14).
 */
public class SherpaDiarizer(
    segmentation: File,
    embedding: File,
    embeddingPackage: ModelPackage = ModelManifest.speakerEmbedding,
    private val threshold: Float = THRESHOLD,
    private val threads: Int = 4,
) : Diarizer {
    override val model: String = "${ModelManifest.pyannoteSegmentation.id}+${embeddingPackage.id}"

    private val segmentationModel = segmentation.also { require(it.isFile) { "$it is missing" } }.absolutePath
    private val embeddingModel = embedding.also { require(it.isFile) { "$it is missing" } }.absolutePath
    private val extractor =
        SpeakerEmbeddingExtractor(
            SpeakerEmbeddingExtractorConfig
                .builder()
                .setModel(embeddingModel)
                .setNumThreads(threads)
                .build(),
        )

    override fun diarize(
        samples: FloatArray,
        speakers: Int?,
        progress: (Double) -> Unit,
    ): List<Turn> {
        val config =
            OfflineSpeakerDiarizationConfig
                .builder()
                .setSegmentation(
                    OfflineSpeakerSegmentationModelConfig
                        .builder()
                        .setPyannote(
                            OfflineSpeakerSegmentationPyannoteModelConfig.builder().setModel(segmentationModel).build(),
                        ).setNumThreads(threads)
                        .build(),
                ).setEmbedding(
                    SpeakerEmbeddingExtractorConfig
                        .builder()
                        .setModel(embeddingModel)
                        .setNumThreads(threads)
                        .build(),
                ).setClustering(
                    FastClusteringConfig
                        .builder()
                        .setNumClusters(speakers ?: -1)
                        .setThreshold(threshold)
                        .build(),
                ).setMinDurationOn(0.3f)
                .setMinDurationOff(0.5f)
                .build()
        val diarizer = OfflineSpeakerDiarization(config)
        try {
            check(diarizer.sampleRate == Resampler.DIARIZER_RATE) { "the diarizer wants ${diarizer.sampleRate} Hz" }
            val segments =
                diarizer.processWithCallback(samples) { done, total, _ ->
                    if (total > 0) progress(done.toDouble() / total)
                    0
                }
            return segments.map { Turn(it.start.toDouble(), it.end.toDouble(), it.speaker) }
        } finally {
            diarizer.release()
        }
    }

    override fun embed(samples: FloatArray): FloatArray {
        val stream = extractor.createStream()
        try {
            stream.acceptWaveform(samples, Resampler.DIARIZER_RATE)
            stream.inputFinished()
            check(extractor.isReady(stream)) { "too little speech for an embedding: ${samples.size} samples" }
            return extractor.compute(stream)
        } finally {
            stream.release()
        }
    }

    override fun close() {
        extractor.release()
    }
}

/**
 * [SherpaDiarizer]'s cosine distance under which clusters merge, for TitaNet small: on the hand-marked
 * excerpt 0.4–0.6 kept host and guest apart, 96 % and 100 % of each on one cluster (B-06, 2026-11-14).
 */
public const val THRESHOLD: Float = 0.6f

/** WeSpeaker ResNet34-LM's: 0.4 separated the same two on the same excerpt, 98 % and 100 %. */
public const val WESPEAKER_THRESHOLD: Float = 0.4f
