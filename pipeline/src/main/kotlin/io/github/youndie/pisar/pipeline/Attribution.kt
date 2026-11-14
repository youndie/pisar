package io.github.youndie.pisar.pipeline

/** A recognized piece of one channel; its words are on the call's clock. */
internal data class Piece(
    val channel: Channel,
    val start: Double,
    val end: Double,
    val words: List<Word>,
) {
    val text: String get() = words.joinToString(" ") { it.text }
}

/**
 * Who said what (B-18): the microphone is the owner; the call's words go to the voice whose turns they
 * fall in; the microphone's echo of the call is dropped.
 */
internal object Attribution {
    /** Daisy's window for an echo: a microphone piece within this of a call piece with its words. */
    const val ECHO_WINDOW_SECONDS = 2.0

    /** The share of a microphone piece's words the call must hold for the piece to be its echo. */
    const val ECHO_SHARE = 0.6

    /** A word in no turn goes to a turn this near, else to its neighbours' voice. */
    const val NEAREST_SECONDS = 1.0

    /**
     * The microphone's pieces that are not the call heard through the loudspeakers (research §1.6,
     * consequence 7; risk 4): a piece is an echo when the call, within [ECHO_WINDOW_SECONDS] of it, said
     * at least [ECHO_SHARE] of its words, or, given [level], when the microphone's level follows the
     * call's ([LevelEcho.ECHO_CORRELATION]). The owner talking over someone keeps their own words, which
     * the call does not hold, in a voice whose level does not follow the call's.
     */
    fun withoutEcho(
        microphone: List<Piece>,
        call: List<Piece>,
        /** The microphone's level against the call's over a piece ([LevelEcho]); none, the words alone. */
        level: ((Piece) -> Double)? = null,
    ): Pair<List<Piece>, Int> {
        val kept =
            microphone.filterNot { m ->
                if (level != null && level(m) >= LevelEcho.ECHO_CORRELATION) return@filterNot true
                val words = m.words.map { normal(it.text) }.filter { it.isNotEmpty() }
                if (words.isEmpty()) return@filterNot false
                val heard =
                    call
                        .filter { it.end >= m.start - ECHO_WINDOW_SECONDS && it.start <= m.end + ECHO_WINDOW_SECONDS }
                        .flatMap { c -> c.words.map { normal(it.text) } }
                        .toSet()
                words.count { it in heard }.toDouble() / words.size >= ECHO_SHARE
            }
        return kept to microphone.size - kept.size
    }

    /** A call piece split where the voice changes, word by word; null voices where no turn is near. */
    fun split(
        piece: Piece,
        turns: List<VoiceTurn>,
    ): List<TranscriptSegment> {
        if (piece.words.isEmpty()) return emptyList()
        val voices = piece.words.map { voiceOf(it, turns) }.toMutableList()
        // A word in no turn takes its neighbour's voice: the diarizer misses about 9 % of speech.
        for (i in voices.indices) if (voices[i] == null && i > 0) voices[i] = voices[i - 1]
        for (i in voices.indices.reversed()) if (voices[i] == null && i < voices.size - 1) voices[i] = voices[i + 1]
        val segments = mutableListOf<TranscriptSegment>()
        var first = 0
        for (i in 1..piece.words.size) {
            if (i < piece.words.size && voices[i] == voices[first]) continue
            val words = piece.words.subList(first, i)
            segments +=
                TranscriptSegment(
                    channel = piece.channel,
                    start = words.first().start,
                    end = maxOf(words.first().start, words.last().end),
                    text = words.joinToString(" ") { it.text },
                    speaker = voices[first],
                )
            first = i
        }
        return segments
    }

    /** The turn a word overlaps most, else the nearest within [NEAREST_SECONDS], else none. */
    private fun voiceOf(
        word: Word,
        turns: List<VoiceTurn>,
    ): String? {
        val end = maxOf(word.end, word.start + 0.01)
        val overlapping =
            turns
                .map { it to minOf(end, it.end) - maxOf(word.start, it.start) }
                .filter { it.second > 0 }
                .maxByOrNull { it.second }
        if (overlapping != null) return overlapping.first.voice
        val nearest =
            turns.minByOrNull { minOf(kotlin.math.abs(it.start - end), kotlin.math.abs(word.start - it.end)) }
                ?: return null
        val gap = minOf(kotlin.math.abs(nearest.start - end), kotlin.math.abs(word.start - nearest.end))
        return if (gap <= NEAREST_SECONDS) nearest.voice else null
    }

    /** Raw diarizer numbers to `voice-1`, `voice-2`, … in the order the voices are first heard. */
    fun name(turns: List<Turn>): List<VoiceTurn> {
        val ids = mutableMapOf<Int, String>()
        return turns.sortedBy { it.start }.map { t ->
            VoiceTurn(ids.getOrPut(t.speaker) { "voice-${ids.size + 1}" }, t.start, t.end)
        }
    }

    private fun normal(word: String): String = word.lowercase().filter { it.isLetterOrDigit() }
}
