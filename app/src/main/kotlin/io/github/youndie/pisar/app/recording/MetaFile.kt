package io.github.youndie.pisar.app.recording

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** [directory]'s `meta.json` replaced whole or not at all: a reader never sees half a file, and a crash leaves the previous one. */
internal fun replaceMeta(
    directory: File,
    meta: JsonObject,
) {
    val temp = Files.createTempFile(directory.toPath(), ".meta", ".json")
    temp.toFile().writeText(meta.toString() + "\n")
    Files.move(
        temp,
        directory.resolve("meta.json").toPath(),
        StandardCopyOption.REPLACE_EXISTING,
        StandardCopyOption.ATOMIC_MOVE,
    )
}

/**
 * The title of a recording that has ended, written into its `meta.json` with every other field kept
 * (B-75): until the store imports it, the file is where its title is. [title] is trimmed; a blank one,
 * or a directory with no `meta.json` to read, is refused and false returned.
 */
fun retitleRecording(
    directory: File,
    title: String,
): Boolean {
    val clean = title.trim()
    if (clean.isEmpty()) return false
    val meta =
        runCatching { Json.parseToJsonElement(directory.resolve("meta.json").readText()).jsonObject }.getOrNull()
            ?: return false
    replaceMeta(directory, JsonObject(meta + ("title" to JsonPrimitive(clean))))
    return true
}
