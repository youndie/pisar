package io.github.youndie.pisar.store

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.time.Instant

/** A stored meeting. [directory] is where its recording and audio are. */
public data class Meeting(
    val id: String,
    val title: String,
    val startedAt: Instant,
    val source: String,
    val durationSeconds: Double,
    val directory: File,
    val transcriptModel: String,
    val diarizer: String?,
    /** The expected others the setup sheet named, in its order. */
    val participants: List<String>,
)

/**
 * Who spoke in one meeting: [ME], a voice of the call (`voice-1`, …), or [UNATTRIBUTED]. [name] is null
 * for a voice nobody has named; [embedding] is a voice's, for matching it to a profile (B-19).
 */
public data class Speaker(
    val meetingId: String,
    val id: String,
    val name: String?,
    val seconds: Double,
    val embedding: FloatArray?,
    val profileId: String?,
) {
    override fun equals(other: Any?): Boolean =
        other is Speaker && meetingId == other.meetingId && id == other.id && name == other.name &&
            seconds == other.seconds && profileId == other.profileId &&
            (embedding?.contentEquals(other.embedding) ?: (other.embedding == null))

    override fun hashCode(): Int =
        listOf(meetingId, id, name, seconds, embedding?.contentHashCode(), profileId).hashCode()

    public companion object {
        /** The owner: the microphone channel, named "me" — what an agent reads for the owner's words. */
        public const val ME: String = "me"

        /** Call speech the diarizer gave no voice. */
        public const val UNATTRIBUTED: String = "unattributed"
    }
}

/** An audio file of a meeting, one per channel; deletable apart from the meeting (B-22). */
public data class AudioFile(
    val meetingId: String,
    val channel: String,
    val file: File,
    val bytes: Long,
)

/** A segment a search found, with the meeting it is in; [rank] is FTS5's bm25, lower is better. */
public data class SearchHit(
    val segment: Segment,
    val meetingTitle: String,
    val meetingStartedAt: Instant,
    val rank: Double,
)

/**
 * Meetings, their speakers and segments, and where their audio is, in one SQLite file (B-20), with a
 * full-text index of the segments that finds a phrase inflected or not (B-21). Every
 * segment carries the meeting, its start and end, the speaker's id and name or `unnamed`, and the text
 * — the shape the MCP tools return. One connection, in WAL mode so later readers do not block the writer;
 * calls are serialised on it.
 */
