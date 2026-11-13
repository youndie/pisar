package io.github.youndie.pisar.pipeline

import java.io.File
import java.util.Locale

/**
 * `transcribe <recording directory> [--models <directory>]`: one recording through the pipeline, and one
 * line of timing — what B-17's acceptance is measured with. The models default to the app's data
 * directory; nothing is downloaded here.
 */
public fun main(args: Array<String>) {
    val recording = File(args.firstOrNull() ?: error("usage: transcribe <recording directory> [--models <directory>]"))
    val models =
        args.indexOf("--models").takeIf { it >= 0 }?.let { File(args[it + 1]) }
            ?: File(System.getProperty("user.home"), "Library/Application Support/pisar/models")
    val store = ModelStore(models)
    val model = ModelManifest.parakeetV3
    check(store.isInstalled(model)) { "${model.name} is not in $models" }
    val loading = System.nanoTime()
    ParakeetRecognizer(store.directory(model)).use { recognizer ->
        val loadSeconds = (System.nanoTime() - loading) / 1e9
        val t = TranscriptionPipeline(recognizer).transcribe(recording)
        val fields =
            listOf(
                "recording" to "\"${recording.name}\"",
                "model" to "\"${t.model}\"",
                "audio_s" to String.format(Locale.ROOT, "%.1f", t.audioSeconds),
                "speech_s" to String.format(Locale.ROOT, "%.1f", t.speechSeconds),
                "wall_s" to String.format(Locale.ROOT, "%.1f", t.wallSeconds),
                "rtf" to String.format(Locale.ROOT, "%.3f", t.wallSeconds / t.audioSeconds),
                "load_s" to String.format(Locale.ROOT, "%.1f", loadSeconds),
                "segments" to t.segments.size.toString(),
            )
        println(fields.joinToString(",", "{", "}") { (k, v) -> "\"$k\":$v" })
    }
}
