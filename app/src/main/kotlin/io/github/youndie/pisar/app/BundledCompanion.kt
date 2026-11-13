package io.github.youndie.pisar.app

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * The companion as something that can be run (B-30). Compose copies a bundle's resources after jpackage
 * and drops the executable bit on the way (`Contents/app/resources/pisar-companion` comes out
 * `rw-r--r--`), and a signed bundle cannot be changed in place. So a companion that is not executable is
 * copied to `<data>/bin`, made executable there, and run from there; its signature is inside the binary
 * and travels with it. The copy is made again whenever the bundled file's content changes — an update.
 */
object BundledCompanion {
    fun runnable(
        companion: File,
        data: File,
    ): File {
        if (!companion.isFile || companion.canExecute()) return companion
        val copy = data.resolve("bin/${companion.name}")
        if (!copy.isFile || digest(copy) != digest(companion)) {
            copy.parentFile.mkdirs()
            val temp = Files.createTempFile(copy.parentFile.toPath(), ".${companion.name}", ".tmp")
            Files.copy(companion.toPath(), temp, StandardCopyOption.REPLACE_EXISTING)
            Files.move(temp, copy.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
        if (!copy.canExecute()) copy.setExecutable(true, true)
        return copy
    }

    private fun digest(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
}
