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

/** A file a model package must hold, and its SHA-256. */
public data class ModelFile(
    val name: String,
    val sha256: String,
)

/**
 * One model the app downloads (research §1.2, consequence 5): a release asset of [size] bytes — a
 * `.tar.bz2` holding [directory] when [archive], else the one file of [files] itself — and the SHA-256
 * of every file it must hold. [sha256] is the asset's own, where the release states one; GitHub states
 * none for assets older than its digests, and those are checked by their files alone.
 */
public data class ModelPackage(
    val id: String,
    val name: String,
    val license: String,
    val url: String,
    val size: Long,
    val sha256: String?,
    val archive: Boolean,
    val directory: String,
    val files: List<ModelFile>,
) {
    init {
        require(archive || files.size == 1) { "$id: a package that is not an archive is one file" }
    }

    public fun file(name: String): ModelFile = files.single { it.name == name }
}

/**
 * The models the app may download — the app's only network traffic (D5). Read 2026-11-13: sizes and the
 * archive digest from the releases of k2-fsa/sherpa-onnx through GitHub's API; the files' digests from
 * the packages the B-34 pre-run downloaded from these URLs.
 */
public object ModelManifest {
    private const val RELEASES = "https://github.com/k2-fsa/sherpa-onnx/releases/download"

    public val parakeetV3: ModelPackage =
        ModelPackage(
            id = "parakeet-tdt-0.6b-v3-int8",
            name = "NVIDIA Parakeet TDT 0.6B v3, int8",
            license = "CC-BY-4.0",
            url = "$RELEASES/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2",
            size = 487_211_443,
            sha256 = "1495e91b59d7fc53ddca91f3431758ec99f8fa253fdb0e1e851be0f72b14b0f9",
            archive = true,
            directory = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8",
            files =
                listOf(
                    ModelFile("encoder.int8.onnx", "1afbe69c1ffdabee94755f42e4daf1d93549131a3da11356bda84fcef0f2c479"),
                    ModelFile("decoder.int8.onnx", "0222a86147299d4dee90edf95b6d13827edb42ad8b7c9cf0b2582f030937c0b5"),
                    ModelFile("joiner.int8.onnx", "cbd02f3696e9944970111fb439d9c3fd365a80374565f13f2b9c7007d253fc98"),
                    ModelFile("tokens.txt", "d58544679ea4bc6ac563d1f545eb7d474bd6cfa467f0a6e2c1dc1c7d37e3c35d"),
                ),
        )

    /** pyannote segmentation 3.0, the int8 graph: where speech is and how many overlap. */
    public val pyannoteSegmentation: ModelPackage =
        ModelPackage(
            id = "pyannote-segmentation-3.0-int8",
            name = "pyannote segmentation 3.0, int8",
            license = "MIT",
            url = "$RELEASES/speaker-segmentation-models/sherpa-onnx-pyannote-segmentation-3-0.tar.bz2",
            size = 6_958_444,
            sha256 = null,
            archive = true,
            directory = "sherpa-onnx-pyannote-segmentation-3-0",
            files =
                listOf(
                    ModelFile("model.int8.onnx", "d582f4b4c6b48205de7e0643c57df0df5615a3c176189be3fc461e9d18827b5d"),
                ),
        )

    /**
     * WeSpeaker ResNet34-LM on VoxCeleb: the voice embedding until 2026-11-14 (research §1.2, consequence
     * 7), kept for the studies that compare it; the app no longer downloads it.
     */
    public val wespeaker: ModelPackage =
        ModelPackage(
            id = "wespeaker-resnet34-lm",
            name = "WeSpeaker ResNet34-LM, VoxCeleb",
            // The model follows its dataset's licence: wenet-e2e/wespeaker@9fecd6c, docs/pretrained.md.
            license = "CC-BY-4.0",
            url = "$RELEASES/speaker-recongition-models/wespeaker_en_voxceleb_resnet34_LM.onnx",
            size = 26_530_550,
            sha256 = null,
            archive = false,
            directory = "wespeaker-resnet34-lm",
            files =
                listOf(
                    ModelFile(
                        "wespeaker_en_voxceleb_resnet34_LM.onnx",
                        "e9848563da86f263117134dfd7ad63c92355b37de492b55e325400c9d9c39012",
                    ),
                ),
        )

