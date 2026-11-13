package io.github.youndie.pisar.app.storage

import io.github.youndie.pisar.store.MeetingStore
import java.io.File
import java.time.Duration
import java.time.Instant

/**
 * How long a meeting's audio is kept (B-22): always, by the owner's answer, until they choose a number
 * of days in `Settings`. The transcript is kept either way; only the WAV files expire.
 */
class AudioRetention(
    private val file: File,
    private val now: () -> Instant = Instant::now,
) {
    /** Null keeps the audio for good. */
    fun days(): Int? =
        file
            .takeIf { it.isFile }
            ?.readText()
            ?.trim()
            ?.toIntOrNull()
            ?.takeIf { it > 0 }

    fun set(days: Int?) {
        if (days == null) {
            file.delete()
        } else {
            file.parentFile?.mkdirs()
            file.writeText("$days\n")
        }
    }

    /** Deletes the audio older than the chosen days; the meetings it was deleted from. */
    fun apply(store: MeetingStore): List<String> =
        days()?.let { store.expireAudio(now().minus(Duration.ofDays(it.toLong()))) } ?: emptyList()

    companion object {
        /** What `Settings` offers, "always" first. */
        val CHOICES: List<Int?> = listOf(null, 30, 90, 365)
    }
}
