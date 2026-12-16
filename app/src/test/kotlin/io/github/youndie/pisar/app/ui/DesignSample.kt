package io.github.youndie.pisar.app.ui

import io.github.youndie.toon.component.ToonSidebarGroup
import io.github.youndie.toon.component.ToonSidebarItem
import io.github.youndie.toon.component.ToonSidebarSnippet
import io.github.youndie.toon.component.ToonSpeakerKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The design's sample (`reference/design/project/pisar-sample.js`, exported to JSON by
 * `scripts/design-sample.mjs`), so a fixture draws the meetings the references draw (B-40).
 */
object DesignSample {
    private val root: JsonObject by lazy {
        val text = DesignSample::class.java.getResource("/design/pisar-sample.json")!!.readText()
        Json.parseToJsonElement(text).jsonObject
    }

    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.content

    /** The sidebar's library, as the sample lists it. */
    val library: List<ToonSidebarGroup> by lazy {
        root["library"]!!.jsonArray.map { g ->
            val group = g.jsonObject
            ToonSidebarGroup(
                group.str("label")!!,
                group["items"]!!.jsonArray.map {
                    val item = it.jsonObject
                    ToonSidebarItem(item.str("id")!!, item.str("title")!!, item.str("meta") ?: "")
                },
            )
        }
    }

    private val search: JsonObject by lazy { root["search"]!!.jsonObject }

    /** The sidebar's query that finds (`миграц`), the count beside it, and the one that finds nothing. */
    val query: String get() = search.str("q")!!
    val count: String get() = search.str("count")!!
    val nothing: String get() = search.str("none")!!

    /** The search's results as the sample lists them, each row with its snippet. */
    val results: List<ToonSidebarGroup> by lazy {
        search["results"]!!.jsonArray.map { g ->
            val group = g.jsonObject
            ToonSidebarGroup(
                group.str("label")!!,
                group["items"]!!.jsonArray.map {
                    val item = it.jsonObject
                    val snip = item["snip"]?.jsonArray?.map { p -> p.jsonPrimitive.content }
                    ToonSidebarItem(
                        item.str("id")!!,
                        item.str("title")!!,
                        item.str("meta") ?: "",
                        snip?.let { p -> ToonSidebarSnippet(p[0], p[1], p[2]) },
                    )
                },
            )
        }
    }

    /** The people screen's rows as `PisarSpeakersView` lists them: the owner, then the sample's people. */
    val people: List<PersonRow> by lazy {
        listOf(PersonRow("Я", "Я", ToonSpeakerKind.Me, 0, 0, 1, 31, "сегодня")) +
            root["people"]!!.jsonArray.map {
                val p = it.jsonObject
                PersonRow(
                    p.str("name")!!,
                    p.str("letter")!!,
                    ToonSpeakerKind.Named,
                    p["shape"]!!.jsonPrimitive.int,
                    p["color"]!!.jsonPrimitive.int,
                    p["profiles"]!!.jsonPrimitive.int,
                    p["meetings"]!!.jsonPrimitive.int,
                    p.str("last")!!,
                    if (p["profiles"]!!.jsonPrimitive.int > 0) p.str("id") else null,
                )
            }
    }

    /** The sample's meeting key for the find in it. */
    fun find(key: String): String = root[key]!!.jsonObject.str("find") ?: ""

    /**
     * Meeting [key] as `PisarMeetingView` builds it: a line is `speaker|text`; a turn starts 4 s in and
     * each line takes half a second a word plus 1.6 s; a speaker's consecutive lines are one turn.
     * [state] `AutoNamed` lists the sample's `autoNamed` voices for the banner; `UnnamedSpeakers` turns
     * its `unnamed` voices into «Голос N», as the design's `who()` does (B-51).
     */
    fun meeting(
        key: String,
        state: String = "",
    ): MeetingPage {
        val m = root[key]!!.jsonObject
        val speakers = m["speakers"]!!.jsonObject
        val lines =
            m.str("lines")!!.split('\n').mapNotNull { l ->
                val i = l.indexOf('|')
                if (i < 0) return@mapNotNull null
                val text = l.substring(i + 1).trim()
                if (text.isEmpty()) null else l.substring(0, i) to text
            }
        var at = 4.0
        val raw =
            lines.map { (sp, text) ->
                Triple(sp, at, text).also { at += text.split(Regex("\\s+")).size * .5 + 1.6 }
            }
        val said = raw.map { it.first }.toSet()
        val ids = m["participants"]?.jsonArray?.map { it.jsonPrimitive.content } ?: speakers.keys.toList()

        val unnamed = if (state == "UnnamedSpeakers") m["unnamed"]?.jsonObject.orEmpty() else emptyMap()

        fun person(id: String): MeetingPerson {
            val s = speakers[id]!!.jsonObject
            unnamed[id]?.jsonPrimitive?.content?.let { un ->
                val shape = s["shape"]?.jsonPrimitive?.int ?: 0
                return MeetingPerson(id, un, un.filter(Char::isDigit), ToonSpeakerKind.Unnamed, shape, 0)
            }
            val kind = if (s.str("kind") == "me") ToonSpeakerKind.Me else ToonSpeakerKind.Named
            val silent = id !in said
            return MeetingPerson(
                id,
                s.str("name")!!,
                s.str("letter")!!,
                if (silent) ToonSpeakerKind.Unnamed else kind,
                s["shape"]?.jsonPrimitive?.int ?: 0,
                s["color"]?.jsonPrimitive?.int ?: 0,
                silent,
            )
        }
        val people = ids.associateWith(::person)
        val turns = mutableListOf<MeetingTurn>()
        for ((sp, t, text) in raw) {
            val last = turns.lastOrNull()
            if (last != null && last.speaker.id == sp) {
                turns[turns.size - 1] = MeetingTurn(last.speaker, last.seconds, last.paragraphs + text)
            } else {
                turns += MeetingTurn(people[sp] ?: person(sp), t, listOf(text))
            }
        }
        val facts = m["meta"]!!.jsonArray.map { it.jsonPrimitive.content } + voices(said.size)
        val auto =
            if (state == "AutoNamed") {
                m["autoNamed"]!!.jsonArray.map { people.getValue(it.jsonPrimitive.content) }
            } else {
                emptyList()
            }
        return MeetingPage(
            m.str("title")!!,
            facts,
            ids.map { people.getValue(it) },
            turns,
            at,
            autoNamed = auto,
            unnamed = unnamed.keys.toList(),
        )
    }
}
