package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.pisar.app.companion.ControlMessage.Grants
import io.github.youndie.pisar.app.mcp.McpSnippets
import io.github.youndie.pisar.app.mcp.McpState
import io.github.youndie.pisar.app.recording.SystemAccess
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonDivider
import io.github.youndie.toon.component.ToonIconButton
import io.github.youndie.toon.component.ToonListItem
import io.github.youndie.toon.component.ToonListTrailing
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonSegmented
import io.github.youndie.toon.component.ToonSwitch
import io.github.youndie.toon.draw.ToonRadii
import io.github.youndie.toon.draw.toonFadingEdges
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIconWeight
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeScale
import io.github.youndie.toon.tokens.ToonTypeSpec
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.text.BasicText as Text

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

/** A model as `Settings` lists it: what it does, which it is and how big, and whether it is here. */
class ModelRow(
    val title: String,
    val sub: String,
    val installed: Boolean,
)

/** Where the data is and what it takes: «Занято 12,4 ГБ», «214 созвонов, из них 9,8 ГБ — аудио». */
class StorageInfo(
    val folder: String,
    val used: String,
    val detail: String,
    val onOpen: () -> Unit = {},
)

/** The look the owner chose: one of the kit's three themes, and less motion. */
data class Look(
    val theme: Int = 0,
    val reduceMotion: Boolean = false,
)

/** The themes' names as `Settings` offers them, in [Look.theme]'s order. */
val LOOK_THEMES: List<String> = listOf("Ink & Gouache", "Ночь", "Bright Cel")

/**
 * `Settings` as `PisarSettingsView` draws it (B-48): two columns of the kit's list items — the sound, the
 * models (one coming down, `Settings_ModelDownloading`), the data and how long audio is kept; MCP off or
 * on with its address, token and snippet; the look; and, under the sound, the live transcript's switch, which
 * the design does not draw yet (B-78, B-80); and what the system allows the app, with
 * `Settings_PermissionMissing`'s banner when the system's audio is refused (B-84).
 */
