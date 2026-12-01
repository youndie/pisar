package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The real companion binary of the system the tests run on, as a child process, when it has been built:
 * the handshake, the sources and the inputs need no permission. Capture does, and is measured in use
 * (B-03). On Windows the build names it in `pisar.companion` (`:app:buildCompanionWindows`, B-68); on
 * macOS it is SwiftPM's debug build beside `app/`.
 */
class RealCompanionTest {
    private val binary =
        System.getProperty("pisar.companion")?.let(::File)
            ?: File(System.getProperty("user.dir")).parentFile.resolve("companion-macos/.build/debug/pisar-companion")

    @Test
    fun `the app talks to the real companion over its pipes`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val process = OsCompanionProcess(binary, log)
        val client = CompanionClient(process.stdout, process.stdin, onAudio = {}, onEvent = {}, onClosed = {})
        try {
            assertEquals(ControlMessage.hello().protocol, client.handshake().toString())
            val sources = client.request { ControlMessage.listSources(it) }
            assertEquals("sources", sources.type)
            assertEquals("system", sources.sources?.first()?.id)
        } finally {
            client.close()
        }
    }

    @Test
    fun `the sheet's source list comes from the real companion`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val listed = CompanionSourceLister { OsCompanionProcess(binary, log) }.list()
        assertEquals(SystemSource.id, listed.first().id)
    }

    @Test
    fun `the sheet's inputs come from the real companion`() {
        if (!binary.canExecute()) return
        val log = Files.createTempFile("companion", ".log").toFile()
        val inputs = CompanionMicrophones { OsCompanionProcess(binary, log) }.inputs()
        // A machine may have no input at all; at most one of those it has is the default.
        kotlin.test.assertTrue(inputs.count { it.isDefault } <= 1, "$inputs")
    }
}
