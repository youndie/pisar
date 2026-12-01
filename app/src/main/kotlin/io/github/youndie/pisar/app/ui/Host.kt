package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The system the app runs on, and what the screens say that depends on it (B-69). The design draws the
 * Mac's words, so on macOS every word stays the design's; on Windows the screens say «компьютер», name
 * Windows' settings, and show Ctrl for ⌘. Chosen once, by `os.name`; a test sets [LocalHost] to see the
 * other system's words.
 */
enum class Host {
    Mac,
    Windows,
    ;

    /** «на этом Mac» or «на этом компьютере». */
    val onThisMachine: String get() = if (this == Windows) "на этом компьютере" else "на этом Mac"

    /** A shortcut as the design writes it for the Mac, `⌘⇧R`, in this system's keys: `Ctrl+Shift+R`. */
    fun keys(mac: String): String {
        if (this == Mac) return mac
        val parts = mutableListOf<String>()
        var rest = mac
        while (rest.isNotEmpty()) {
            when (rest.first()) {
                '⌘' -> {
                    parts += "Ctrl"
                }

                '⇧' -> {
                    parts += "Shift"
                }

                '⌥' -> {
                    parts += "Alt"
                }

                else -> {
                    parts += rest
                    rest = ""
                    continue
                }
            }
            rest = rest.drop(1)
        }
        return parts.joinToString("+")
    }

    /** Why a start was refused for a permission: macOS refuses the system's audio, Windows the microphone. */
    val permissionRefused: String
        get() =
            if (this == Windows) {
                "Нет доступа к микрофону: Windows не дала разрешение на запись."
            } else {
                "Нет доступа к звуку системы: macOS не дала разрешение на запись."
            }

    /** What to check when a call never had a level. Loopback on Windows asks for no permission. */
    val silentCallHint: String
        get() =
            if (this == Windows) {
                "Проверьте, что звонок звучит на этом компьютере."
            } else {
                "Проверьте разрешение на захват звука в Системных настройках."
            }

    companion object {
        val current: Host = of(System.getProperty("os.name"))

        fun of(osName: String): Host = if (osName.startsWith("Windows")) Windows else Mac
    }
}

val LocalHost = staticCompositionLocalOf { Host.current }

/**
 * Whether a refused start's message is the system's permission: macOS' capture says "permission",
 * companion-windows says "access denied" (B-66, B-69).
 */
fun isPermissionRefusal(message: String): Boolean =
    message.lowercase().let {
        "permission" in it ||
            "access denied" in it
    }