@Composable
fun SettingsScreen(
    state: McpState,
    actions: McpActions,
    modifier: Modifier = Modifier,
    retentionDays: Int? = null,
    onRetention: (Int?) -> Unit = {},
    zone: ZoneId = ZoneId.systemDefault(),
    models: List<ModelRow> = emptyList(),
    downloading: String? = null,
    storage: StorageInfo? = null,
    look: Look = Look(),
    onLook: (Look) -> Unit = {},
    /** Whether the text is recognized during the call (B-78); null leaves the switch out, as the design draws it. */
    live: Boolean? = null,
    onLive: (Boolean) -> Unit = {},
    /** What the system allows; null leaves the section out, where nothing is asked (Windows). */
    permissions: SettingsPermissions? = null,
) {
    val c = Toon.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        // Two columns as the design has them while each gets SETTINGS_COLUMN_MIN; below that one column,
        // no wider than SETTINGS_ONE_COLUMN_MAX, so the MCP buttons never run past the panel (live test,
        // 2026-11-14: a smaller window pushed them out, and nothing scrolls sideways).
        val inner = w - 30.dp - 34.dp
        val twoColumns = (inner - 32.dp) / 2 >= SETTINGS_COLUMN_MIN
        val col = if (twoColumns) (inner - 32.dp) / 2 else minOf(inner, SETTINGS_ONE_COLUMN_MAX)
        val scroll = rememberScrollState()
        ToonText("Настройки", ToonTypeSpec(28f, 36f, 400, display = true), Modifier.padding(start = 28.dp, top = 22.dp))
        ToonDivider(Modifier.offset(x = 18.dp, y = 70.dp), width = w - 36.dp)
        val left: @Composable () -> Unit = {
            Section("Звук", first = true)
            ToonListItem(
                "Микрофон",
                icon = ToonIcons.Mic,
                sub = "Выбирается перед записью",
                trailing = ToonListTrailing.None,
                width = col,
            )
            ToonListItem(
                "Звук звонка",
                icon = ToonIcons.Wave,
                sub = "Сам находит Zoom и Google Meet",
                trailing = ToonListTrailing.None,
                index = 1,
                last = true,
                width = col,
            )
            if (live != null) ToonSwitch(live, onLive, "Текст во время звонка", width = col)
            if (models.isNotEmpty()) {
                Section("Модели")
                models.forEachIndexed { k, m ->
                    val coming = downloading != null && !m.installed
                    ToonListItem(
                        m.title,
                        icon = if (k == 0) ToonIcons.Download else ToonIcons.Person,
                        sub = if (coming) m.sub.substringBefore(" · ") + " · загружается" else m.sub,
                        trailing = if (m.installed) ToonListTrailing.Check else ToonListTrailing.None,
                        on = m.installed,
                        index = if (k == 0) 0 else 2,
                        last = k == models.lastIndex,
                        width = col,
                    )
                }
                if (downloading != null) {
                    Column(
                        Modifier.padding(start = 56.dp, top = 2.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToonText(downloading, ToonTypeSpec(13f, 18f, 600, display = false), color = c.textMuted)
                    }
                }
            }
            if (storage != null) {
                Section("Хранилище")
                ToonListItem(
                    "Папка с данными",
                    icon = ToonIcons.Folder,
                    sub = storage.folder,
                    width = col,
                    onClick = storage.onOpen,
                )
                ToonListItem(
                    storage.used,
                    icon = ToonIcons.Info,
                    sub = storage.detail,
                    trailing = ToonListTrailing.None,
                    index = 1,
                    last = true,
                    width = col,
                )
            }
            Storage(retentionDays, onRetention, minOf(360.dp, col))
        }
        val right: @Composable () -> Unit = {
            Section("MCP", first = true)
            Mcp(state, actions, zone, col)
            Section("Вид")
            ToonSegmented(
                LOOK_THEMES,
                selected = look.theme,
                width = minOf(360.dp, col),
                onChange = { onLook(look.copy(theme = it)) },
            )
            ToonSwitch(look.reduceMotion, { onLook(look.copy(reduceMotion = it)) }, "Меньше движения", width = col)
            if (permissions != null) Permissions(permissions, col)
        }
        // The list scrolls from just under the divider and fades there and at the foot instead of being
        // cut; its own padding keeps the first and the last row clear of both at rest.
        val scrolled =
            Modifier
                .fillMaxSize()
                .padding(start = 30.dp, end = 34.dp, top = 72.dp)
                // The fading layer clips to its bounds, so it reaches SETTINGS_SLACK past the columns on
                // both sides, where switches and buttons draw their shadows.
                .toonFadingEdges(scroll, SETTINGS_FADE, slack = SETTINGS_SLACK)
                .verticalScroll(scroll)
                .padding(top = 14.dp, bottom = 32.dp)
        Column(scrolled, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (permissions != null && permissions.systemAudio == Grants.DENIED) {
                SystemAudioBanner(
                    { permissions.onOpen(SystemAccess.SYSTEM_AUDIO) },
                    if (twoColumns) col * 2 + 32.dp else col,
                )
            }
            if (twoColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { left() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { right() }
                }
            } else {
                Column(Modifier.width(col), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    left()
                    right()
                }
            }
        }
    }
}

/**
 * What the system allows the app, as the companion reported it ([Grants]' values), and the way to the
 * system's privacy settings of one permission, `microphone` or `systemAudio` (B-84).
 */
class SettingsPermissions(
    val microphone: String,
    val systemAudio: String,
    val onOpen: (permission: String) -> Unit,
)

/** A permission's line under its name. */
internal fun grantWords(grant: String): String =
    when (grant) {
        Grants.GRANTED -> "Разрешено"
        Grants.DENIED -> "Нет доступа"
        else -> "Ещё не спрашивали"
    }

