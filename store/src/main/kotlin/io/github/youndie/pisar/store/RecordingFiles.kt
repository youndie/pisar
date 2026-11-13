package io.github.youndie.pisar.store

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The files of a processed recording, as the store reads them: `meta.json` as the app writes it (B-14,
 * B-16) and `transcript.json` as the pipeline writes it (B-17, B-18). Read as the files they are, not
 * through the pipeline's classes — the files are the contract, and a field the store does not know is
 * ignored.
 */
internal object RecordingFiles {
    @Serializable
    data class Meta(
        val title: String,
        val source: String,
        val startedAt: String,
        val participants: List<String> = emptyList(),
    )

    @Serializable
    data class TranscriptFile(
        val model: String,
        val audioSeconds: Double,
        val segments: List<SegmentFile>,
        val diarizer: String? = null,
        val voices: List<VoiceFile> = emptyList(),
    )

    @Serializable
    data class SegmentFile(
        val channel: String,
        val start: Double,
        val end: Double,
        val text: String,
        val speaker: String? = null,
    )

    @Serializable
    data class VoiceFile(
        val id: String,
        val seconds: Double,
        val embedding: List<Float> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun meta(directory: File): Meta = json.decodeFromString(Meta.serializer(), file(directory, "meta.json").readText())

    fun transcript(directory: File): TranscriptFile =
        json.decodeFromString(TranscriptFile.serializer(), file(directory, "transcript.json").readText())

    private fun file(
        directory: File,
        name: String,
    ): File = directory.resolve(name).also { if (!it.isFile) throw StoreException("$directory has no $name") }
}

public class StoreException(
    message: String,
) : Exception(message)
