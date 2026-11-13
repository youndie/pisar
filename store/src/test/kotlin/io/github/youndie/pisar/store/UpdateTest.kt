package io.github.youndie.pisar.store

import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What an update does to the owner's data (B-31): it opens it. The data directory is outside the bundle,
 * so replacing the app leaves it alone, and the one thing a new build does to it is migrate the store. So
 * a meeting written by the first schema has to come through every migration since, whole — this test
 * starts from schema 1 whatever the current one is, so each migration added later is held to it too.
 */
class UpdateTest {
    private val root: File = Files.createTempDirectory("pisar-update").toFile()
    private val database = root.resolve("pisar.db")
    private val id = "20261101-100000-aaaa0001"

    @AfterTest
    fun clean() {
        root.deleteRecursively()
    }

    /** The store as the first build wrote it: one meeting, the owner and a named voice, its profile, audio. */
    private fun writtenByTheFirstSchema() {
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { c ->
            c.createStatement().use { s ->
                Schema.migrations[0]
                    .split(';')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach(s::executeUpdate)
                s.executeUpdate("PRAGMA user_version = 1")
                listOf(
                    "INSERT INTO meetings VALUES ('$id', 'Планёрка', '2026-11-01T10:00:00Z', 'us.zoom.xos', 600.0, " +
                        "'/recordings/$id', 'parakeet-tdt-0.6b-v3', 'wespeaker-resnet34-lm', '2026-11-01T10:20:00Z')",
                    "INSERT INTO participants VALUES ('$id', 0, 'Аня')",
                    "INSERT INTO profiles VALUES ('profile-1', 'Аня', X'0000803F00000000', '2026-11-01T10:21:00Z')",
                    "INSERT INTO speakers VALUES ('$id', 'me', NULL, NULL, 120.0, NULL)",
                    "INSERT INTO speakers VALUES ('$id', 'voice-1', 'Аня', 'profile-1', 300.0, X'0000803F00000000')",
                    "INSERT INTO segments VALUES ('$id', 0, 'microphone', 0.0, 4.0, 'me', 'переносим релиз на пятницу')",
                    "INSERT INTO segments VALUES ('$id', 1, 'call', 4.0, 9.0, 'voice-1', 'согласна, релиз в пятницу')",
                    "INSERT INTO audio_files VALUES ('$id', 'call', '/recordings/$id/call.wav', 19200044)",
                ).forEach(s::executeUpdate)
            }
        }
    }

    @Test
    fun `a meeting written by the first schema comes through every migration since, whole and searchable`() {
        writtenByTheFirstSchema()
        MeetingStore.open(database).use { store ->
            assertEquals(Schema.version, store.schemaVersion)
            assertEquals(
                listOf(
                    Meeting(
                        id,
                        "Планёрка",
                        Instant.parse("2026-11-01T10:00:00Z"),
                        "us.zoom.xos",
                        600.0,
                        File("/recordings/$id"),
                        "parakeet-tdt-0.6b-v3",
                        "wespeaker-resnet34-lm",
                        listOf("Аня"),
                    ),
                ),
                store.meetings(),
            )
            assertEquals(
                listOf(
                    Speaker(id, "me", null, 120.0, null, null, autoNamed = false),
                    Speaker(id, "voice-1", "Аня", 300.0, floatArrayOf(1f, 0f), "profile-1", autoNamed = false),
                ),
                store.speakers(id),
            )
            assertEquals(
                listOf(
                    Segment(id, 0.0, 4.0, "me", null, "переносим релиз на пятницу"),
                    Segment(id, 4.0, 9.0, "voice-1", "Аня", "согласна, релиз в пятницу"),
                ),
                store.segments(id),
            )
            assertEquals(
                listOf(Profile("profile-1", "Аня", 1, floatArrayOf(1f, 0f), Instant.parse("2026-11-01T10:21:00Z"))),
                store.profiles(),
            )
            assertEquals(listOf(AudioFile(id, "call", File("/recordings/$id/call.wav"), 19_200_044)), store.audio(id))
            assertEquals(2, store.search("релиз пятница").size)
        }
    }
}
