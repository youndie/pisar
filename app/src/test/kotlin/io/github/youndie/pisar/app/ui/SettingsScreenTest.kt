package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.pisar.app.companion.ControlMessage.Grants
import io.github.youndie.pisar.app.mcp.McpAccess
import io.github.youndie.pisar.app.mcp.McpSnippets
import io.github.youndie.pisar.app.mcp.McpState
import io.github.youndie.pisar.app.recording.LiveSetting
import io.github.youndie.pisar.store.MeetingStore
import io.github.youndie.toon.theme.ToonTheme
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.fail

/** `Settings`' MCP part on its real content, with the real access behind it (B-24). */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenTest {
    private fun ComposeUiTest.awaitTag(tag: String) {
        repeat(300) {
            mainClock.advanceTimeByFrame()
            if (onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(10)
        }
        fail("$tag never appeared")
    }

    @Test
    fun `Settings_McpOff to Settings_McpOn and back, by hand, copying what a client needs`() {
        val data = Files.createTempDirectory("pisar-settings").toFile()
        val store = MeetingStore.open(data.resolve("pisar.db"))
        val access = McpAccess(data, store, port = 0)
        val copied = mutableListOf<String>()
        val actions =
            object : McpActions {
                override fun turnOn() = access.turnOn()

                override fun turnOff() = access.turnOff()

                override fun newToken() = access.newToken()

                override fun copy(text: String) {
                    copied += text
                }
            }
        try {
            runComposeUiTest {
                mainClock.autoAdvance = false
                setContent {
                    val state by access.state.collectAsState()
                    ToonTheme { SettingsScreen(state, actions) }
                }
                awaitTag("Settings_McpOff")
                onNodeWithTag("settings-mcp-on").performClick()
                awaitTag("Settings_McpOn")
                val on = assertIs<McpState.On>(access.state.value)
                onNodeWithTag("settings-copy-token").performClick()
                onNodeWithTag("settings-copy-command").performClick()
                assertEquals(listOf(on.token, McpSnippets.claudeCode(on.url, on.token)), copied)
                onNodeWithTag("settings-mcp-off").performClick()
                awaitTag("Settings_McpOff")
            }
        } finally {
            access.close()
            store.close()
        }
    }

    @Test
    fun `the audio's keeping is chosen from the storage section`() {
        val chosen = mutableListOf<Int?>()
        val none =
            object : McpActions {
                override fun turnOn() = Unit

                override fun turnOff() = Unit

                override fun newToken() = Unit

                override fun copy(text: String) = Unit
            }
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                ToonTheme {
                    SettingsScreen(McpState.Off(), none, retentionDays = null, onRetention = {
                        chosen +=
                            it
                    })
                }
            }
            awaitTag("settings-storage")
            // The kit's segmented control draws its labels; the first of four is «30 дней».
            onNodeWithTag("settings-retention").performMouseInput {
                moveTo(
                    androidx.compose.ui.geometry
                        .Offset(width / 8f, height / 2f),
                )
                press()
            }
            mainClock.advanceTimeBy(100)
            onNodeWithTag("settings-retention").performMouseInput { release() }
            mainClock.advanceTimeBy(500)
        }
        assertEquals(listOf<Int?>(30), chosen)
    }

    @Test
    fun `the last request is shown in the owner's time, or that there was none`() {
        assertEquals("Запросов с момента включения не было", lastCall(null, ZoneId.of("UTC")))
        assertEquals(
            "Последний запрос: 13.11, 15:05:03",
            lastCall(Instant.parse("2026-11-13T12:05:03Z"), ZoneId.of("Europe/Moscow")),
        )
    }

    @Test
    fun `the live transcript's switch is off at first, and turning it on is kept for the next start`() {
        val data = Files.createTempDirectory("pisar-settings-live").toFile()
        val setting = LiveSetting(data.resolve("live-transcript"))
        assertEquals(false, setting.read())
        val actions =
            object : McpActions {
                override fun turnOn() = Unit

                override fun turnOff() = Unit

                override fun newToken() = Unit

                override fun copy(text: String) = Unit
            }
        runComposeUiTest {
            setContent {
                var on by remember { mutableStateOf(setting.read()) }
                ToonTheme {
                    SettingsScreen(McpState.Off(), actions, live = on, onLive = {
                        on = it
                        setting.write(it)
                    })
                }
            }
            onNodeWithText("Текст во время звонка").performClick()
            waitForIdle()
        }
        assertEquals(true, setting.read())
    }

    private object NoMcp : McpActions {
        override fun turnOn() = Unit

        override fun turnOff() = Unit

        override fun newToken() = Unit

        override fun copy(text: String) = Unit
    }

    @Test
    fun `Settings_PermissionMissing shows the banner for a refused system audio, and each way out opens its own pane`() {
        val opened = mutableListOf<String>()
        runComposeUiTest {
            var permissions by mutableStateOf<SettingsPermissions?>(null)
            setContent { ToonTheme { SettingsScreen(McpState.Off(), NoMcp, permissions = permissions) } }
            // Windows, or an old companion: nothing is known, nothing is shown.
            onNodeWithTag("settings-permission-0").assertDoesNotExist()
            onNodeWithTag("settings-permission-banner").assertDoesNotExist()
            permissions = SettingsPermissions(Grants.GRANTED, Grants.GRANTED) { opened += it }
            waitForIdle()
            onNodeWithText("Разрешения".uppercase()).assertExists()
            onNodeWithTag("settings-permission-banner").assertDoesNotExist()
            onNodeWithTag("settings-permission-1").assertTextEquals("Звук системы, Разрешено").performClick()
            assertEquals(emptyList(), opened, "a granted permission has nowhere to go")
            // Not asked yet: no banner, the row says so and leads to the pane.
            permissions = SettingsPermissions(Grants.UNDETERMINED, Grants.UNDETERMINED) { opened += it }
            waitForIdle()
            onNodeWithTag("settings-permission-banner").assertDoesNotExist()
            onNodeWithTag("settings-permission-0").assertTextEquals("Микрофон, Ещё не спрашивали")
            onNodeWithTag("settings-permission-0").performClick()
            permissions = SettingsPermissions(Grants.GRANTED, Grants.DENIED) { opened += it }
            waitForIdle()
            onNodeWithTag("settings-permission-banner").assertExists()
            onNodeWithTag("settings-permission-1").assertTextEquals("Звук системы, Нет доступа")
            onNodeWithTag("settings-permission-open").performClick()
            onNodeWithTag("settings-permission-1").performClick()
        }
        assertEquals(listOf("microphone", "systemAudio", "systemAudio"), opened)
    }
}
