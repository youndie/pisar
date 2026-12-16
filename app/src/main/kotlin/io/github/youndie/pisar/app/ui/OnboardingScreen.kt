package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.toon.component.ToonButton
import io.github.youndie.toon.component.ToonButtonVariant
import io.github.youndie.toon.component.ToonLevelMeter
import io.github.youndie.toon.component.ToonPanel
import io.github.youndie.toon.component.ToonProgress
import io.github.youndie.toon.component.ToonTitleCard
import io.github.youndie.toon.component.ToonTitleCardVariant
import io.github.youndie.toon.draw.ToonRadii
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIconGlyph
import io.github.youndie.toon.icon.ToonIconWeight
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonText
import io.github.youndie.toon.theme.backed
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTypeSpec

// B-49: the first run, the design's `PisarOnboardingView` — one sheet in the middle of a window with no
// sidebar. The words and the sizes are the design's (`reference/design/project/PisarOnboardingView.dc.html`).

/** The design's six states, in its order: the first five are steps 1–5, [Denied] stands in for step 3. */
enum class OnboardingStep {
    Welcome,
    Microphone,
    SystemAudio,
    ModelDownload,
    TestCapture,
    Denied,
}

/** One model the first run installs: its name as `Settings` lists it, and its size. */
data class OnboardingModel(
    val name: String,
    val size: String,
)

/** The models coming down: [done] of [total] bytes, about [secondsLeft] more when known. */
data class OnboardingDownload(
    val done: Long,
    val total: Long,
    val secondsLeft: Long? = null,
)

/**
 * What the first run shows. [models] are what `ModelDownload` lists; [download] is null until the owner
 * agreed to it (D5: nothing comes down unasked), and [modelsReady] says every model is in. [microphone] and
 * [callSource] name the test's two meters, whose levels are [microphoneLevel] and [callLevel], 0 to 1.
 * [asking] is true while the system's prompt is up: the buttons wait for its answer. [downloadFailed] is
 * why the last download stopped, until the next one starts.
 */
data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val models: List<OnboardingModel> = emptyList(),
    val download: OnboardingDownload? = null,
    val modelsReady: Boolean = false,
    val microphone: String = "",
    val callSource: String = "",
    val microphoneLevel: Float = 0f,
    val callLevel: Float = 0f,
    val asking: Boolean = false,
    val downloadFailed: String? = null,
)

/** The two buttons of every step; what each does is the step's ([Onboarding]). */
interface OnboardingActions {
    fun primary()

    fun secondary()
}

