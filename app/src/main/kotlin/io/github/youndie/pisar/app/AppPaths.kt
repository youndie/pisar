package io.github.youndie.pisar.app

import io.github.youndie.pisar.pipeline.defaultDataDirectory
import java.io.File

/**
 * Where the app keeps its data and finds its companion. `PISAR_DATA` and `PISAR_COMPANION` override
 * both. The companion is the one the bundle carries in its resources (B-30), which Compose names in
 * `compose.application.resources.dir`; without it — a test, a run of the classes — the package's
 * debug build beside `app/`.
 */
data class AppPaths(
    val data: File,
    val companion: File,
    /** The models; `PISAR_MODELS` points them elsewhere, such as a cache that already holds them. */
    val models: File = data.resolve("models"),
) {
    val companionLog: File get() = data.resolve("logs/companion.log")
    val lastSource: File get() = data.resolve("last-source.json")
    val store: File get() = data.resolve("pisar.db")

    companion object {
        private const val COMPANION = "pisar-companion"

        fun fromEnvironment(
            env: Map<String, String> = System.getenv(),
            home: File = File(System.getProperty("user.home")),
            workingDirectory: File = File(System.getProperty("user.dir")),
            resources: File? = System.getProperty("compose.application.resources.dir")?.let(::File),
            os: String = System.getProperty("os.name"),
        ): AppPaths {
            // The platform's per-user application data unless PISAR_DATA says otherwise (B-67).
            val data = env["PISAR_DATA"]?.let(::File) ?: defaultDataDirectory(os, env, home)
            return AppPaths(
                data = data,
                companion =
                    env["PISAR_COMPANION"]?.let(::File)
                        ?: resources?.resolve(COMPANION)?.takeIf { it.isFile }
                        ?: workingDirectory.absoluteFile.parentFile.resolve(
                            "companion-macos/.build/debug/$COMPANION",
                        ),
                models = env["PISAR_MODELS"]?.let(::File) ?: data.resolve("models"),
            )
        }
    }
}
