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
    /** Daisy's window for an echo: a microphone piece within this after a call piece with its words. */
    const val ECHO_WINDOW_SECONDS = 2.0

    /**
     * How far past a microphone piece the call is looked at for its words (research D19, B-83). An echo's
     * source starts before the echo ends, so a call piece that starts later is the other side answering,
     * and its words in the owner's answer made the answer an echo with Daisy's 2 s.
     */
    const val ECHO_AFTER_SECONDS = 0.5

    /** The share of a microphone piece's words the call must hold for the piece to be its echo. */
    const val ECHO_SHARE = 0.6

    /** A word in no turn goes to a turn this near, else to its neighbours' voice. */
    const val NEAREST_SECONDS = 1.0

    /**
     * The microphone's pieces that are not the call heard through the loudspeakers (research §1.6,
     * consequence 7; risk 4): a piece is an echo when the call, from [ECHO_WINDOW_SECONDS] before it to
     * [ECHO_AFTER_SECONDS] after it, said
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
                        .filter { it.end >= m.start - ECHO_WINDOW_SECONDS && it.start <= m.end + ECHO_AFTER_SECONDS }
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

    /**
     * The diarizer's crumbs folded into its voices: a cluster with less than [MIN_VOICE_SECONDS] of speech
     * goes to the voice whose [embedding] is nearest, or, too short to embed, to the voice of the nearest
     * turn in time. At the threshold that separates a host from a guest the clusterer also leaves a few
     * clusters of a second or two — a laugh, a cough, two voices at once (B-06, 2026-11-14: 6 clusters on
     * six minutes of two people, two of them 10 s or more). With no voice that long, nothing is folded.
     */
    fun foldCrumbs(
        turns: List<Turn>,
        embedding: (List<Turn>) -> FloatArray?,
    ): List<Turn> {
        val bySpeaker = turns.groupBy { it.speaker }
        val (voices, crumbs) =
            bySpeaker.entries.partition { (_, t) ->
                t.sumOf { it.end - it.start } >=
                    MIN_VOICE_SECONDS
            }
        if (voices.isEmpty() || crumbs.isEmpty()) return turns
        val centres = voices.associate { (s, t) -> s to embedding(t) }
        val into =
            crumbs.associate { (s, own) ->
                val e = embedding(own)
                val nearest =
                    e?.let { v ->
                        centres.entries
                            .filter { it.value != null }
                            .maxByOrNull { cosine(v, it.value!!) }
                            ?.key
                    }
                s to (nearest ?: nearestInTime(own, voices.flatMap { it.value }))
            }
        return turns.map { t -> into[t.speaker]?.let { t.copy(speaker = it) } ?: t }
    }

    /**
     * The clusterer's voices merged where they are one person: each cluster's [embedding], taken from its
     * own longest speech, against every other's, merged by complete linkage while the farthest pair of two
     * groups is nearer than [distance]. The clusterer's threshold that keeps a host apart from a guest
     * splits each of them further on a long call — 21 voices on two hours of two people and a third in a
     * second video, the host's and the guest's own clusters alternating mid-sentence — and its chunks'
     * embeddings are too noisy to put them back; embeddings of 20 s of each cluster are not. On that call,
     * with TitaNet small, every merge within one person came at 0.37 or nearer, the host's group and the
     * guest's merged at 0.75; with WeSpeaker the same two numbers were 0.27 and 0.40 (B-06, 2026-11-14).
     * A cluster too short to embed is left as it is. Merged turns take the speaker of the group's largest cluster.
     */
    fun mergeVoices(
        turns: List<Turn>,
        distance: Double = MERGE_DISTANCE,
        embedding: (List<Turn>) -> FloatArray?,
    ): List<Turn> {
        val bySpeaker = turns.groupBy { it.speaker }
        val embedded = bySpeaker.mapNotNull { (s, own) -> embedding(own)?.let { s to it } }.toMap()
        val groups = embedded.keys.map { mutableListOf(it) }.toMutableList()

        fun farthest(
            a: List<Int>,
            b: List<Int>,
        ) = a.maxOf { x -> b.maxOf { y -> 1 - cosine(embedded.getValue(x), embedded.getValue(y)) } }
        while (groups.size > 1) {
            var best = Double.MAX_VALUE
            var pair = 0 to 0
            for (i in groups.indices) {
                for (j in i + 1 until groups.size) {
                    val d = farthest(groups[i], groups[j])
                    if (d < best) {
                        best = d
                        pair = i to j
                    }
                }
            }
            if (best >= distance) break
            groups[pair.first] += groups.removeAt(pair.second)
        }
        val seconds = bySpeaker.mapValues { (_, own) -> own.sumOf { it.end - it.start } }
        val into =
            groups
                .flatMap { g ->
                    val main = g.maxBy { seconds.getValue(it) }
                    g.map { it to main }
                }.toMap()
        return turns.map { t -> into[t.speaker]?.let { t.copy(speaker = it) } ?: t }
    }

    /**
     * [mergeVoices]'s cosine distance for TitaNet small: between the 0.37 of the last merge within one
     * person and the next merge, 0.63, on the one long call measured (B-06, 2026-11-14) — the podcast in
     * two voices, its second video in its own, not one second of either in the other's.
     */
    const val MERGE_DISTANCE = 0.5

    private fun nearestInTime(
        own: List<Turn>,
        voices: List<Turn>,
    ): Int {
        val middle = own.sumOf { (it.start + it.end) / 2 } / own.size
        return voices.minBy { minOf(kotlin.math.abs(it.start - middle), kotlin.math.abs(it.end - middle)) }.speaker
    }

    private fun cosine(
        a: FloatArray,
        b: FloatArray,
    ): Double {
        var ab = 0.0
        var aa = 0.0
        var bb = 0.0
        for (i in a.indices) {
            ab += a[i] * b[i]
            aa += a[i] * a[i]
            bb += b[i] * b[i]
        }
        return if (aa == 0.0 || bb == 0.0) 0.0 else ab / kotlin.math.sqrt(aa * bb)
    }

    /** A cluster with less speech than this is a crumb, not a voice. */
    const val MIN_VOICE_SECONDS = 10.0

    /** Raw diarizer numbers to `voice-1`, `voice-2`, … in the order the voices are first heard. */
    fun name(turns: List<Turn>): List<VoiceTurn> {
        val ids = mutableMapOf<Int, String>()
        return turns.sortedBy { it.start }.map { t ->
            VoiceTurn(ids.getOrPut(t.speaker) { "voice-${ids.size + 1}" }, t.start, t.end)
        }
    }

    fun normal(word: String): String = word.lowercase().filter { it.isLetterOrDigit() }
}
