package io.github.youndie.pisar.pipeline

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File

/**
 * What a recognizer heard in one piece of audio; times are seconds from the piece's start. [tokens] are
 * the model's pieces of words, a leading space starting a word, as Parakeet gives them through
 * sherpa-onnx; with [tokenStarts] and [tokenDurations] they place each word in time. A model that gives
 * no times leaves them empty.
 */
public data class Recognized(
    val text: String,
    val tokens: List<String> = emptyList(),
    val tokenStarts: List<Float> = emptyList(),
    val tokenDurations: List<Float> = emptyList(),
) {
    /**
     * The words, each with its start and end. Without token times the whole text is one word spanning
     * [length] seconds, so a piece is never lost for want of times.
     */
    public fun words(length: Double): List<Word> {
        if (tokens.isEmpty() || tokens.size != tokenStarts.size) {
            return if (text.isBlank()) emptyList() else listOf(Word(text, 0.0, length))
        }
        val words = mutableListOf<Word>()
        for (i in tokens.indices) {
            val token = tokens[i]
            val start = tokenStarts[i].toDouble()
            val end = start + (tokenDurations.getOrNull(i)?.toDouble() ?: 0.0)
            val last = words.lastOrNull()
            if (last == null || token.startsWith(" ")) {
                words += Word(token.trim(), start, end)
            } else {
                words[words.size - 1] = Word(last.text + token, last.start, maxOf(last.end, end))
            }
        }
        return words.filter { it.text.isNotBlank() }
    }
}

/** One word, in seconds from the start of whatever it was cut from. */
public data class Word(
    val text: String,
    val start: Double,
    val end: Double,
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
            return Recognized(
                text = result.text.trim(),
                tokens = result.tokens?.toList().orEmpty(),
                tokenStarts = result.timestamps?.toList().orEmpty(),
                tokenDurations = result.durations?.toList().orEmpty(),
            )
        } finally {
            stream.release()
        }
    }

    override fun close() {
        recognizer.release()
    }
}
