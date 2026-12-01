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
    private val single: ByteArray = "one file of weights".toByteArray()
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
            createContext("/single") { ex ->
                ex.sendResponseHeaders(200, single.size.toLong())
                ex.responseBody.use { it.write(single) }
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
        val tar = ProcessBuilder(systemTar().path, "-cjf", out.path, "-C", src.parentFile.path, "pkg").start()
        check(tar.waitFor() == 0)
        return out.readBytes()
    }

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            "%02x".format(it)
        }

    private fun model(
        size: Long = archive.size.toLong(),
        sha256: String? = sha(archive),
        files: List<ModelFile> =
            listOf(
                ModelFile("model.onnx", sha("weights".toByteArray())),
                ModelFile("tokens.txt", sha("tokens".toByteArray())),
            ),
        at: String = url,
    ) = ModelPackage("test", "Test", "MIT", at, size, sha256, archive = true, directory = "pkg", files = files)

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
        val e =
            assertFailsWith<ModelException> {
                store.install(model(files = model().files + ModelFile("joiner.onnx", "0".repeat(64))))
            }
        assertEquals("contents", e.code)
        assertFalse(store.directory(model()).exists())
        assertTrue(models.listFiles().orEmpty().all { it.name == ".downloads" })
    }

    @Test
    fun `an archive whose digest the release does not state is checked by its files`() {
        val store = ModelStore(models)
        store.install(model(sha256 = null))
        assertTrue(store.isInstalled(model()))
    }

    @Test
    fun `a file inside the archive that is not the stated one installs nothing`() {
        val store = ModelStore(models)
        val wrong = listOf(ModelFile("model.onnx", "0".repeat(64)), model().files[1])
        val e = assertFailsWith<ModelException> { store.install(model(sha256 = null, files = wrong)) }
        assertEquals("checksum", e.code)
        assertFalse(store.directory(model()).exists())
    }

    @Test
    fun `a package that is one file is installed into its own directory`() {
        val store = ModelStore(models)
        val one =
            ModelPackage(
                "one",
                "One",
                "MIT",
                url.replace("/release", "/single"),
                single.size.toLong(),
                null,
                archive = false,
                directory = "one",
                files = listOf(ModelFile("weights.onnx", sha(single))),
            )
        store.install(one)
        assertEquals("one file of weights", store.file(one, "weights.onnx").readText())
        assertTrue(
            models
                .resolve(".downloads")
                .listFiles()
                .orEmpty()
                .isEmpty(),
        )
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

    @Test
    fun `the system's tar is macOS's own, or Windows' bsdtar under SystemRoot`() {
        assertEquals(File("/usr/bin/tar"), systemTar("Mac OS X", emptyMap()))
        assertEquals(
            File("D:\\Win", "System32\\tar.exe"),
            systemTar("Windows 11", mapOf("SystemRoot" to "D:\\Win")),
        )
        assertEquals(File("C:\\Windows", "System32\\tar.exe"), systemTar("Windows 11", emptyMap()))
    }
}