/** The design's «Разрешения»: each permission ticked when granted, else a way to the settings. */
@Composable
private fun Permissions(
    permissions: SettingsPermissions,
    col: Dp,
) {
    Section("Разрешения")
    listOf(
        Triple("Микрофон", ToonIcons.Mic, permissions.microphone),
        Triple("Звук системы", ToonIcons.Lock, permissions.systemAudio),
    ).forEachIndexed { k, (title, icon, grant) ->
        val name = if (k == 0) SystemAccess.MICROPHONE else SystemAccess.SYSTEM_AUDIO
        val granted = grant == Grants.GRANTED
        ToonListItem(
            title,
            Modifier.testTag("settings-permission-$k"),
            icon = icon,
            sub = grantWords(grant),
            trailing = if (granted) ToonListTrailing.Check else ToonListTrailing.Chevron,
            on = true,
            index = k,
            last = k == 1,
            width = col,
            onClick = { if (!granted) permissions.onOpen(name) },
        )
    }
}

/** `Settings_PermissionMissing`'s banner over both columns: what is lost, where to switch it on, the way there. */
@Composable
private fun SystemAudioBanner(
    onOpen: () -> Unit,
    width: Dp,
) {
    val c = Toon.colors
    ToonPanel(
        Modifier.width(width).testTag("settings-permission-banner"),
        seed = 0,
        fill = c.warning,
        shadow = 3.dp,
        radii = BANNER_RADII,
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToonIcon(ToonIcons.Warning, null, size = 24.dp, weight = ToonIconWeight.Bold, color = c.ink)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ToonText("Нет доступа к звуку системы", ToonTypeSpec(16f, 19f, 800, display = false), color = c.ink)
                ToonText(
                    "Без него запись слышит только микрофон. " +
                        "Системные настройки → Конфиденциальность и безопасность → " +
                        "Запись экрана и системного звука → включите pisar.",
                    ToonTypeSpec(14f, 20.3f, 600, display = false),
                    color = c.ink,
                )
            }
            ToonButton(
                "Открыть настройки",
                onClick = onOpen,
                modifier = Modifier.testTag("settings-permission-open"),
                variant = ToonButtonVariant.Outlined,
                width = 210.dp,
            )
        }
    }
}

internal val BANNER_RADII = ToonRadii(10f, 14f, 9f, 13f)

/** The narrowest a settings column may be before the screen goes to one column. */
private val SETTINGS_COLUMN_MIN = 380.dp

/** One column's widest: a row of settings reads badly any wider. */
private val SETTINGS_ONE_COLUMN_MAX = 560.dp

/** How far the scrolling layer reaches past the columns, for what draws outside them. */
private val SETTINGS_SLACK = 12.dp

/** How far the list fades at an edge it scrolls past. */
private val SETTINGS_FADE = 24.dp

@Composable
private fun Section(
    title: String,
    first: Boolean = false,
) {
    ToonText(
        title.uppercase(),
        ToonTypeSpec(11f, 14f, 800, display = false),
        Modifier.padding(top = if (first) 6.dp else 16.dp, bottom = 6.dp),
        color = Toon.colors.textMuted,
    )
}

