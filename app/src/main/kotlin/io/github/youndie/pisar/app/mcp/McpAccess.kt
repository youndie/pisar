package io.github.youndie.pisar.app.mcp

import io.github.youndie.pisar.mcp.LiveMeetings
import io.github.youndie.pisar.mcp.PisarMcpServer
import io.github.youndie.pisar.mcp.PisarTools
import io.github.youndie.pisar.store.MeetingStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.FileAttribute
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.EnumSet

/** Whether agents can reach the meetings, as `Settings` shows it. */
sealed interface McpState {
    /** `Settings_McpOff`; [reason] says why it is off when the owner did not turn it off. */
    data class Off(
        val reason: String? = null,
    ) : McpState

    /** `Settings_McpOn`: the address and the token a client needs, and when a tool was last called. */
    data class On(
        val url: String,
        val token: String,
        val lastCallAt: Instant?,
    ) : McpState
}

/**
 * The MCP server in the app's process (B-24): off until the owner turns it on, then on at every launch
 * until they turn it off. The token is made once and kept in `mcp-token`, readable by its owner alone,
 * so a snippet pasted into a client keeps working across launches; a new one replaces it and the old
 * one stops working at once.
 */
class McpAccess(
    private val directory: File,
    private val store: MeetingStore,
    private val port: Int = PisarMcpServer.DEFAULT_PORT,
    private val now: () -> Instant = Instant::now,
    /** The meetings not stored yet, which get_live_transcript reads (B-79). */
    private val live: LiveMeetings = LiveMeetings.None,
) : AutoCloseable {
    private val mutable = MutableStateFlow<McpState>(McpState.Off())
    val state: StateFlow<McpState> = mutable.asStateFlow()
    private val enabledFile = directory.resolve("mcp-enabled")
    private val tokenFile = directory.resolve("mcp-token")
    private var server: PisarMcpServer? = null

    /** At launch: on again if the owner left it on. */
    fun restore() {
        if (enabledFile.isFile) turnOn()
    }

    @Synchronized
    fun turnOn() {
        if (server != null) return
        val token = token()
        val started = PisarMcpServer(PisarTools(store, live) { called() }, token, port)
        val bound =
            try {
                started.start()
            } catch (e: IOException) {
                started.close()
                val reason = "the port $port is taken: ${e.message}"
                // One line a person reads beside Settings' own; the engine's trace is not printed (B-37).
                System.err.println("pisar: MCP is off, $reason")
                mutable.value = McpState.Off(reason)
                return
            }
        server = started
        directory.mkdirs()
        enabledFile.writeText("on\n")
        mutable.value = McpState.On("http://${PisarMcpServer.LOOPBACK}:$bound/mcp", token, null)
    }

    @Synchronized
    fun turnOff() {
        server?.close()
        server = null
        enabledFile.delete()
        mutable.value = McpState.Off()
    }

    /** A fresh token; a running server restarts with it, so the old one is refused from now on. */
    @Synchronized
    fun newToken() {
        write(fresh())
        if (server != null) {
            server?.close()
            server = null
            turnOn()
        }
    }

    @Synchronized
    override fun close() {
        server?.close()
        server = null
    }

    @Synchronized
    private fun called() {
        val current = mutable.value
        if (current is McpState.On) mutable.value = current.copy(lastCallAt = now())
    }

    private fun token(): String =
        tokenFile
            .takeIf { it.isFile }
            ?.readText()
            ?.trim()
            ?.takeIf { it.isNotEmpty() } ?: fresh().also(::write)

    /** Written beside its place readable by its owner alone, then moved over it in one step. */
    private fun write(token: String) {
        directory.mkdirs()
        val temp = Files.createTempFile(directory.toPath(), ".mcp-token", ".tmp", ownerOnly(directory.toPath()))
        Files.writeString(temp, token + "\n")
        Files.move(temp, tokenFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun fresh(): String =
        ByteArray(
            32,
        ).also { SecureRandom().nextBytes(it) }.let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
}

/**
 * A new file readable by the user the app runs as and by nobody else, through the view [directory]'s file
 * system has (B-62): POSIX `rw-------` on macOS; on Windows an ACL of one allow entry, that user's. An
 * ACL given when the file is created replaces what the directory would pass down, so nothing is inherited.
 */
internal fun ownerOnly(directory: Path): FileAttribute<*> {
    val fs = directory.fileSystem
    if ("posix" in fs.supportedFileAttributeViews()) {
        return PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
    }
    val user = fs.userPrincipalLookupService.lookupPrincipalByName(System.getProperty("user.name"))
    val entry =
        AclEntry
            .newBuilder()
            .setType(AclEntryType.ALLOW)
            .setPrincipal(user)
            .setPermissions(OWNER_ACCESS)
            .build()
    return object : FileAttribute<List<AclEntry>> {
        override fun name() = "acl:acl"

        override fun value() = listOf(entry)
    }
}

/** Read and replace the file, and its ACL; no execute. */
private val OWNER_ACCESS: Set<AclEntryPermission> =
    EnumSet.of(
        AclEntryPermission.READ_DATA,
        AclEntryPermission.WRITE_DATA,
        AclEntryPermission.APPEND_DATA,
        AclEntryPermission.READ_ATTRIBUTES,
        AclEntryPermission.WRITE_ATTRIBUTES,
        AclEntryPermission.READ_NAMED_ATTRS,
        AclEntryPermission.WRITE_NAMED_ATTRS,
        AclEntryPermission.READ_ACL,
        AclEntryPermission.WRITE_ACL,
        AclEntryPermission.DELETE,
        AclEntryPermission.SYNCHRONIZE,
    )

/** What the owner pastes into a client (`Settings_McpOn`). */
object McpSnippets {
    fun claudeCode(
        url: String,
        token: String,
    ): String = "claude mcp add --transport http pisar $url --header \"Authorization: Bearer $token\""

    fun json(
        url: String,
        token: String,
    ): String =
        """
        {
          "mcpServers": {
            "pisar": {
              "type": "http",
              "url": "$url",
              "headers": { "Authorization": "Bearer $token" }
            }
          }
        }
        """.trimIndent()
}
