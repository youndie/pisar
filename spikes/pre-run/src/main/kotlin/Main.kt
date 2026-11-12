package pisar.prerun

import com.k2fsa.sherpa.onnx.FastClusteringConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarization
import com.k2fsa.sherpa.onnx.OfflineSpeakerDiarizationConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeakerSegmentationPyannoteModelConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import com.k2fsa.sherpa.onnx.WaveReader
import java.io.File

// B-34: the transcription candidates and the diarizer of research §1.2, run through the pinned
// runtime's Java API on public corpora. Two commands:
//
//   asr  --model parakeet|gigaam|whisper --lang ru|en --tsv FILE --audio DIR [--limit N] --out FILE.jsonl
//   diar --wav FILE --out FILE.rttm [--threshold T] [--speakers N]
//
// Each prints one summary line; the per-item results go to --out. Timings are wall clock around the
// decode alone; model loading is reported apart.

private val cache = File(System.getProperty("user.home"), ".cache/pisar-research")
private const val THREADS = 4

private fun Array<String>.opt(name: String): String? = indexOf(name).takeIf { it >= 0 }?.let { getOrNull(it + 1) }

private fun modelDir(prefix: String): File =
    File(cache, "models").listFiles()!!.single { it.isDirectory && it.name.contains(prefix) }

/** The int8 file of a part when the package has one: what the app would ship. */
private fun part(dir: File, kind: String): String {
    val all = dir.listFiles()!!.filter { it.name.endsWith(".onnx") && it.name.contains(kind) }
    return (all.firstOrNull { it.name.contains("int8") } ?: all.single()).absolutePath
}

private fun tokens(dir: File): String = dir.listFiles()!!.single { it.name.endsWith("tokens.txt") }.absolutePath

private fun recognizer(model: String, lang: String): OfflineRecognizer {
    val modelConfig = when (model) {
        "parakeet", "gigaam" -> {
            val dir = modelDir(if (model == "parakeet") "parakeet-tdt-0.6b-v3" else "giga-am-v3")
            OfflineModelConfig.builder()
                .setTransducer(
                    OfflineTransducerModelConfig.builder()
                        .setEncoder(part(dir, "encoder")).setDecoder(part(dir, "decoder")).setJoiner(part(dir, "joiner")).build(),
                ).setTokens(tokens(dir)).setModelType("nemo_transducer").setNumThreads(THREADS).build()
        }
        "whisper" -> {
            val dir = modelDir("whisper-turbo")
            OfflineModelConfig.builder()
                .setWhisper(
                    OfflineWhisperModelConfig.builder()
                        .setEncoder(part(dir, "encoder")).setDecoder(part(dir, "decoder")).setLanguage(lang).setTask("transcribe").build(),
                ).setTokens(tokens(dir)).setNumThreads(THREADS).build()
        }
        else -> error("unknown model $model")
    }
    return OfflineRecognizer(OfflineRecognizerConfig.builder().setOfflineModelConfig(modelConfig).setDecodingMethod("greedy_search").build())
}

private fun json(vararg pairs: Pair<String, Any?>): String =
    pairs.joinToString(",", "{", "}") { (k, v) ->
        "\"$k\":" + when (v) {
            null -> "null"
            is Number -> v.toString()
            else -> "\"" + v.toString().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\""
        }
    }

