package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.companion.WireFrame
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime

/** All system sound: the source the companion always lists first, and the one offered when nothing plays. */
val SystemSource = ControlMessage.Source("system", "All system sound")

/** What can be recorded now: the companion's `listSources`, or a fake in tests. */
fun interface SourceLister {
    /** Blocks on the companion; [CompanionException] when it cannot be asked. */
    fun list(): List<ControlMessage.Source>
}

/**
 * Asks a companion of its own for the source list: launched, asked, closed. The list needs no
 * permission (companion-macos, quirks), so the sheet can open on any Mac; a recording starts another
 * companion, so nothing from this one outlives the question.
 */
class CompanionSourceLister(
    private val launch: () -> CompanionProcess,
) : SourceLister {
    override fun list(): List<ControlMessage.Source> {
        val process = launch()
        val client = CompanionClient(process.stdout, process.stdin, onAudio = {}, onEvent = {}, onClosed = {})
        try {
            client.handshake()
            return client.request { ControlMessage.listSources(it) }.sources.orEmpty()
        } finally {
            client.close()
            process.destroy()
        }
    }
}

/** The source the last recording started with, for the menu bar's quick start. */
interface LastSource {
    fun read(): ControlMessage.Source?

    fun write(source: ControlMessage.Source)

    /** Remembers nothing: every quick start opens the sheet. */
    object None : LastSource {
        override fun read(): ControlMessage.Source? = null

        override fun write(source: ControlMessage.Source) = Unit
    }
}

/** [LastSource] in one JSON file; a file that is missing or unreadable is no last source. */
class FileLastSource(
    private val file: File,
) : LastSource {
    override fun read(): ControlMessage.Source? =
        try {
            file.takeIf { it.isFile }?.let {
                WireFrame.json.decodeFromString(
                    ControlMessage.Source.serializer(),
                    it.readText(),
                )
            }
        } catch (e: IOException) {
            null // unreadable is the same as never recorded: the quick start asks with the sheet instead
        } catch (e: SerializationException) {
            null // a file another version wrote: the same
        }

    override fun write(source: ControlMessage.Source) {
        file.parentFile?.mkdirs()
        file.writeText(WireFrame.json.encodeToString(ControlMessage.Source.serializer(), source) + "\n")
    }
}

private val MONTHS = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")

/** The sheet's prefilled title, the design's words: «Созвон 12 ноя, 18:10». */
fun defaultTitle(at: ZonedDateTime): String =
    "Созвон ${at.dayOfMonth} ${MONTHS[at.monthValue - 1]}, " +
        "${at.hour.toString().padStart(2, '0')}:${at.minute.toString().padStart(2, '0')}"
