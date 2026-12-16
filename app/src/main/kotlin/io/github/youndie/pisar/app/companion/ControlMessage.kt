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
    val inputs: List<Input>? = null,
    val peak: Float? = null,
    val grants: Grants? = null,
) {
    @Serializable
    data class Source(
        val id: String,
        val name: String,
        val bundleId: String? = null,
    )

    /** An audio input the microphone channel can be taken from (protocol 0.2): its device UID and name. */
    @Serializable
    data class Input(
        val id: String,
        val name: String,
        val isDefault: Boolean = false,
    )

    /**
     * What the system allows the app (protocol 0.4, B-49): each of [microphone] and [systemAudio] is
     * [GRANTED], [DENIED] or [UNDETERMINED] — not asked yet, or for the system's audio not known, since its
     * preflight says only whether it is granted.
     */
    @Serializable
    data class Grants(
        val microphone: String,
        val systemAudio: String,
    ) {
        companion object {
            const val GRANTED = "granted"
            const val DENIED = "denied"
            const val UNDETERMINED = "undetermined"
        }
    }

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

        fun listInputs(id: Int) = ControlMessage("listInputs", id = id)

        fun monitor(
            id: Int,
            microphone: String = "default",
        ) = ControlMessage("monitor", id = id, microphone = microphone)

        fun checkPermissions(id: Int) = ControlMessage("checkPermissions", id = id)

        /** [permission] is `microphone` or `systemAudio`. */
        fun requestPermission(
            id: Int,
            permission: String,
        ) = ControlMessage("requestPermission", id = id, permission = permission)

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

        fun inputs(
            id: Int,
            inputs: List<Input>,
        ) = ControlMessage("inputs", id = id, inputs = inputs)

        fun monitoring(id: Int) = ControlMessage("monitoring", id = id)

        fun level(
            channel: String,
            peak: Float,
        ) = ControlMessage("level", channel = channel, peak = peak)

        /** Every other process that held a microphone during the recording let go of it (0.3, B-76). */
        fun micReleased() = ControlMessage("micReleased")

        /** One took a microphone again after `micReleased` (0.3). */
        fun micTaken() = ControlMessage("micTaken")

        /** The answer to `checkPermissions` and to `requestPermission` (0.4). */
        fun permissions(
            id: Int,
            grants: Grants,
        ) = ControlMessage("permissions", id = id, grants = grants)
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
        /** 0.2 added the inputs, the microphone's monitor and `level` (B-35); 0.3 `micReleased` and `micTaken` (B-76); 0.4 the permissions (B-49). */
        val CURRENT = ProtocolVersion(0, 4)

        fun parse(text: String): ProtocolVersion? =
            text.split('.').takeIf { it.size == 2 }?.let { (a, b) ->
                ProtocolVersion(a.toIntOrNull() ?: return null, b.toIntOrNull() ?: return null)
            }
    }
}