private fun asr(argv: Array<String>) {
    val model = argv.opt("--model")!!
    val lang = argv.opt("--lang")!!
    val limit = argv.opt("--limit")?.toInt() ?: Int.MAX_VALUE
    val audio = File(argv.opt("--audio")!!)
    // FLEURS: id, file, raw transcription, normalized transcription, …; one line per recording.
    val rows = File(argv.opt("--tsv")!!).readLines().map { it.split('\t') }.distinctBy { it[1] }.take(limit)
    val t0 = System.nanoTime()
    val rec = recognizer(model, lang)
    val loadMs = (System.nanoTime() - t0) / 1e6
    var audioSeconds = 0.0
    var decodeMs = 0.0
    File(argv.opt("--out")!!).printWriter().use { out ->
        for (row in rows) {
            val wav = audio.walk().firstOrNull { it.name == row[1] } ?: continue
            val wave = WaveReader(wav.absolutePath)
            val seconds = wave.samples.size.toDouble() / wave.sampleRate
            val stream = rec.createStream()
            val s0 = System.nanoTime()
            stream.acceptWaveform(wave.samples, wave.sampleRate)
            rec.decode(stream)
            val text = rec.getResult(stream).text
            val ms = (System.nanoTime() - s0) / 1e6
            stream.release()
            audioSeconds += seconds
            decodeMs += ms
            out.println(json("id" to row[1], "ref" to row[3], "hyp" to text, "seconds" to seconds, "ms" to ms))
        }
    }
    rec.release()
    println(json("model" to model, "lang" to lang, "items" to rows.size, "audio_s" to audioSeconds, "decode_ms" to decodeMs,
        "rtf" to decodeMs / 1000 / audioSeconds, "load_ms" to loadMs))
}

private fun diar(argv: Array<String>) {
    val wav = WaveReader(argv.opt("--wav")!!)
    val speakers = argv.opt("--speakers")?.toInt() ?: -1
    val threshold = argv.opt("--threshold")?.toFloat() ?: 0.5f
    val seg = modelDir("pyannote-segmentation-3-0")
    val config = OfflineSpeakerDiarizationConfig.builder()
        .setSegmentation(
            OfflineSpeakerSegmentationModelConfig.builder()
                .setPyannote(
                    OfflineSpeakerSegmentationPyannoteModelConfig.builder()
                        .setModel(if (argv.contains("--seg-float")) File(seg, "model.onnx").absolutePath else part(seg, "model")).build(),
                )
                .setNumThreads(THREADS).build(),
        ).setEmbedding(
            SpeakerEmbeddingExtractorConfig.builder()
                .setModel(File(cache, "models/" + (argv.opt("--embedding") ?: "3dspeaker_speech_campplus_sv_en_voxceleb_16k.onnx")).absolutePath)
                .setNumThreads(THREADS).build(),
        ).setClustering(FastClusteringConfig.builder().setNumClusters(speakers).setThreshold(threshold).build())
        .setMinDurationOn(0.3f).setMinDurationOff(0.5f).build()
    val diarizer = OfflineSpeakerDiarization(config)
    require(diarizer.sampleRate == wav.sampleRate) { "diarizer wants ${diarizer.sampleRate} Hz, the file is ${wav.sampleRate}" }
    val t0 = System.nanoTime()
    val segments = diarizer.process(wav.samples)
    val ms = (System.nanoTime() - t0) / 1e6
    val name = File(argv.opt("--wav")!!).nameWithoutExtension
    File(argv.opt("--out")!!).printWriter().use { out ->
        segments.forEach { s -> out.println("SPEAKER $name 1 %.3f %.3f <NA> <NA> spk%d <NA> <NA>".format(s.start, s.end - s.start, s.speaker)) }
    }
    diarizer.release()
    val seconds = wav.samples.size.toDouble() / wav.sampleRate
    println(json("wav" to name, "audio_s" to seconds, "process_ms" to ms, "rtf" to ms / 1000 / seconds,
        "speakers_found" to segments.map { it.speaker }.toSet().size, "segments" to segments.size, "threshold" to threshold, "speakers_given" to speakers,
        "embedding" to (argv.opt("--embedding") ?: "3dspeaker_speech_campplus_sv_en_voxceleb_16k.onnx"), "segmentation" to if (argv.contains("--seg-float")) "float" else "int8"))
}

fun main(argv: Array<String>) {
    when (argv.firstOrNull()) {
        "asr" -> asr(argv)
        "diar" -> diar(argv)
        else -> error("usage: asr … | diar …")
    }
}
