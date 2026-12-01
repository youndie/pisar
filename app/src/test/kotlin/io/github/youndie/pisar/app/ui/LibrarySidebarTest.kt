package io.github.youndie.pisar.app.ui

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.youndie.toon.theme.ToonTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The library's sidebar, as the window drives it (B-73). */
@OptIn(ExperimentalTestApi::class)
class LibrarySidebarTest {
    @Test
    fun `the search field takes the focus the window asks for on command K`() =
        runComposeUiTest {
            val search = FocusRequester()
            setContent {
                ToonTheme {
                    LibrarySidebar(emptyList(), 300.dp, "", {}, settingsOpen = false, onNav = {}, searchFocus = search)
                }
            }
            assertEquals(0, onAllNodes(isFocused()).fetchSemanticsNodes().size)
            runOnIdle { search.requestFocus() }
            waitForIdle()
            assertEquals(1, onAllNodes(isFocused()).fetchSemanticsNodes().size)
        }
}