public class MeetingStore private constructor(
    private val connection: Connection,
    private val now: () -> Instant,
) : AutoCloseable {
    private val stems = Stems()

    public companion object {
        /** Opens [file], creating it and bringing its schema up to this app's version. */
        public fun open(
            file: File,
            now: () -> Instant = Instant::now,
        ): MeetingStore {
            file.absoluteFile.parentFile?.mkdirs()
            val connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
            connection.createStatement().use {
                it.execute("PRAGMA foreign_keys = ON")
                it.execute("PRAGMA journal_mode = WAL")
            }
            Schema.migrate(connection)
            return MeetingStore(connection, now).also { it.indexWhatIsNot() }
        }
    }

    /** The schema's version, as the file says it. */
    public val schemaVersion: Int
        get() = query("PRAGMA user_version") { it.getInt(1) }.single()

    /**
     * Stores the processed recording in [directory] as a meeting whose id is the directory's name. A
     * meeting already stored is left as it is — a voice named since must not be lost — unless [replace].
     */
    @Synchronized
    public fun import(
        directory: File,
        replace: Boolean = false,
    ): String {
        val id = directory.name
        val meta = RecordingFiles.meta(directory)
        val transcript = RecordingFiles.transcript(directory)
        transaction {
            if (meeting(id) != null) {
                if (!replace) return@transaction
                update("DELETE FROM segment_index WHERE meeting_id = ?", id)
                update("DELETE FROM meetings WHERE id = ?", id)
            }
            update(
                "INSERT INTO meetings VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id,
                meta.title,
                Instant.parse(meta.startedAt).toString(),
                meta.source,
                transcript.audioSeconds,
                directory.absolutePath,
                transcript.model,
                transcript.diarizer,
                now().toString(),
            )
            meta.participants.forEachIndexed {
                i,
                name,
                ->
                update("INSERT INTO participants VALUES (?, ?, ?)", id, i, name)
            }
            val spoken = transcript.segments.groupBy { it.speaker ?: Speaker.UNATTRIBUTED }
            val voices = transcript.voices.associateBy { it.id }
            for (speaker in (spoken.keys + voices.keys).distinct()) {
                val voice = voices[speaker]
                update(
                    "INSERT INTO speakers (meeting_id, id, name, seconds, embedding) VALUES (?, ?, ?, ?, ?)",
                    id,
                    speaker,
                    if (speaker == Speaker.ME) Speaker.ME else null,
                    voice?.seconds ?: spoken[speaker].orEmpty().sumOf { it.end - it.start },
                    voice?.embedding?.takeIf { it.isNotEmpty() }?.let { blob(it.toFloatArray()) },
                )
            }
            transcript.segments.forEachIndexed { i, s ->
                update(
                    "INSERT INTO segments VALUES (?, ?, ?, ?, ?, ?, ?)",
                    id,
                    i,
                    s.channel,
                    s.start,
                    s.end,
                    s.speaker ?: Speaker.UNATTRIBUTED,
                    s.text,
                )
                index(id, i, s.text)
            }
            for ((channel, name) in listOf("call" to "call.wav", "microphone" to "mic.wav")) {
                val file = directory.resolve(name).takeIf { it.isFile } ?: continue
                update("INSERT INTO audio_files VALUES (?, ?, ?, ?)", id, channel, file.absolutePath, file.length())
            }
        }
        return id
    }

    /**
     * The segments that hold every word of [query], inflected or not, best first (B-21). Each word is
     * stemmed as the index was; a stem of four letters or more matches as a prefix, so a stem Snowball
     * cut differently in two forms of a word ("депл", "депло") still meets. Operators and quotes in
     * [query] are words to it, never FTS5 syntax.
     */
    @Synchronized
    public fun search(
        query: String,
        limit: Int = 20,
    ): List<SearchHit> {
        val terms = stems.of(query).distinct().map { if (it.length >= PREFIX_FROM) "\"$it\"*" else "\"$it\"" }
        if (terms.isEmpty()) return emptyList()
        return query(
            """
            SELECT i.meeting_id, s.start_seconds, s.end_seconds, s.speaker_id, p.name, s.text, m.title, m.started_at,
                   bm25(segment_index) AS rank
            FROM segment_index i
            JOIN segments s ON s.meeting_id = i.meeting_id AND s.position = i.position
            JOIN speakers p ON p.meeting_id = s.meeting_id AND p.id = s.speaker_id
            JOIN meetings m ON m.id = s.meeting_id
            WHERE segment_index MATCH ?
            ORDER BY rank, m.started_at DESC, s.position
            LIMIT ?
            """,
            terms.joinToString(" "),
            limit,
        ) {
            SearchHit(
                Segment(
                    it.getString(1),
                    it.getDouble(2),
                    it.getDouble(3),
                    it.getString(4),
                    it.getString(5),
                    it.getString(6),
                ),
                meetingTitle = it.getString(7),
                meetingStartedAt = Instant.parse(it.getString(8)),
                rank = it.getDouble(9),
            )
        }
    }

    /** Names a speaker of one meeting, or takes the name away with null; what `Speakers_Naming` will call. */
    @Synchronized
    public fun nameSpeaker(
        meetingId: String,
        speakerId: String,
        name: String?,
    ) {
        val changed =
            connection.prepareStatement("UPDATE speakers SET name = ? WHERE meeting_id = ? AND id = ?").use {
                it.setString(1, name)
                it.setString(2, meetingId)
                it.setString(3, speakerId)
                it.executeUpdate()
            }
        if (changed == 0) throw StoreException("meeting $meetingId has no speaker $speakerId")
    }

    @Synchronized
    public fun meetings(): List<Meeting> = meetingsWhere("1 = 1")

    @Synchronized
    public fun meeting(id: String): Meeting? = meetingsWhere("id = ?", id).singleOrNull()

    /** The meeting's segments in order, each with its speaker's name or `unnamed`. */
    @Synchronized
    public fun segments(meetingId: String): List<Segment> =
        query(
            """
            SELECT s.start_seconds, s.end_seconds, s.speaker_id, p.name, s.text
            FROM segments s JOIN speakers p ON p.meeting_id = s.meeting_id AND p.id = s.speaker_id
            WHERE s.meeting_id = ? ORDER BY s.position
            """,
            meetingId,
        ) { Segment(meetingId, it.getDouble(1), it.getDouble(2), it.getString(3), it.getString(4), it.getString(5)) }

    @Synchronized
    public fun speakers(meetingId: String): List<Speaker> =
        query(
            "SELECT id, name, seconds, embedding, profile_id FROM speakers WHERE meeting_id = ? ORDER BY id",
            meetingId,
        ) {
            Speaker(
                meetingId,
                it.getString(1),
                it.getString(2),
                it.getDouble(3),
                it.getBytes(4)?.let(::floats),
                it.getString(5),
            )
        }

    @Synchronized
    public fun audio(meetingId: String): List<AudioFile> =
        query("SELECT channel, path, bytes FROM audio_files WHERE meeting_id = ? ORDER BY channel", meetingId) {
            AudioFile(meetingId, it.getString(1), File(it.getString(2)), it.getLong(3))
        }

    @Synchronized
    override fun close() {
        connection.close()
    }

    private fun index(
        meetingId: String,
        position: Int,
        text: String,
    ) {
        update(
            "INSERT INTO segment_index (stems, meeting_id, position) VALUES (?, ?, ?)",
            stems.of(text).joinToString(" "),
            meetingId,
            position,
        )
    }

    /**
     * Indexes the segments the index does not hold: a store migrated from version 1 has segments and an
     * empty index. Rebuilt whole when the counts differ, so the index is never half of the segments.
     */
    private fun indexWhatIsNot() {
        val segments = query("SELECT count(*) FROM segments") { it.getLong(1) }.single()
        val indexed = query("SELECT count(*) FROM segment_index") { it.getLong(1) }.single()
        if (segments == indexed) return
        transaction {
            update("DELETE FROM segment_index")
            val all =
                query(
                    "SELECT meeting_id, position, text FROM segments",
                ) { Triple(it.getString(1), it.getInt(2), it.getString(3)) }
            all.forEach { (meeting, position, text) -> index(meeting, position, text) }
        }
    }

    private fun meetingsWhere(
        where: String,
        vararg args: Any?,
    ): List<Meeting> =
        query(
            "SELECT id, title, started_at, source, duration_seconds, directory, transcript_model, diarizer " +
                "FROM meetings WHERE $where ORDER BY started_at DESC",
            *args,
        ) {
            Meeting(
                id = it.getString(1),
                title = it.getString(2),
                startedAt = Instant.parse(it.getString(3)),
                source = it.getString(4),
                durationSeconds = it.getDouble(5),
                directory = File(it.getString(6)),
                transcriptModel = it.getString(7),
                diarizer = it.getString(8),
                participants = emptyList(),
            )
        }.map { m ->
            m.copy(
                participants =
                    query("SELECT name FROM participants WHERE meeting_id = ? ORDER BY position", m.id) {
                        it.getString(1)
                    },
            )
        }

    private fun <T> query(
        sql: String,
        vararg args: Any?,
        row: (java.sql.ResultSet) -> T,
    ): List<T> =
        connection.prepareStatement(sql).use { st ->
            args.forEachIndexed { i, a -> st.setObject(i + 1, a) }
            st.executeQuery().use { rs ->
                buildList { while (rs.next()) add(row(rs)) }
            }
        }

    private fun update(
        sql: String,
        vararg args: Any?,
    ) {
        connection.prepareStatement(sql).use { st ->
            args.forEachIndexed { i, a -> st.setObject(i + 1, a) }
            st.executeUpdate()
        }
    }

    private fun transaction(block: () -> Unit) {
        connection.autoCommit = false
        try {
            block()
            connection.commit()
        } catch (e: SQLException) {
            connection.rollback()
            throw e
        } catch (e: RuntimeException) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = true
        }
    }

    private fun blob(floats: FloatArray): ByteArray =
        ByteBuffer
            .allocate(
                floats.size * 4,
            ).order(ByteOrder.LITTLE_ENDIAN)
            .apply { floats.forEach { putFloat(it) } }
            .array()

    private fun floats(bytes: ByteArray): FloatArray {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { b.getFloat() }
    }
}

/** A stem this long or longer matches as a prefix; shorter ones are too common to. */
private const val PREFIX_FROM = 4