    /**
     * NVIDIA TitaNet small: the voice embedding since 2026-11-14 (B-06). On the hand-marked podcast
     * excerpt it separated host and guest as WeSpeaker did, in 45 s against 101 s. Size read from the
     * release through GitHub's API on 2026-11-14; the digest is of the file the B-34 pre-run downloaded
     * from this URL. Its licence is the NeMo toolkit's (the model's NGC page; NVIDIA/NeMo's LICENSE).
     */
    public val titanetSmall: ModelPackage =
        ModelPackage(
            id = "nemo-titanet-small",
            name = "NVIDIA TitaNet small",
            license = "Apache-2.0",
            url = "$RELEASES/speaker-recongition-models/nemo_en_titanet_small.onnx",
            size = 40_257_283,
            sha256 = null,
            archive = false,
            directory = "nemo-titanet-small",
            files =
                listOf(
                    ModelFile(
                        "nemo_en_titanet_small.onnx",
                        "ad4a1802485d8b34c722d2a9d04249662f2ece5d28a7a039063ca22f515a789e",
                    ),
                ),
        )

    /** The voice embedding the app diarizes with. */
    public val speakerEmbedding: ModelPackage = titanetSmall

    public val all: List<ModelPackage> = listOf(parakeetV3, pyannoteSegmentation, speakerEmbedding)
}

public class ModelException(
    public val code: String,
    message: String,
) : Exception(message)

/**
 * The system's `tar`, which reads bzip2 on both systems (B-61): `/usr/bin/tar` on macOS, and on Windows
 * the bsdtar that Windows 10 1803 and later carry in `System32`.
 */
public fun systemTar(
    os: String = System.getProperty("os.name"),
    env: Map<String, String> = System.getenv(),
): File =
    if (os.startsWith("Windows")) {
        File(env["SystemRoot"] ?: "C:\\Windows", "System32\\tar.exe")
    } else {
        File("/usr/bin/tar")
    }

/**
 * The models under [root], one directory per package. [install] downloads a package and checks its size
 * and, where stated, its digest; unpacks it with the system's `tar` beside the target; checks every file
 * it must hold against its digest; and moves it into place in one step — a package is whole or absent.
 */
public class ModelStore(
    public val root: File,
    private val http: HttpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build(),
    private val tar: File = systemTar(),
) {
    public fun directory(model: ModelPackage): File = root.resolve(model.directory)

    public fun file(
        model: ModelPackage,
        name: String,
    ): File = directory(model).resolve(model.file(name).name)

    /** Whether every file is there; their digests were checked when they were installed. */
    public fun isInstalled(model: ModelPackage): Boolean = model.files.all { directory(model).resolve(it.name).isFile }

    /** Downloads and installs [model]; [progress] gets the bytes so far and the total. */
    public fun install(
        model: ModelPackage,
        progress: (done: Long, total: Long) -> Unit = { _, _ -> },
    ) {
        if (isInstalled(model)) return
        val downloads = root.resolve(".downloads").apply { mkdirs() }
        val asset = downloads.resolve(model.id + ".part")
        val staging = Files.createTempDirectory(root.toPath(), ".unpack-").toFile()
        try {
            download(model, asset, progress)
            val unpacked = staging.resolve(model.directory)
            if (model.archive) {
                unpack(asset, staging)
            } else {
                unpacked.mkdirs()
                Files.move(asset.toPath(), unpacked.resolve(model.files.single().name).toPath())
            }
            check(model, unpacked)
            directory(model).deleteRecursively()
            Files.move(unpacked.toPath(), directory(model).toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            throw ModelException("install", "${model.id}: ${e.message}")
        } finally {
            asset.delete()
            staging.deleteRecursively()
        }
    }

    private fun download(
        model: ModelPackage,
        asset: File,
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
            asset.outputStream().use { out ->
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
        val got = hex(digest.digest())
        if (model.sha256 != null && got != model.sha256) {
            throw ModelException("checksum", "${model.url}: sha256 $got, ${model.sha256} stated")
        }
    }

    private fun unpack(
        archive: File,
        into: File,
    ) {
        val process =
            ProcessBuilder(tar.path, "-xjf", archive.path, "-C", into.path)
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.bufferedReader().readText()
        if (process.waitFor() != 0) throw ModelException("unpack", "tar failed on ${archive.name}: $output")
    }

    /** Every file the package must hold is there with its digest. */
    private fun check(
        model: ModelPackage,
        unpacked: File,
    ) {
        val missing = model.files.filterNot { unpacked.resolve(it.name).isFile }
        if (missing.isNotEmpty()) {
            throw ModelException(
                "contents",
                "${model.directory} lacks ${missing.map { it.name }}",
            )
        }
        for (f in model.files) {
            val got = sha256(unpacked.resolve(f.name))
            if (got !=
                f.sha256
            ) {
                throw ModelException("checksum", "${model.directory}/${f.name}: sha256 $got, ${f.sha256} stated")
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return hex(digest.digest())
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private companion object {
        const val PROGRESS_STEP = 1L shl 20
    }
}
