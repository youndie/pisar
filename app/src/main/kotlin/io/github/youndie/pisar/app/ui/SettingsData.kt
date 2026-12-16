package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.ModelPackage
import java.io.File
import kotlin.math.roundToLong

// B-48: what `Settings` shows, from the files and the store: the models and whether they are here, what
// the data takes, and the look the owner chose, kept in the data directory.

private fun megabytes(bytes: Long) = "${(bytes / 1_000_000.0).roundToLong()} МБ"

/** «12,4 ГБ» or «480 МБ». */
internal fun size(bytes: Long): String =
    if (bytes >=
        1_000_000_000
    ) {
        "%.1f ГБ".format(java.util.Locale.forLanguageTag("ru"), bytes / 1e9)
    } else {
        megabytes(bytes)
    }

/** The models as `Settings` lists them: recognition, then the two that tell voices apart, as one row. */
fun modelRows(installed: (ModelPackage) -> Boolean): List<ModelRow> {
    val speech = ModelManifest.parakeetV3
    val voices = listOf(ModelManifest.pyannoteSegmentation, ModelManifest.speakerEmbedding)
    return listOf(
        ModelRow("Распознавание речи", "Parakeet TDT 0.6B v3 · ${size(speech.size)}", installed(speech)),
        ModelRow(
            "Разделение по голосам",
            "pyannote 3.0 + TitaNet · ${size(voices.sumOf { it.size })}",
            voices.all(installed),
        ),
    )
}

/** The models as the first run lists them (B-49): `Settings`' two rows, each with what it weighs. */
fun onboardingModels(): List<OnboardingModel> {
    val speech = ModelManifest.parakeetV3
    val voices = listOf(ModelManifest.pyannoteSegmentation, ModelManifest.speakerEmbedding)
    return listOf(
        OnboardingModel("Распознавание речи · Parakeet TDT 0.6B v3", size(speech.size)),
        OnboardingModel("Разделение по голосам · pyannote 3.0 + TitaNet", size(voices.sumOf { it.size })),
    )
}

/** «210 из 480 МБ · запись работает и без неё», while a model comes down. */
fun downloadLine(
    done: Long,
    total: Long,
): String = "${(done / 1_000_000.0).roundToLong()} из ${megabytes(total)} · запись работает и без неё"

/** The data directory as the owner knows it, under `~`. */
fun homeRelative(dir: File): String {
    val home = System.getProperty("user.home")
    return dir.absolutePath.let { if (it.startsWith(home)) "~" + it.removePrefix(home) else it }
}

/** «Занято 12,4 ГБ» and «214 созвонов, из них 9,8 ГБ — аудио». */
fun storageLines(
    total: Long,
    audio: Long,
    meetings: Int,
): Pair<String, String> =
    "Занято ${size(total)}" to "${counted(meetings, "созвон", "созвона", "созвонов")}, из них ${size(audio)} — аудио"

/** The look the owner chose, in the data directory as two lines; the default when there is none. */
class LookFile(
    private val file: File,
) {
    fun read(): Look =
        runCatching {
            val lines = file.readLines().associate { it.substringBefore('=') to it.substringAfter('=') }
            Look(lines["theme"]?.toInt()?.coerceIn(0, 2) ?: 0, lines["reduceMotion"] == "true")
        }.getOrElse { Look() }

    fun write(look: Look) {
        file.parentFile?.mkdirs()
        file.writeText("theme=${look.theme}\nreduceMotion=${look.reduceMotion}\n")
    }
}
