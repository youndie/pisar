package io.github.youndie.pisar.store

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.time.Instant
import java.util.UUID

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
    /** Named by a profile, not by a person: `Meeting_AutoNamed`, which the owner can undo (B-19). */
    val autoNamed: Boolean = false,
) {
    override fun equals(other: Any?): Boolean =
        other is Speaker && meetingId == other.meetingId && id == other.id && name == other.name &&
            seconds == other.seconds && profileId == other.profileId && autoNamed == other.autoNamed &&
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

/**
 * A voice carried across meetings (B-19): made when a person names a voice, its [embedding] the mean of
 * every voice named after it since, [samples] of them. Kept on the Mac only (D5); deletable.
 */
public data class Profile(
    val id: String,
    val name: String,
    val samples: Int,
    val embedding: FloatArray,
    val createdAt: Instant,
) {
    override fun equals(other: Any?): Boolean =
        other is Profile && id == other.id && name == other.name && samples == other.samples &&
            embedding.contentEquals(other.embedding) && createdAt == other.createdAt

    override fun hashCode(): Int = listOf(id, name, samples, embedding.contentHashCode(), createdAt).hashCode()
}

/** An audio file of a meeting, one per channel; deletable apart from the meeting (B-22). */
public data class AudioFile(
    val meetingId: String,
    val channel: String,
    val file: File,
    val bytes: Long,
)

/** Why a meeting's audio went: the owner deleted it, or the retention days ran out (B-22). */
public enum class AudioDeletionReason { Owner, Retention }

/** When a meeting's audio was deleted and why (`Meeting_AudioDeleted`, B-44). */
public data class AudioDeletion(
    val meetingId: String,
    val at: Instant,
    val reason: AudioDeletionReason,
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
            nameByProfiles(id)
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
        val speaker =
            speakers(meetingId).firstOrNull { it.id == speakerId }
                ?: throw StoreException("meeting $meetingId has no speaker $speakerId")
        transaction {
            // A person naming a voice is a profile: made, or the voice folded into the one of that name (B-19).
            val profile =
                if (name != null && speaker.id.startsWith(VOICE) && speaker.embedding != null) {
                    enrol(name, speaker.embedding)
                } else {
                    null
                }
            update(
                "UPDATE speakers SET name = ?, profile_id = ?, auto_named = 0 WHERE meeting_id = ? AND id = ?",
                name,
                profile,
                meetingId,
                speakerId,
            )
            // The profile the voice left, if any, and the one it joined, each made again from its voices.
            setOfNotNull(speaker.profileId?.takeIf { !speaker.autoNamed }, profile).forEach(::remake)
        }
    }

    /**
     * The meeting's new [title], trimmed (B-59); a blank one is refused. `meta.json` keeps the title the
     * recording started with: the store's is the one that stands, since no import replaces a meeting.
     */
    @Synchronized
    public fun retitle(
        meetingId: String,
        title: String,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        update("UPDATE meetings SET title = ? WHERE id = ?", clean, meetingId)
    }

    /**
     * `Meeting_AddParticipant`: [name] joins the meeting's expected others, after them; a name already
     * there is not added twice (B-45).
     */
    @Synchronized
    public fun addParticipant(
        meetingId: String,
        name: String,
    ) {
        val clean = name.trim()
        if (clean.isEmpty() || meeting(meetingId)?.participants?.contains(clean) != false) return
        update(
            "INSERT INTO participants (meeting_id, position, name) " +
                "SELECT ?, COALESCE(MAX(position) + 1, 0), ? FROM participants WHERE meeting_id = ?",
            meetingId,
            clean,
            meetingId,
        )
    }

    /**
     * `Meeting_ReassignTurn`: the segments starting in [from] until [until] seconds are [name]'s — the
     * meeting's speaker of that name, or a new one with no voice, as an expected participant who never
     * spoke is (B-45). Whose voice it was is not changed: the voice's profile stays as it was.
     */
    @Synchronized
    public fun reassign(
        meetingId: String,
        from: Double,
        until: Double,
        name: String,
    ) {
        val target =
            speakers(meetingId).firstOrNull { it.name == name }?.id
                ?: "named-" + (speakers(meetingId).count { it.id.startsWith("named-") } + 1)
        transaction {
            if (speakers(meetingId).none { it.id == target }) {
                update(
                    "INSERT INTO speakers (meeting_id, id, name, seconds, embedding) VALUES (?, ?, ?, 0, NULL)",
                    meetingId,
                    target,
                    name,
                )
            }
            update(
                "UPDATE segments SET speaker_id = ? WHERE meeting_id = ? AND start_seconds >= ? AND start_seconds < ?",
                target,
                meetingId,
                from,
                until,
            )
        }
    }

    /**
     * `Meeting_AudioDeleted`: the meeting's WAV files go; its transcript, speakers and index stay, and the
     * store remembers [at] and [reason] (B-44). A meeting with no audio left is not touched.
     */
    @Synchronized
    public fun deleteAudio(
        meetingId: String,
        reason: AudioDeletionReason = AudioDeletionReason.Owner,
        at: Instant = now(),
    ) {
        val files = audio(meetingId)
        if (files.isEmpty()) return
        transaction {
            update("DELETE FROM audio_files WHERE meeting_id = ?", meetingId)
            update(
                "INSERT OR REPLACE INTO audio_deletions (meeting_id, deleted_at, reason) VALUES (?, ?, ?)",
                meetingId,
                at.toString(),
                reason.name,
            )
        }
        val left = files.map { it.file }.filter { it.exists() && !it.delete() }
        if (left.isNotEmpty()) throw StoreException("could not delete $left")
    }

    /**
     * Deletes a meeting (B-22): its rows and its index entries in one transaction, then its recording's
     * directory, audio and all. A profile its voices were named into is made again from the voices left,
     * or deleted if none is.
     */
    @Synchronized
    public fun deleteMeeting(meetingId: String) {
        val meeting = meeting(meetingId) ?: return
        val touched =
            query(
                "SELECT DISTINCT profile_id FROM speakers WHERE meeting_id = ? AND profile_id IS NOT NULL AND auto_named = 0",
                meetingId,
            ) { it.getString(1) }
        transaction {
            update("DELETE FROM segment_index WHERE meeting_id = ?", meetingId)
            update("DELETE FROM meetings WHERE id = ?", meetingId)
            touched.forEach(::remake)
        }
        if (meeting.directory.exists() && !meeting.directory.deleteRecursively()) {
            throw StoreException("${meeting.directory} could not be deleted whole")
        }
    }

    /** The audio of every meeting that started before [before] is deleted (B-22); the meetings' ids. */
    @Synchronized
    public fun expireAudio(before: Instant): List<String> =
        meetings()
            .filter { it.startedAt.isBefore(before) && audio(it.id).isNotEmpty() }
            .map { m ->
                deleteAudio(m.id, AudioDeletionReason.Retention)
                m.id
            }

    /**
     * A channel's audio now in [file] (B-55): the recording compressed from WAV to Ogg Opus, its path and
     * size as the library and `Settings` count it.
     */
    @Synchronized
    public fun replaceAudio(
        meetingId: String,
        channel: String,
        file: File,
    ) {
        update(
            "UPDATE audio_files SET path = ?, bytes = ? WHERE meeting_id = ? AND channel = ?",
            file.absolutePath,
            file.length(),
            meetingId,
            channel,
        )
    }

    /** `Meeting_AutoNamed`, undone for one voice: the name a profile gave it is taken back. */
    @Synchronized
    public fun undoAutoName(
        meetingId: String,
        speakerId: String,
    ) {
        update(
            "UPDATE speakers SET name = NULL, profile_id = NULL, auto_named = 0 WHERE meeting_id = ? AND id = ? AND auto_named = 1",
            meetingId,
            speakerId,
        )
    }

    @Synchronized
    public fun profiles(): List<Profile> =
        query("SELECT id, name, samples, embedding, created_at FROM profiles ORDER BY name") {
            Profile(
                it.getString(1),
                it.getString(2),
                it.getInt(3),
                floats(it.getBytes(4)),
                Instant.parse(it.getString(5)),
            )
        }

    /**
     * Deletes a profile (`Speakers_DeleteProfile`): the names it gave by itself go with it; the names
     * people gave stay, no longer tied to it.
     */
    @Synchronized
    public fun deleteProfile(id: String) {
        transaction {
            update("UPDATE speakers SET name = NULL, auto_named = 0 WHERE profile_id = ? AND auto_named = 1", id)
            update("DELETE FROM profiles WHERE id = ?", id)
        }
    }

    /**
     * `Speakers_Naming`'s known people for [speakerId] of a meeting (B-52): every profile, nearest the
     * voice first, each with its cosine; a voice with no embedding gets them in name order, at 0.
     */
    @Synchronized
    public fun candidates(
        meetingId: String,
        speakerId: String,
    ): List<Pair<Profile, Double>> {
        val voice = speakers(meetingId).firstOrNull { it.id == speakerId }?.embedding
        val all = profiles()
        if (voice == null) return all.sortedBy { it.name }.map { it to 0.0 }
        return all.map { it to VoiceMatching.cosine(voice, it.embedding) }.sortedByDescending { it.second }
    }

    /** How near a voice must be to a profile for `Speakers_Naming` to call it «похожий голос». */
    public val nearVoice: Double get() = VoiceMatching.NEAR

    /**
     * «Тот же голос, что и…» (B-52): voice [from] of a meeting was [into] all along. Its segments become
     * [into]'s and it goes; [into]'s profile, if it has one, is made again.
     */
    @Synchronized
    public fun mergeVoices(
        meetingId: String,
        from: String,
        into: String,
    ) {
        if (from == into) return
        val target =
            speakers(meetingId).firstOrNull { it.id == into }
                ?: throw StoreException("meeting $meetingId has no speaker $into")
        transaction {
            update("UPDATE segments SET speaker_id = ? WHERE meeting_id = ? AND speaker_id = ?", into, meetingId, from)
            update("DELETE FROM speakers WHERE meeting_id = ? AND id = ?", meetingId, from)
            target.profileId?.takeIf { !target.autoNamed }?.let(::remake)
        }
    }

    /**
     * `Speakers_Merge` (B-46): the person of profile [from] and the person of profile [into] are one. Every
     * voice named after [from] takes [into]'s name and profile, [from] goes, and [into] is made again from
     * all the voices now named after it.
     */
    @Synchronized
    public fun mergeProfiles(
        from: String,
        into: String,
    ) {
        if (from == into) return
        val target = profiles().firstOrNull { it.id == into } ?: throw StoreException("no profile $into")
        transaction {
            update("UPDATE speakers SET name = ?, profile_id = ? WHERE profile_id = ?", target.name, into, from)
            update("DELETE FROM profiles WHERE id = ?", from)
            remake(into)
        }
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
            "SELECT id, name, seconds, embedding, profile_id, auto_named FROM speakers WHERE meeting_id = ? ORDER BY id",
            meetingId,
        ) {
            Speaker(
                meetingId,
                it.getString(1),
                it.getString(2),
                it.getDouble(3),
                it.getBytes(4)?.let(::floats),
                it.getString(5),
                it.getInt(6) == 1,
            )
        }

    @Synchronized
    public fun audioDeletion(meetingId: String): AudioDeletion? =
        query("SELECT deleted_at, reason FROM audio_deletions WHERE meeting_id = ?", meetingId) {
            AudioDeletion(meetingId, Instant.parse(it.getString(1)), AudioDeletionReason.valueOf(it.getString(2)))
        }.singleOrNull()

    @Synchronized
    public fun audio(meetingId: String): List<AudioFile> =
        query("SELECT channel, path, bytes FROM audio_files WHERE meeting_id = ? ORDER BY channel", meetingId) {
            AudioFile(meetingId, it.getString(1), File(it.getString(2)), it.getLong(3))
        }

    @Synchronized
    override fun close() {
        connection.close()
    }

    /** The profile named [name], made from [embedding] if there is none; its id. Its mean is [remake]'s. */
    private fun enrol(
        name: String,
        embedding: FloatArray,
    ): String {
        profiles().firstOrNull { it.name == name }?.let { return it.id }
        val id = UUID.randomUUID().toString()
        update(
            "INSERT INTO profiles (id, name, embedding, created_at, samples) VALUES (?, ?, ?, ?, 1)",
            id,
            name,
            blob(VoiceMatching.normalized(embedding)),
            now().toString(),
        )
        return id
    }

    /**
     * A profile made again from the voices people named after it, wherever they still are: their mean,
     * and how many. A profile no voice is left of is deleted, with the names it gave by itself — so a
     * deleted meeting leaves nothing of its voices behind (B-22).
     */
    private fun remake(profileId: String) {
        val voices =
            query(
                "SELECT embedding FROM speakers WHERE profile_id = ? AND auto_named = 0 AND embedding IS NOT NULL",
                profileId,
            ) { floats(it.getBytes(1)) }
        if (voices.isEmpty()) {
            update("UPDATE speakers SET name = NULL, auto_named = 0 WHERE profile_id = ? AND auto_named = 1", profileId)
            update("DELETE FROM profiles WHERE id = ?", profileId)
            return
        }
        update(
            "UPDATE profiles SET embedding = ?, samples = ? WHERE id = ?",
            blob(VoiceMatching.mean(voices)),
            voices.size,
            profileId,
        )
    }

    /** A new meeting's voices named by the profiles they match (B-19), marked as named by a profile. */
    private fun nameByProfiles(meetingId: String) {
        val profiles = profiles()
        val voices =
            speakers(meetingId)
                .filter {
                    it.id.startsWith(VOICE) && it.name == null && it.embedding != null &&
                        it.embedding.isNotEmpty()
                }.associate { it.id to it.embedding!! }
        val byId = profiles.associateBy { it.id }
        for ((voice, profile) in VoiceMatching.match(voices, profiles.associate { it.id to it.embedding })) {
            update(
                "UPDATE speakers SET name = ?, profile_id = ?, auto_named = 1 WHERE meeting_id = ? AND id = ?",
                byId.getValue(profile).name,
                profile,
                meetingId,
                voice,
            )
        }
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

/** A voice of the call, as the pipeline names it: `voice-1`, `voice-2`, … */
private const val VOICE = "voice-"
