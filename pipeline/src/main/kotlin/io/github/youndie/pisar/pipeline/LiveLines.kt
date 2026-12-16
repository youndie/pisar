package io.github.youndie.pisar.pipeline

/**
 * One piece of `live.jsonl` as an agent may be given it (B-79): [index] is its line in the file, which
 * only grows, so an agent that has line `n` asks for what comes after it; [echo] marks a microphone
 * piece that is the call heard through the loudspeakers.
 */
public data class LiveLine(
    val index: Int,
    val piece: LivePiece,
    val echo: Boolean,
)

/** Which live pieces are settled enough to hand out, and which of them are echoes. */
public object LiveLines {
    /**
     * How far past a microphone piece the call is looked at for its echo, live (research D19). An echo is
     * the call heard through the loudspeakers, so its source starts before the echo ends; the channels are
     * lined up by the recorder's offset while recording. After stop the window is
     * [Attribution.ECHO_WINDOW_SECONDS] both ways. With that window live, the owner's line waited for the
     * whole of the other side's reply (B-82).
     */
    public const val AFTER_SECONDS: Double = 0.5

    /**
     * The pieces in file order, up to the first one that is not settled. A call piece is settled when
     * written. A microphone piece is settled once the call channel is done [AFTER_SECONDS] past its end
     * (B-82): [callDone], from [LiveProgress], is beyond that point, or a call piece starts there (the
     * call's pieces are written in order), or the recording has [ended]. Until then the call may still
     * write the words it would echo. So a line once given is never taken back, and the lines after an
     * unsettled one wait.
     *
     * A settled microphone piece is an [LiveLine.echo] when the call pieces from
     * [Attribution.ECHO_WINDOW_SECONDS] before it to [AFTER_SECONDS] after it hold [Attribution.ECHO_SHARE]
     * of its words: the after-stop rule by words (B-18), without the level test, which reads the whole
     * files, and with a narrower window after the piece (research D19).
     */
    public fun settled(
        pieces: List<LivePiece>,
        ended: Boolean,
        callDone: Double = 0.0,
    ): List<LiveLine> {
        val call = pieces.filter { it.channel == Channel.Call }
        val written = call.maxOfOrNull { it.start } ?: Double.NEGATIVE_INFINITY
        val out = mutableListOf<LiveLine>()
        for ((i, piece) in pieces.withIndex()) {
            if (piece.channel == Channel.Microphone) {
                val after = piece.end + AFTER_SECONDS
                if (!ended && callDone <= after && written < after) break
                out += LiveLine(i, piece, echo(piece, call))
            } else {
                out += LiveLine(i, piece, false)
            }
        }
        return out
    }

    private fun echo(
        microphone: LivePiece,
        call: List<LivePiece>,
    ): Boolean {
        val words = words(microphone.text)
        if (words.isEmpty()) return false
        val heard =
            call
                .filter {
                    it.end >= microphone.start - Attribution.ECHO_WINDOW_SECONDS &&
                        it.start <= microphone.end + AFTER_SECONDS
                }.flatMap { words(it.text) }
                .toSet()
        return words.count { it in heard }.toDouble() / words.size >= Attribution.ECHO_SHARE
    }

    private fun words(text: String) = text.split(Regex("\\s+")).map(Attribution::normal).filter { it.isNotEmpty() }
}
