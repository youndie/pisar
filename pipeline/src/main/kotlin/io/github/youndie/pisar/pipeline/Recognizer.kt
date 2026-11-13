package io.github.youndie.pisar.pipeline

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File

/** What a recognizer heard in one piece of audio; times are seconds from the piece's start. */
public data class Recognized(
    val text: String,
    /** When each token starts; empty when the model gives no times. */
    val tokenStarts: List<Float> = emptyList(),
)

/** Speech to text for one piece of audio at a time: Parakeet, or a fake in tests. */
public interface Recognizer : AutoCloseable {
    /** Which model this is, as the transcript records it. */
    public val model: String

    /** [samples] are mono floats in ±1 at [sampleRate]; the runtime resamples what is not 16 kHz. */
    public fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ): Recognized
}

/**
 * Parakeet TDT 0.6B v3 through sherpa-onnx's Java API (research §1.2, consequences 1 and 6): one model
 * for Russian and English, no language router. [directory] is the model package as [ModelStore] installs it.
 */
public class ParakeetRecognizer(
    directory: File,
    threads: Int = 4,
) : Recognizer {
    override val model: String = ModelManifest.parakeetV3.id

    private val recognizer: OfflineRecognizer

    init {
        fun part(name: String) = directory.resolve(name).also { require(it.isFile) { "$it is missing" } }.absolutePath
        val config =
            OfflineModelConfig
                .builder()
                .setTransducer(
                    OfflineTransducerModelConfig
                        .builder()
                        .setEncoder(part("encoder.int8.onnx"))
                        .setDecoder(part("decoder.int8.onnx"))
                        .setJoiner(part("joiner.int8.onnx"))
                        .build(),
                ).setTokens(part("tokens.txt"))
                .setModelType("nemo_transducer")
                .setNumThreads(threads)
                .setDebug(false)
                .build()
        recognizer =
            OfflineRecognizer(
                OfflineRecognizerConfig
                    .builder()
                    .setOfflineModelConfig(config)
                    .setDecodingMethod("greedy_search")
                    .build(),
            )
    }

    override fun recognize(
        samples: FloatArray,
        sampleRate: Int,
    ): Recognized {
        val stream = recognizer.createStream()
        try {
            stream.acceptWaveform(samples, sampleRate)
            recognizer.decode(stream)
            val result = recognizer.getResult(stream)
            return Recognized(result.text.trim(), result.timestamps?.toList().orEmpty())
        } finally {
            stream.release()
        }
    }

    override fun close() {
        recognizer.release()
    }
}
