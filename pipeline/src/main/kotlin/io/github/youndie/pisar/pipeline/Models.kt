package io.github.youndie.pisar.pipeline

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * One model the app downloads: a `.tar.bz2` release asset holding [directory], with the size and the
 * SHA-256 the release states for it (research §1.2, consequence 5). [files] are what must be in the
 * directory for the model to count as installed.
 */
public data class ModelPackage(
    val id: String,
    val name: String,
    val license: String,
    val url: String,
    val size: Long,
    val sha256: String,
    val directory: String,
    val files: List<String>,
)

/** The models the app may download — the app's only network traffic (D5). */
public object ModelManifest {
    private const val ASR_MODELS = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models"

    /** Read from the `asr-models` release of k2-fsa/sherpa-onnx through GitHub's API, 2026-11-13. */
    public val parakeetV3: ModelPackage =
        ModelPackage(
            id = "parakeet-tdt-0.6b-v3-int8",
            name = "NVIDIA Parakeet TDT 0.6B v3, int8",
            license = "CC-BY-4.0",
            url = "$ASR_MODELS/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2",
            size = 487_211_443,
            sha256 = "1495e91b59d7fc53ddca91f3431758ec99f8fa253fdb0e1e851be0f72b14b0f9",
            directory = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8",
            files = listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt"),
        )

    public val all: List<ModelPackage> = listOf(parakeetV3)
}

public class ModelException(
    public val code: String,
    message: String,
) : Exception(message)

/**
 * The models under [root], one directory per package. [install] downloads a package, checks its size
 * and digest before anything is unpacked, unpacks it with the system's `tar` beside the target and moves
 * it into place in one step, so a package is either whole or absent.
 */
public class ModelStore(
    public val root: File,
    private val http: HttpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build(),
    private val tar: File = File("/usr/bin/tar"),
) {
    public fun directory(model: ModelPackage): File = root.resolve(model.directory)

    public fun isInstalled(model: ModelPackage): Boolean = model.files.all { directory(model).resolve(it).isFile }

    /** Downloads and unpacks [model]; [progress] gets the bytes so far and the total. */
    public fun install(
        model: ModelPackage,
        progress: (done: Long, total: Long) -> Unit = { _, _ -> },
    ) {
        if (isInstalled(model)) return
        val downloads = root.resolve(".downloads").apply { mkdirs() }
        val archive = downloads.resolve(model.directory + ".tar.bz2.part")
        try {
            download(model, archive, progress)
            unpack(model, archive)
        } finally {
            archive.delete()
        }
    }

    private fun download(
        model: ModelPackage,
        archive: File,
        progress: (Long, Long) -> Unit,
    ) {
        val request = HttpRequest.newBuilder(URI(model.url)).GET().build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() != 200) {
            response.body().close()
            throw ModelException("http", "${model.url}: HTTP ${response.statusCode()}")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var done = 0L
        var reported = 0L
        response.body().use { input ->
            archive.outputStream().use { out ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    digest.update(buffer, 0, n)
                    done += n
                    if (done >
                        model.size
                    ) {
                        throw ModelException("size", "${model.url}: more than the ${model.size} bytes stated")
                    }
                    if (done - reported >= PROGRESS_STEP) {
                        progress(done, model.size)
                        reported = done
                    }
                }
            }
        }
        progress(done, model.size)
        if (done != model.size) throw ModelException("size", "${model.url}: $done bytes, ${model.size} stated")
        val got = digest.digest().joinToString("") { "%02x".format(it) }
        if (got != model.sha256) throw ModelException("checksum", "${model.url}: sha256 $got, ${model.sha256} stated")
    }

    private fun unpack(
        model: ModelPackage,
        archive: File,
    ) {
        val staging = Files.createTempDirectory(root.toPath(), ".unpack-").toFile()
        try {
            val process =
                ProcessBuilder(tar.path, "-xjf", archive.path, "-C", staging.path)
                    .redirectErrorStream(true)
                    .start()
            val output = process.inputStream.bufferedReader().readText()
            if (process.waitFor() != 0) throw ModelException("unpack", "tar failed on ${archive.name}: $output")
            val unpacked = staging.resolve(model.directory)
            val missing = model.files.filterNot { unpacked.resolve(it).isFile }
            if (missing.isNotEmpty()) throw ModelException("contents", "${model.directory} lacks $missing")
            directory(model).deleteRecursively()
            Files.move(unpacked.toPath(), directory(model).toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            throw ModelException("unpack", "${model.directory}: ${e.message}")
        } finally {
            staging.deleteRecursively()
        }
    }

    private companion object {
        const val PROGRESS_STEP = 1L shl 20
    }
}
