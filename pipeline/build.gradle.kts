import java.net.URI
import java.security.MessageDigest

plugins {
    alias(wip.plugins.kotlinJvm)
    alias(wip.plugins.kotlinSerialization)
    id("io.github.youndie.sborka.jvm")
    id("io.github.youndie.sborka.lint")
    // Mutation testing (kaputt, through sborka): instruments nothing until `mutationTest` is named, and
    // then mutates the lines changed since origin/main. docs/README.md, «Mutation testing», says how.
    id("io.github.youndie.sborka.mutation")
}

/**
 * A jar that is a release asset, not a Maven artefact: fetched once by URL into Gradle's home and
 * checked against the digest the release states. A file already there with that digest is not fetched
 * again, so a machine that has it builds offline.
 */
abstract class PinnedJar : DefaultTask() {
    @get:Input
    abstract val url: Property<String>

    @get:Input
    abstract val sha256: Property<String>

    @get:OutputFile
    abstract val jar: RegularFileProperty

    @TaskAction
    fun fetch() {
        val file = jar.get().asFile
        if (file.isFile && digest(file) == sha256.get()) return
        file.parentFile.mkdirs()
        val part = File(file.path + ".part")
        URI(url.get()).toURL().openStream().use { input -> part.outputStream().use { input.copyTo(it) } }
        val got = digest(part)
        if (got != sha256.get()) {
            part.delete()
            throw GradleException("${url.get()}: sha256 $got, the release states ${sha256.get()}")
        }
        check(part.renameTo(file)) { "could not move $part to $file" }
    }

    private fun digest(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
}

// sherpa-onnx v2.0.1 (research §1.2): the Java API, and the native libraries of the OS the build runs on
// (B-67): one build carries one OS's library, as a jpackage bundle is one OS's anyway. Digests are the
// release assets' own, as GitHub's API states them.
val sherpaHome = gradle.gradleUserHomeDir.resolve("caches/pisar/sherpa-onnx-2.0.1")
val sherpaRelease = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.1"
val sherpaJvm =
    tasks.register<PinnedJar>("sherpaJvm") {
        url.set("$sherpaRelease/sherpa-onnx-jvm-2.0.1.jar")
        sha256.set("8320e2457b6e38dd624fb619d3552e11ef78ffeb394622056126b16f2fd99d12")
        jar.set(sherpaHome.resolve("sherpa-onnx-jvm-2.0.1.jar"))
    }
val (sherpaPlatform, sherpaNativeSha256) =
    if (providers.systemProperty("os.name").get().startsWith("Windows")) {
        "win-x64" to "536f1c09025996a780b22f972b2e56e0e8b2064e1ceb534456ea7eba0a6ae4cd"
    } else {
        "osx-aarch64" to "718a4ea4799341146ef9a0cc15daa70e6622ae4a16911952604035f396703499"
    }
val sherpaNative =
    tasks.register<PinnedJar>("sherpaNative") {
        url.set("$sherpaRelease/sherpa-onnx-native-lib-$sherpaPlatform-2.0.1.jar")
        sha256.set(sherpaNativeSha256)
        jar.set(sherpaHome.resolve("sherpa-onnx-native-lib-$sherpaPlatform-2.0.1.jar"))
    }

dependencies {
    implementation(files(sherpaJvm.flatMap { it.jar }, sherpaNative.flatMap { it.jar }))
    implementation(wip.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
}

// `./gradlew :pipeline:transcribe -Precording=<dir> [-Pmodels=<dir>] [-Pmerge=<distance>]`: one recording of B-14 through
// the pipeline, with its speed (B-17's measurement).
tasks.register<JavaExec>("transcribe") {
    group = "application"
    description = "Transcribes one recording directory and prints the timing"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.youndie.pisar.pipeline.TranscribeKt")
    val recording = providers.gradleProperty("recording")
    val models = providers.gradleProperty("models")
    val merge = providers.gradleProperty("merge")
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOfNotNull(recording.orNull) + (models.orNull?.let { listOf("--models", it) } ?: emptyList()) +
                (merge.orNull?.let { listOf("--merge", it) } ?: emptyList())
        },
    )
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
