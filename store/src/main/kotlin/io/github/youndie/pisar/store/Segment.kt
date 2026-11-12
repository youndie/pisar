package io.github.youndie.pisar.store

/**
 * One stretch of one speaker's speech, the shape every MCP tool returns (the brief: attribution is
 * the product). [speakerName] is null for a voice nobody has named; the wire says `unnamed`.
 */
public data class Segment(
    val meetingId: String,
    val startSeconds: Double,
    val endSeconds: Double,
    val speakerId: String,
    val speakerName: String?,
    val text: String,
) {
    init {
        require(endSeconds >= startSeconds) { "a segment ends at $endSeconds, before it starts at $startSeconds" }
    }

    /** The speaker as an agent reads it. */
    public val speakerLabel: String get() = speakerName ?: UNNAMED

    public companion object {
        public const val UNNAMED: String = "unnamed"
    }
}
