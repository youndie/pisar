package io.github.youndie.pisar.store

import java.sql.Connection

/**
 * The store's schema, one migration per version, applied in order and counted in SQLite's
 * `user_version`. A migration is never edited once merged; a change is the next one.
 */
internal object Schema {
    val migrations: List<String> =
        listOf(
            // 1 — B-20: meetings, who was expected, who spoke, what they said, where the audio is.
            """
            CREATE TABLE meetings (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                started_at TEXT NOT NULL,
                source TEXT NOT NULL,
                duration_seconds REAL NOT NULL,
                directory TEXT NOT NULL,
                transcript_model TEXT NOT NULL,
                diarizer TEXT,
                imported_at TEXT NOT NULL
            );
            CREATE TABLE participants (
                meeting_id TEXT NOT NULL REFERENCES meetings(id) ON DELETE CASCADE,
                position INTEGER NOT NULL,
                name TEXT NOT NULL,
                PRIMARY KEY (meeting_id, position)
            );
            CREATE TABLE profiles (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                embedding BLOB NOT NULL,
                created_at TEXT NOT NULL
            );
            CREATE TABLE speakers (
                meeting_id TEXT NOT NULL REFERENCES meetings(id) ON DELETE CASCADE,
                id TEXT NOT NULL,
                name TEXT,
                profile_id TEXT REFERENCES profiles(id) ON DELETE SET NULL,
                seconds REAL NOT NULL,
                embedding BLOB,
                PRIMARY KEY (meeting_id, id)
            );
            CREATE TABLE segments (
                meeting_id TEXT NOT NULL REFERENCES meetings(id) ON DELETE CASCADE,
                position INTEGER NOT NULL,
                channel TEXT NOT NULL,
                start_seconds REAL NOT NULL,
                end_seconds REAL NOT NULL,
                speaker_id TEXT NOT NULL,
                text TEXT NOT NULL,
                PRIMARY KEY (meeting_id, position),
                FOREIGN KEY (meeting_id, speaker_id) REFERENCES speakers(meeting_id, id)
            );
            CREATE TABLE audio_files (
                meeting_id TEXT NOT NULL REFERENCES meetings(id) ON DELETE CASCADE,
                channel TEXT NOT NULL,
                path TEXT NOT NULL,
                bytes INTEGER NOT NULL,
                PRIMARY KEY (meeting_id, channel)
            );
            """,
            // 2 — B-21: the search index, one row per segment, its text stemmed (research §1.5). The
            // rows are written in Kotlin; a store migrated here is indexed when it is opened.
            """
            CREATE VIRTUAL TABLE segment_index USING fts5(
                stems,
                meeting_id UNINDEXED,
                position UNINDEXED,
                tokenize = 'unicode61 remove_diacritics 2'
            );
            """,
            // 3 — B-19: a profile is the mean of the voices named after it; a voice can be named by a
            // profile rather than by a person, and the owner can undo that.
            """
            ALTER TABLE profiles ADD COLUMN samples INTEGER NOT NULL DEFAULT 1;
            ALTER TABLE speakers ADD COLUMN auto_named INTEGER NOT NULL DEFAULT 0;
            """,
            // 4 — B-44: when a meeting's audio went and why, which `Meeting_AudioDeleted` says.
            """
            CREATE TABLE audio_deletions (
                meeting_id TEXT PRIMARY KEY REFERENCES meetings(id) ON DELETE CASCADE,
                deleted_at TEXT NOT NULL,
                reason TEXT NOT NULL
            );
            """,
        )

    /** Applies what [connection]'s database has not seen yet; each migration in its own transaction. */
    fun migrate(connection: Connection) {
        val current =
            connection.createStatement().use {
                it.executeQuery("PRAGMA user_version").use { r ->
                    r.getInt(1)
                }
            }
        check(
            current <= migrations.size,
        ) { "the store is at version $current, newer than this app's ${migrations.size}" }
        for (version in current + 1..migrations.size) {
            connection.autoCommit = false
            try {
                connection.createStatement().use { s ->
                    migrations[version - 1]
                        .split(
                            ';',
                        ).map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach(s::executeUpdate)
                    s.executeUpdate("PRAGMA user_version = $version")
                }
                connection.commit()
            } catch (e: java.sql.SQLException) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }

    val version: Int get() = migrations.size
}
