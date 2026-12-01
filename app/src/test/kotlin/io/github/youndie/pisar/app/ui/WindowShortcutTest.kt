package io.github.youndie.pisar.app.ui

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The window's shortcuts, the ones the screens show (B-73). */
class WindowShortcutTest {
    @Test
    fun `command F finds, command K searches and command shift R stops, on the key going down`() {
        assertEquals(WindowShortcut.Find, windowShortcut(Key.F, down = true, command = true, shift = false))
        assertEquals(WindowShortcut.Search, windowShortcut(Key.K, down = true, command = true, shift = false))
        assertEquals(WindowShortcut.Stop, windowShortcut(Key.R, down = true, command = true, shift = true))
    }

    @Test
    fun `without command, with the wrong shift, or on the key going up, nothing`() {
        assertNull(windowShortcut(Key.R, down = true, command = false, shift = true))
        assertNull(windowShortcut(Key.R, down = true, command = true, shift = false))
        assertNull(windowShortcut(Key.F, down = true, command = true, shift = true))
        assertNull(windowShortcut(Key.R, down = false, command = true, shift = true))
        assertNull(windowShortcut(Key.K, down = true, command = true, shift = true))
        assertNull(windowShortcut(Key.J, down = true, command = true, shift = false))
    }
}