/** How long audio is kept (B-22). */
@Composable
private fun Storage(
    days: Int?,
    onChange: (Int?) -> Unit,
    width: androidx.compose.ui.unit.Dp,
) {
    val choices = io.github.youndie.pisar.app.storage.AudioRetention.CHOICES
    Column(Modifier.testTag("settings-storage"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ToonText("Хранить аудио", ToonTypeSpec(15f, 20f, 700, display = false), Modifier.padding(top = 8.dp))
        // The design offers three; the store keeps four (B-22), the longest first: «Всегда» last, as there.
        val order = choices.filterNotNull() + null
        ToonSegmented(
            order.map { if (it == null) "Всегда" else "$it дней" },
            Modifier.testTag("settings-retention"),
            selected = order.indexOf(days).coerceAtLeast(0),
            width = width,
            onChange = { onChange(order[it]) },
        )
    }
}

@Composable
private fun Mcp(
    state: McpState,
    actions: McpActions,
    zone: ZoneId,
    width: androidx.compose.ui.unit.Dp,
) {
    val on = state is McpState.On
    ToonListItem(
        "MCP-сервер",
        Modifier.testTag(if (on) "settings-mcp-off" else "settings-mcp-on"),
        icon = ToonIcons.Link,
        sub = if (on) "Включён · только ${LocalHost.current.onThisMachine}" else "Агент сможет искать по транскриптам",
        trailing = ToonListTrailing.Switch,
        on = on,
        last = true,
        width = width,
        onCheckedChange = { if (it) actions.turnOn() else actions.turnOff() },
        onClick = { if (on) actions.turnOff() else actions.turnOn() },
    )
    when (state) {
        is McpState.Off -> {
            Box(Modifier.testTag("Settings_McpOff")) {
                state.reason?.let {
                    ToonText(
                        "Не удалось включить: $it",
                        ToonTypeSpec(13f, 18f, 600, display = false),
                        color = Toon.colors.danger,
                    )
                }
            }
        }

        is McpState.On -> {
            McpOn(state, actions, zone)
        }
    }
}

private val MONO = ToonTypeSpec(14f, 18f, 600, display = false)

@Composable
private fun McpOn(
    state: McpState.On,
    actions: McpActions,
    zone: ZoneId,
) {
    val c = Toon.colors
    Column(
        Modifier.testTag("Settings_McpOn").padding(top = 4.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            Triple("Адрес", state.url, "settings-copy-url"),
            Triple("Токен", state.token.take(12) + "••••" + state.token.takeLast(4), "settings-copy-token"),
        ).forEachIndexed { k, (label, value, tag) ->
            Row(
                Modifier.heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ToonText(
                    label,
                    ToonTypeSpec(13f, 18f, 700, display = false),
                    Modifier.width(56.dp),
                    color = c.textMuted,
                )
                Text(
                    value,
                    Modifier.weight(1f),
                    style = MONO.textStyle.copy(color = c.text, fontFamily = FontFamily.Monospace),
                    maxLines = 1,
                )
                ToonIconButton(
                    ToonIcons.Copy,
                    contentDescription = "Копировать",
                    modifier = Modifier.testTag(tag),
                    onClick = { actions.copy(if (k == 0) state.url else state.token) },
                    toggle = false,
                )
            }
        }
        // A client that gets 401 starts OAuth instead of saying the token is wrong (research §1.3).
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                McpSnippets.claudeCode(state.url, state.token),
                Modifier.weight(1f).padding(top = 6.dp),
                style =
                    ToonTypeSpec(
                        12f,
                        18.6f,
                        600,
                        display = false,
                    ).textStyle.copy(color = c.text, fontFamily = FontFamily.Monospace),
            )
            ToonIconButton(
                ToonIcons.Copy,
                contentDescription = "Копировать команду",
                modifier = Modifier.testTag("settings-copy-command"),
                onClick = { actions.copy(McpSnippets.claudeCode(state.url, state.token)) },
                toggle = false,
            )
        }
        ToonText(lastCall(state.lastCallAt, zone), ToonTypeSpec(13f, 18f, 600, display = false), color = c.textMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToonButton(
                "Копировать JSON",
                onClick = { actions.copy(McpSnippets.json(state.url, state.token)) },
                modifier = Modifier.testTag("settings-copy-json"),
                variant = ToonButtonVariant.Text,
            )
            ToonButton(
                "Новый токен",
                onClick = actions::newToken,
                modifier = Modifier.testTag("settings-new-token"),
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
    ToonText(text, type, color = Toon.colors.text)
}
