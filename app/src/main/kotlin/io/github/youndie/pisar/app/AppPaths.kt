package io.github.youndie.pisar.app

import io.github.youndie.pisar.pipeline.defaultDataDirectory
import java.io.File

/**
 * Where the app keeps its data and finds its companion. `PISAR_DATA` and `PISAR_COMPANION` override
 * both. The companion is the one the bundle carries in its resources (B-30), which Compose names in
 * `compose.application.resources.dir`; without it — a test, a run of the classes — the development build
 * of the system's companion.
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

        /**
         * The companion of the system the app runs on, when no bundle carries one: on macOS SwiftPM's debug
         * build beside `app/`; on Windows the build `:app:buildCompanionWindows` makes under Gradle's home
         * (B-68).
         */
        private fun developmentCompanion(
            os: String,
            env: Map<String, String>,
            home: File,
            workingDirectory: File,
        ): File =
            if (os.startsWith("Windows")) {
                (env["GRADLE_USER_HOME"]?.let(::File) ?: home.resolve(".gradle"))
                    .resolve("caches/pisar/companion-windows/Release/$COMPANION.exe")
            } else {
                workingDirectory.absoluteFile.parentFile.resolve("companion-macos/.build/debug/$COMPANION")
            }

        /** The executable's name: `pisar-companion`, `pisar-companion.exe` on Windows. */
        fun companionName(os: String = System.getProperty("os.name")): String =
            if (os.startsWith("Windows")) "$COMPANION.exe" else COMPANION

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
                        ?: resources?.resolve(companionName(os))?.takeIf { it.isFile }
                        ?: developmentCompanion(os, env, home, workingDirectory),
                models = env["PISAR_MODELS"]?.let(::File) ?: data.resolve("models"),
            )
        }
    }
}
