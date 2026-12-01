package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.toon.theme.ToonTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

private object Idle : RecordingActions {
    override fun openSetup() = Unit

    override fun choose(source: String) = Unit

    override fun chooseMicrophone(microphone: String) = Unit

    override fun retitle(title: String) = Unit

    override fun expect(names: String) = Unit

    override fun confirm() = Unit

    override fun cancel() = Unit

    override fun dismiss() = Unit

    override fun stop() = Unit

    override fun quickStart() = Unit
}

/** What the screens say that depends on the system (B-69): the Mac's words stay the design's. */
@OptIn(ExperimentalTestApi::class)
class HostTest {
    @Test
    fun `the system is read from os name`() {
        assertEquals(Host.Windows, Host.of("Windows 11"))
        assertEquals(Host.Mac, Host.of("Mac OS X"))
    }

    @Test
    fun `a Mac shortcut reads in Ctrl on Windows and stays on the Mac`() {
        assertEquals("Ctrl+F", Host.Windows.keys("⌘F"))
        assertEquals("Ctrl+Shift+R", Host.Windows.keys("⌘⇧R"))
        assertEquals("⌘⇧R", Host.Mac.keys("⌘⇧R"))
    }

    @Test
    fun `a refusal is the system's permission when either companion says so`() {
        assertTrue(isPermissionRefusal("the tap: no permission"))
        assertTrue(
            isPermissionRefusal(
                "the microphone: Initialize: access denied (0x80070005); Windows Settings > Privacy > Microphone",
            ),
        )
        assertFalse(isPermissionRefusal("process loopback for pid 4: failed: 0x88890008"))
    }

    private fun ComposeUiTest.awaitText(text: String) {
        repeat(300) {
            mainClock.advanceTimeByFrame()
            if (onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(10)
        }
        fail("«$text» never appeared")
    }

    private fun ComposeUiTest.has(text: String) =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `on Windows the screens speak of this computer and its settings, never of a Mac`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            var shown by mutableStateOf<RecordingState>(RecordingState.Idle)
            setContent {
                CompositionLocalProvider(LocalHost provides Host.Windows) { ToonTheme { RecordingScreen(shown, Idle) } }
            }
            awaitText("Всё остаётся на этом компьютере.")
            assertFalse(has("Mac"))
            shown =
                RecordingState.StartFailed(
                    "capture_failed",
                    "the microphone: Initialize: access denied (0x80070005); Windows Settings > Privacy > Microphone",
                )
            awaitText("Нет доступа к микрофону: Windows не дала разрешение на запись.")
            assertFalse(has("macOS"))
        }

    @Test
    fun `on the Mac the words are the design's`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalHost provides Host.Mac) {
                    ToonTheme { RecordingScreen(RecordingState.Idle, Idle) }
                }
            }
            awaitText("Всё остаётся на этом Mac.")
            assertTrue(onAllNodesWithTag("Library_Empty").fetchSemanticsNodes().isNotEmpty())
        }
}
