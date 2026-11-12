package io.github.youndie.pisar.app.companion

import kotlinx.serialization.Serializable

/**
 * A control message of the companion protocol: one JSON object with a `type`
 * (endpoint-companion-protocol). One flat class with optional fields, the same shape as the
 * companion's Swift struct, so a field a newer minor version adds is ignored rather than refused.
 */
@Serializable
data class ControlMessage(
    val type: String,
    val id: Int? = null,
    val role: String? = null,
    val protocol: String? = null,
    val sources: List<Source>? = null,
    val source: String? = null,
    val microphone: String? = null,
    val code: String? = null,
    val message: String? = null,
    val channel: String? = null,
    val flatSinceNanos: Long? = null,
    val which: String? = null,
    val permission: String? = null,
) {
    @Serializable
    data class Source(
        val id: String,
        val name: String,
        val bundleId: String? = null,
    )

    companion object {
        // What the app sends.
        fun hello(version: ProtocolVersion = ProtocolVersion.CURRENT) =
            ControlMessage("hello", role = "app", protocol = version.toString())

        fun listSources(id: Int) = ControlMessage("listSources", id = id)

        fun start(
            id: Int,
            source: String,
            microphone: String = "default",
        ) = ControlMessage("start", id = id, source = source, microphone = microphone)

        fun stop(id: Int) = ControlMessage("stop", id = id)

        // What the companion sends; here so the app's tests can name what they expect to read.
        fun companionHello(version: ProtocolVersion = ProtocolVersion.CURRENT) =
            ControlMessage("hello", role = "companion", protocol = version.toString())

        fun sources(
            id: Int,
            sources: List<Source>,
        ) = ControlMessage("sources", id = id, sources = sources)

        fun started(id: Int) = ControlMessage("started", id = id)

        fun stopped(id: Int) = ControlMessage("stopped", id = id)

        fun error(
            code: String,
            message: String,
            id: Int? = null,
        ) = ControlMessage("error", id = id, code = code, message = message)

        fun silent(
            channel: String,
            flatSinceNanos: Long,
        ) = ControlMessage("silent", channel = channel, flatSinceNanos = flatSinceNanos)
    }
}

/** `major.minor`; two ends talk when their majors match. */
data class ProtocolVersion(
    val major: Int,
    val minor: Int,
) {
    fun isCompatibleWith(other: ProtocolVersion): Boolean = major == other.major

    override fun toString(): String = "$major.$minor"

    companion object {
        val CURRENT = ProtocolVersion(0, 1)

        fun parse(text: String): ProtocolVersion? =
            text.split('.').takeIf { it.size == 2 }?.let { (a, b) ->
                ProtocolVersion(a.toIntOrNull() ?: return null, b.toIntOrNull() ?: return null)
            }
    }
}
