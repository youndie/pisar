package io.github.youndie.pisar.app.ui

import androidx.compose.ui.input.key.Key

/**
 * What the window does on a key, the ones the screens show beside their controls (B-73): ⌘F opens the find
 * in a meeting, ⌘K goes to the library's search, ⌘⇧R stops a recording. ⌘ is Ctrl on Windows, and either is taken on both systems, as ⌘F
 * always was.
 */
enum class WindowShortcut { Find, Search, Stop }

/** The shortcut [key] makes with these modifiers, on its key-down; null when it is none of them. */
fun windowShortcut(
    key: Key,
    down: Boolean,
    command: Boolean,
    shift: Boolean,
): WindowShortcut? =
    when {
        !down || !command -> null
        key == Key.F && !shift -> WindowShortcut.Find
        key == Key.K && !shift -> WindowShortcut.Search
        key == Key.R && shift -> WindowShortcut.Stop
        else -> null
    }
