package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.mcp.McpSnippets
import io.github.youndie.pisar.app.mcp.McpState
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale
import io.github.youndie.toon.tokens.ToonTypeSpec
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What the MCP part of `Settings` does. */
interface McpActions {
    fun turnOn()

    fun turnOff()

    fun newToken()

    /** Puts [text] on the clipboard. */
    fun copy(text: String)
}

/** The system clipboard, for the app. */
fun copyToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}

/**
 * The MCP part of `Settings` with plain controls (B-24): `Settings_McpOff`, and `Settings_McpOn` with the
 * address and the token, each with a copy button, the snippet for Claude Code and the JSON for other
 * clients, and when a tool was last called. The other parts of `Settings` are stage 5's.
 */
@Composable
fun SettingsScreen(
    state: McpState,
    actions: McpActions,
    modifier: Modifier = Modifier,
    retentionDays: Int? = null,
    onRetention: (Int?) -> Unit = {},
    zone: ZoneId = ZoneId.systemDefault(),
) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Storage(retentionDays, onRetention)
        Mcp(state, actions, zone)
    }
}

/** How long audio is kept (B-22): the part of `Settings`' storage section that exists. */
@Composable
private fun Storage(
    days: Int?,
    onChange: (Int?) -> Unit,
) {
    val choices = io.github.youndie.pisar.app.storage.AudioRetention.CHOICES
    Column(Modifier.testTag("settings-storage"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Line("Хранение аудио", ToonTypeScale.Title)
        Line("Расшифровка остаётся всегда; по сроку удаляются только записи звука.", ToonTypeScale.Label)
        io.github.youndie.toon.component.ToonRadioGroup(
            options = choices.map { if (it == null) "Хранить всегда" else "$it дней" },
            selected = choices.indexOf(days).coerceAtLeast(0),
            onSelectedChange = { onChange(choices[it]) },
            modifier = Modifier.testTag("settings-retention"),
        )
    }
}

@Composable
private fun Mcp(
    state: McpState,
    actions: McpActions,
    zone: ZoneId,
) {
    Box(contentAlignment = Alignment.TopStart) {
        when (state) {
            is McpState.Off -> {
                Column(Modifier.testTag("Settings_McpOff"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Line("Доступ для агентов (MCP)", ToonTypeScale.Title)
                    Line("Выключен: никакой клиент не видит созвоны.", ToonTypeScale.Body)
                    state.reason?.let { Line("Не удалось включить: $it", ToonTypeScale.Body) }
                    ToonButton("Включить", onClick = actions::turnOn, modifier = Modifier.testTag("settings-mcp-on"))
                }
            }

            is McpState.On -> {
                McpOn(state, actions, zone)
            }
        }
    }
}

@Composable
private fun McpOn(
    state: McpState.On,
    actions: McpActions,
    zone: ZoneId,
) {
    Column(Modifier.testTag("Settings_McpOn"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Line("Доступ для агентов (MCP)", ToonTypeScale.Title)
        Line("Адрес: ${state.url}", ToonTypeScale.Body)
        Line("Токен: ${state.token}", ToonTypeScale.Body)
        // A client that gets 401 starts OAuth instead of saying the token is wrong (research §1.3).
        Line(
            "Токен передаётся заголовком Authorization: Bearer. Если клиент предлагает войти через OAuth, " +
                "значит, токен в нём указан неверно.",
            ToonTypeScale.Label,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToonButton(
                "Копировать адрес",
                onClick = { actions.copy(state.url) },
                modifier = Modifier.testTag("settings-copy-url"),
            )
            ToonButton("Копировать токен", onClick = {
                actions.copy(state.token)
            }, modifier = Modifier.testTag("settings-copy-token"))
        }
        Line("Для Claude Code:", ToonTypeScale.Label)
        Line(McpSnippets.claudeCode(state.url, state.token), ToonTypeScale.Body)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToonButton(
                "Копировать команду",
                onClick = { actions.copy(McpSnippets.claudeCode(state.url, state.token)) },
                modifier = Modifier.testTag("settings-copy-command"),
            )
            ToonButton(
                "Копировать JSON",
                onClick = { actions.copy(McpSnippets.json(state.url, state.token)) },
                modifier = Modifier.testTag("settings-copy-json"),
            )
        }
        Line(lastCall(state.lastCallAt, zone), ToonTypeScale.Body)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToonButton(
                "Новый токен",
                onClick = actions::newToken,
                modifier = Modifier.testTag("settings-new-token"),
                variant = ToonButtonVariant.Outlined,
            )
            ToonButton(
                "Выключить",
                onClick = actions::turnOff,
                modifier = Modifier.testTag("settings-mcp-off"),
                variant = ToonButtonVariant.Text,
            )
        }
    }
}

/** "Последний запрос: 13.11, 14:05:03", or that there has been none since the server started. */
fun lastCall(
    at: Instant?,
    zone: ZoneId,
): String =
    if (at == null) {
        "Запросов с момента включения не было"
    } else {
        "Последний запрос: " + DateTimeFormatter.ofPattern("dd.MM, HH:mm:ss").withZone(zone).format(at)
    }

@Composable
private fun Line(
    text: String,
    type: ToonTypeSpec,
) {
    BasicText(text, style = type.textStyle.copy(color = Toon.colors.text))
}
