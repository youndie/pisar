package io.github.youndie.pisar.app

import java.io.File

/**
 * Where the app keeps its data and finds its companion. `PISAR_DATA` and `PISAR_COMPANION` override
 * both. The companion's default is the package's debug build beside `app/`, which is where
 * `./gradlew :app:run` runs from; inside a bundle it is packaging's to place (B-30).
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
        fun fromEnvironment(
            env: Map<String, String> = System.getenv(),
            home: File = File(System.getProperty("user.home")),
            workingDirectory: File = File(System.getProperty("user.dir")),
        ): AppPaths {
            val data = env["PISAR_DATA"]?.let(::File) ?: home.resolve("Library/Application Support/pisar")
            return AppPaths(
                data = data,
                companion =
                    env["PISAR_COMPANION"]?.let(::File)
                        ?: workingDirectory.absoluteFile.parentFile.resolve(
                            "companion-macos/.build/debug/pisar-companion",
                        ),
                models = env["PISAR_MODELS"]?.let(::File) ?: data.resolve("models"),
            )
        }
    }
}