/** The window's content on the first run: the sheet, centred under the title bar. */
@Composable
fun OnboardingScreen(
    state: OnboardingState,
    actions: OnboardingActions,
    modifier: Modifier = Modifier,
) {
    // The design centres the sheet on the board below half the title bar's height: 26 dp above this box.
    Box(modifier.fillMaxSize().padding(bottom = 26.dp).testTag("onboarding"), contentAlignment = Alignment.Center) {
        ToonPanel(Modifier.width(SHEET_WIDTH.dp), seed = 11) {
            Column(
                Modifier.padding(start = 36.dp, end = 36.dp, top = 30.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Header(state.step)
                if (state.step == OnboardingStep.Welcome) {
                    // The design lets the splash reach 12 dp past the sheet's padding on each side.
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ToonTitleCard(
                            Modifier.requiredWidth(572.dp),
                            variant = ToonTitleCardVariant.Splash,
                            title = "pisar",
                            sub = "Созвоны в текст, ${LocalHost.current.onThisMachine}",
                            width = 572.dp,
                            height = 230.dp,
                        )
                    }
                } else {
                    IconTile(state.step)
                }
                val words = words(state, LocalHost.current)
                // The design's line is CSS's: the leading split evenly above and below the glyphs.
                BasicText(
                    TITLE.backed(words.title),
                    Modifier.testTag("onboarding-title"),
                    style =
                        TITLE.textStyle.copy(
                            color = Toon.colors.text,
                            lineHeightStyle =
                                LineHeightStyle(
                                    LineHeightStyle.Alignment.Center,
                                    LineHeightStyle.Trim.None,
                                ),
                        ),
                )
                ToonText(words.body, ToonTypeSpec(16f, 24.8f, 500, display = false))
                if (words.list.isNotEmpty()) Steps(words.list)
                if (state.step == OnboardingStep.ModelDownload) Download(state)
                if (state.step == OnboardingStep.TestCapture) Meters(state)
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ToonButton(
                        words.primary,
                        onClick = actions::primary,
                        modifier = Modifier.testTag("onboarding-primary"),
                        width = if (state.step == OnboardingStep.Denied) 300.dp else 260.dp,
                        enabled = words.primaryEnabled && !state.asking,
                    )
                    if (words.secondary != null) {
                        ToonButton(
                            words.secondary,
                            onClick = actions::secondary,
                            modifier = Modifier.testTag("onboarding-secondary"),
                            variant = ToonButtonVariant.Text,
                            width = 190.dp,
                            enabled = !state.asking,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (words.foot.isNotEmpty()) {
                        ToonText(
                            words.foot,
                            ToonTypeSpec(13f, 16f, 600, display = false),
                            Modifier.widthIn(max = 200.dp),
                            color = Toon.colors.textMuted,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

/** «Шаг 3 из 5» and the five dots: the done ones in ink, the current one in the accent. */
@Composable
private fun Header(step: OnboardingStep) {
    val current = if (step == OnboardingStep.Denied) 2 else step.ordinal
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // 12 px at 800, spaced .12em, as the design's step line.
        val spec = ToonTypeSpec(12f, 14f, 800, display = false)
        BasicText(
            spec.backed("ШАГ ${current + 1} ИЗ $STEPS"),
            Modifier.testTag("onboarding-step"),
            style = spec.textStyle.copy(color = Toon.colors.textMuted, letterSpacing = 1.44.sp),
        )
        Spacer(Modifier.weight(1f))
        // The design's dots are 12 px bodies with an outline 1.2–1.9 px wide and almost no wobble: at this
        // size a circle with an inked edge is what they draw.
        val c = Toon.colors
        Canvas(Modifier.size(92.dp, 14.dp).testTag("onboarding-dots")) {
            repeat(STEPS) { i ->
                val centre = Offset((i * 20 + 6).dp.toPx(), 7.dp.toPx())
                val fill =
                    when {
                        i == current -> c.primary
                        i < current -> c.ink
                        else -> c.surface
                    }
                drawCircle(c.ink, 6.dp.toPx(), centre)
                drawCircle(fill, 4.6.dp.toPx(), centre.copy(y = centre.y - 0.3.dp.toPx()))
            }
        }
    }
}

/** The step's icon on a 56 dp tile; the refusal's tile is the warning's colour. */
@Composable
private fun IconTile(step: OnboardingStep) {
    val c = Toon.colors
    val icon: ToonIconGlyph =
        when (step) {
            OnboardingStep.Microphone -> ToonIcons.Mic
            OnboardingStep.ModelDownload -> ToonIcons.Download
            OnboardingStep.Denied -> ToonIcons.Lock
            else -> ToonIcons.Wave
        }
    ToonPanel(
        Modifier.size(56.dp),
        seed = 20,
        fill = if (step == OnboardingStep.Denied) c.warning else c.surfacePressed,
        shadow = 3.dp,
        radii = TILE_RADII,
        rim = false,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ToonIcon(icon, contentDescription = null, size = 32.dp, weight = ToonIconWeight.Bold, color = c.ink)
        }
    }
}

/** The numbered lines: the models with their sizes, or where to switch the permission on. */
@Composable
private fun Steps(lines: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEachIndexed { i, (text, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToonText(
                    "${i + 1}",
                    ToonTypeSpec(15f, 21.75f, 800, display = false),
                    Modifier.width(28.dp),
                    color = Toon.colors.textMuted,
                )
                ToonText(text, ToonTypeSpec(15f, 21.75f, 600, display = false), Modifier.weight(1f))
                if (value.isNotEmpty()) {
                    ToonText(value, ToonTypeSpec(15f, 21.75f, 700, display = false), color = Toon.colors.textMuted)
                }
            }
        }
    }
}

@Composable
private fun Download(state: OnboardingState) {
    val download = state.download ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ToonProgress(
            Modifier.testTag("onboarding-progress"),
            value = if (download.total > 0) download.done.toFloat() / download.total else 0f,
            width = CONTENT_WIDTH.dp,
        )
        ToonText(downloadWords(download), ToonTypeSpec(14f, 18f, 700, display = false))
    }
}

@Composable
private fun Meters(state: OnboardingState) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ToonLevelMeter(
            "Микрофон",
            Modifier.testTag("onboarding-level-microphone"),
            source = state.microphone,
            icon = ToonIcons.Mic,
            level = state.microphoneLevel,
            animate = false,
            width = CONTENT_WIDTH.dp,
            seed = 2,
        )
        ToonLevelMeter(
            "Звук системы",
            Modifier.testTag("onboarding-level-call"),
            source = state.callSource,
            icon = ToonIcons.Wave,
            level = state.callLevel,
            animate = false,
            width = CONTENT_WIDTH.dp,
            seed = 5,
        )
    }
}

/** A step's words: its title, text, numbered lines, buttons and the note at the bottom right. */
internal data class OnboardingWords(
    val title: String,
    val body: String,
    val primary: String,
    val secondary: String? = null,
    val foot: String = "",
    val list: List<Pair<String, String>> = emptyList(),
    val primaryEnabled: Boolean = true,
)

internal fun words(
    state: OnboardingState,
    host: Host,
): OnboardingWords =
    when (state.step) {
        OnboardingStep.Welcome -> {
            OnboardingWords(
                "Привет",
                "pisar записывает созвоны в Zoom и Google Meet, не подключаясь к звонку, " +
                    "и превращает их в транскрипт " +
                    "с именами. Запись, текст и модели остаются ${host.onThisMachine}.",
                "Начать",
                foot = "Займёт пару минут",
            )
        }

        OnboardingStep.Microphone -> {
            OnboardingWords(
                "Доступ к микрофону",
                "Так в транскрипт попадёт ваш голос. macOS спросит один раз, ответ можно поменять в Системных настройках.",
                "Разрешить микрофон",
                "Не сейчас",
                "Ваш канал подписывается «Я»",
            )
        }

        OnboardingStep.SystemAudio -> {
            OnboardingWords(
                "Звук звонка",
                "Чтобы слышать собеседников, приложению нужен доступ к звуку системы. " +
                    "Ничего не подключается к звонку, " +
                    "и экран не записывается.",
                "Разрешить звук системы",
                "Не сейчас",
                "macOS называет это «Запись экрана и системного звука»",
            )
        }

        OnboardingStep.ModelDownload -> {
            OnboardingWords(
                "Модели распознавания",
                "Загружаются один раз и дальше работают без интернета.",
                // Before the owner agrees there is no progress, and the button asks (D5); the design draws
                // the download under way.
                if (state.download == null && !state.modelsReady) "Загрузить" else "Дальше",
                foot =
                    when {
                        state.downloadFailed != null -> "Не загрузилось: ${state.downloadFailed}"
                        state.download == null && !state.modelsReady -> ""
                        else -> "Можно закрыть окно: загрузка продолжится"
                    },
                list = state.models.map { it.name to it.size },
                primaryEnabled = state.download == null || state.modelsReady,
            )
        }

        OnboardingStep.TestCapture -> {
            OnboardingWords(
                "Проверим звук",
                "Включите любой звук — видео, музыку — и скажите что-нибудь. Оба уровня должны ожить.",
                "Всё работает",
                "Не слышно",
                "Ничего не сохраняется",
            )
        }

        OnboardingStep.Denied -> {
            OnboardingWords(
                "Нет доступа к звуку",
                "Без него запись услышит только микрофон. Включите pisar здесь:",
                "Открыть Системные настройки",
                "Проверить снова",
                list =
                    listOf(
                        "Системные настройки → Конфиденциальность и безопасность" to "",
                        "Запись экрана и системного звука" to "",
                        "Включите pisar и вернитесь сюда" to "",
                    ),
            )
        }
    }

/** «Загружаю 790 МБ из 2,1 ГБ · около 2 минут». */
internal fun downloadWords(download: OnboardingDownload): String {
    val left =
        download.secondsLeft?.let { s ->
            val minutes = (s + 59) / 60
            if (minutes <= 1) " · меньше минуты" else " · около $minutes ${plural(minutes)}"
        } ?: ""
    return "Загружаю ${size(download.done)} из ${size(download.total)}$left"
}

private fun plural(n: Long): String =
    when {
        n % 10 == 1L && n % 100 != 11L -> "минуты"
        else -> "минут"
    }

private const val STEPS = 5
private val TITLE = ToonTypeSpec(32f, 36.8f, 400, display = true)
private const val SHEET_WIDTH = 620
private const val CONTENT_WIDTH = 548
private val TILE_RADII = ToonRadii(22f, 18f, 24f, 17f)
