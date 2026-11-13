package io.github.youndie.pisar.pipeline

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A release asset served on loopback, behind a redirect as GitHub serves its assets. */
class ModelStoreTest {
    private val work: File = Files.createTempDirectory("pisar-models").toFile()
    private val archive: ByteArray = pack()
    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/release") { ex ->
                ex.responseHeaders.add("Location", "/asset")
                ex.sendResponseHeaders(302, -1)
                ex.close()
            }
            createContext("/asset") { ex ->
                ex.sendResponseHeaders(200, archive.size.toLong())
                ex.responseBody.use { it.write(archive) }
            }
            start()
        }
    private val url = "http://127.0.0.1:${server.address.port}/release"
    private val models = work.resolve("models")

    @AfterTest
    fun stop() = server.stop(0)

    /** `pkg/` with two files, as `tar -cjf` makes it. */
    private fun pack(): ByteArray {
        val src = work.resolve("src/pkg").apply { mkdirs() }
        src.resolve("model.onnx").writeText("weights")
        src.resolve("tokens.txt").writeText("tokens")
        val out = work.resolve("pkg.tar.bz2")
        val tar = ProcessBuilder("/usr/bin/tar", "-cjf", out.path, "-C", src.parentFile.path, "pkg").start()
        check(tar.waitFor() == 0)
        return out.readBytes()
    }

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            "%02x".format(it)
        }

    private fun model(
        size: Long = archive.size.toLong(),
        sha256: String = sha(archive),
        files: List<String> = listOf("model.onnx", "tokens.txt"),
        at: String = url,
    ) = ModelPackage("test", "Test", "MIT", at, size, sha256, "pkg", files)

    @Test
    fun `a package is downloaded, checked, unpacked and installed`() {
        val store = ModelStore(models)
        val progress = mutableListOf<Pair<Long, Long>>()
        assertFalse(store.isInstalled(model()))
        store.install(model()) { done, total -> progress += done to total }
        assertTrue(store.isInstalled(model()))
        assertEquals("weights", store.directory(model()).resolve("model.onnx").readText())
        assertEquals(archive.size.toLong() to archive.size.toLong(), progress.last())
        assertTrue(
            models
                .resolve(".downloads")
                .listFiles()
                .orEmpty()
                .isEmpty(),
        )
    }

    @Test
    fun `a digest that is not the stated one installs nothing`() {
        val store = ModelStore(models)
        val e = assertFailsWith<ModelException> { store.install(model(sha256 = "0".repeat(64))) }
        assertEquals("checksum", e.code)
        assertFalse(store.isInstalled(model()))
        assertTrue(
            models
                .resolve(".downloads")
                .listFiles()
                .orEmpty()
                .isEmpty(),
        )
    }

    @Test
    fun `a size that is not the stated one installs nothing`() {
        val store = ModelStore(models)
        assertEquals("size", assertFailsWith<ModelException> { store.install(model(size = archive.size + 1L)) }.code)
        assertEquals("size", assertFailsWith<ModelException> { store.install(model(size = archive.size - 1L)) }.code)
        assertFalse(store.directory(model()).exists())
    }

    @Test
    fun `a package without the files it should hold is not installed, and leaves nothing behind`() {
        val store = ModelStore(models)
        val e = assertFailsWith<ModelException> { store.install(model(files = listOf("model.onnx", "joiner.onnx"))) }
        assertEquals("contents", e.code)
        assertFalse(store.directory(model()).exists())
        assertTrue(models.listFiles().orEmpty().all { it.name == ".downloads" })
    }

    @Test
    fun `a refusal from the server is an error with its status`() {
        val e =
            assertFailsWith<ModelException> {
                ModelStore(
                    models,
                ).install(model(at = url.replace("/release", "/missing")))
            }
        assertEquals("http", e.code)
    }
}
