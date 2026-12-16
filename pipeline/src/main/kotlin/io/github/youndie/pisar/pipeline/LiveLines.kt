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
     * The pieces in file order, up to the first one that is not settled. A call piece is settled when
     * written. A microphone piece is settled once a later piece starts [Attribution.ECHO_WINDOW_SECONDS]
     * past its end, or the recording has [ended]. Until then the call may still say its words within the
     * echo window. So a line once given is never taken back, and the lines after an unsettled one wait.
     *
     * A settled microphone piece is an [LiveLine.echo] when the call pieces within the window hold
     * [Attribution.ECHO_SHARE] of its words: the after-stop rule by words (B-18), without the level test,
     * which reads the whole files.
     */
    public fun settled(
        pieces: List<LivePiece>,
        ended: Boolean,
    ): List<LiveLine> {
        val call = pieces.filter { it.channel == Channel.Call }
        val out = mutableListOf<LiveLine>()
        for ((i, piece) in pieces.withIndex()) {
            if (piece.channel == Channel.Microphone) {
                val after = piece.end + Attribution.ECHO_WINDOW_SECONDS
                if (!ended && (i + 1 until pieces.size).none { pieces[it].start >= after }) break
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
        val window = Attribution.ECHO_WINDOW_SECONDS
        val heard =
            call
                .filter { it.end >= microphone.start - window && it.start <= microphone.end + window }
                .flatMap { words(it.text) }
                .toSet()
        return words.count { it in heard }.toDouble() / words.size >= Attribution.ECHO_SHARE
    }

    private fun words(text: String) = text.split(Regex("\\s+")).map(Attribution::normal).filter { it.isNotEmpty() }
}
