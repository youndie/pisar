package io.github.youndie.pisar.mcp

import java.time.Instant

/** A meeting not in the store yet (B-79): being recorded, or recorded and waiting for its processing. */
public data class LiveMeeting(
    val id: String,
    val title: String,
    val startedAt: Instant?,
    val state: String,
) {
    public companion object {
        public const val RECORDING: String = "recording"
        public const val PROCESSING: String = "processing"

        /** What a stored meeting's state reads as. */
        public const val DONE: String = "done"
    }
}

/**
 * One line of a meeting in progress. [index] is its place in the live file, which only grows; [speakerId]
 * is `me` for the microphone and `unattributed` for the call, whose voices are told apart after stop.
 */
public data class LiveText(
    val index: Int,
    val start: Double,
    val end: Double,
    val speakerId: String,
    val text: String,
)

/** A meeting in progress and its lines so far; [lastIndex] is the last line counted, given or skipped. */
public data class LiveTranscript(
    val meeting: LiveMeeting,
    val lines: List<LiveText>,
    val lastIndex: Int?,
)

/** Where the MCP tools find the meetings that are not stored yet: the app's recordings, or a fake. */
public interface LiveMeetings {
    public fun meetings(): List<LiveMeeting>

    /** [id]'s lines, or null when it is not in progress. */
    public fun transcript(id: String): LiveTranscript?

    public object None : LiveMeetings {
        override fun meetings(): List<LiveMeeting> = emptyList()

        override fun transcript(id: String): LiveTranscript? = null
    }
}
