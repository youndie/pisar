package pisar.rq8

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.youndie.appframe.TitleBar
import io.github.youndie.appframe.TitleBarStyle
import io.github.youndie.toon.component.ToonIconButton
import io.github.youndie.toon.component.ToonListItem
import io.github.youndie.toon.component.ToonListTrailing
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonTranscriptTurn
import io.github.youndie.toon.icon.ToonIcon
import io.github.youndie.toon.icon.ToonIcons
import io.github.youndie.toon.theme.Toon
import io.github.youndie.toon.theme.ToonStage
import io.github.youndie.toon.theme.ToonTheme
import io.github.youndie.toon.theme.ToonThemes
import io.github.youndie.toon.theme.textStyle
import io.github.youndie.toon.tokens.ToonTokens
import io.github.youndie.toon.tokens.ToonTypeScale
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.system.exitProcess

// RQ8's spike (B-10). Two commands:
//
//   frames   --arm A|B|C|D|T --theme light|night|cel --seconds S --out FILE.json
//            A window of 1280 × 800 that scrolls a 1,500-turn transcript at a constant speed and records,
//            per frame, the interval between frames and the time from the frame's start to the end of
//            drawing. Arms: A text only; B an ink icon as the speaker sticker, then the text; C a full
//            ToonListItem row as the header of every turn, then the text; D the same as A with 25 ms of
//            busy work in every frame — the positive control, which has to read red; T the kit's own
//            ToonTranscriptTurn (toon-core 0.1.0.37), the design's turn (B-38).
//   titlebar --out DIR
//            appframe's TitleBar rendered headless in the three themes, its colours and title type
//            bridged from toon-ui's tokens through a MaterialTheme, toon-ui icon buttons in its slot.

private val themes = mapOf("light" to ToonThemes.InkGouacheLight, "night" to ToonThemes.InkGouacheNight, "cel" to ToonThemes.BrightCel)

private val lines = listOf(
    "Переносим релиз на пятницу, потому что миграция не успевает.",
    "Okay, then QA gets Thursday and we freeze the branch on Wednesday night.",
    "А кто проверяет откат, если миграция упадёт на проде?",
    "I can take the rollback plan, but I need the staging snapshot first.",
    "Давайте зафиксируем: Анна отвечает за релиз, Олег — за мониторинг.",
    "The dashboard still shows the old p95, we should fix the query before the review.",
    "Мне нужен доступ к логам за прошлую неделю, без этого я не разберусь.",
    "Let's not ship the feature flag default on, it surprised people last time.",
)
private val speakers = listOf("Я", "Anna", "Oleg", "Голос 2", "Maria", "Голос 5")

private data class Turn(val index: Int, val speaker: Int, val time: String, val text: String)

private val transcript: List<Turn> = (0 until 1500).map { i ->
    val sentences = 1 + (i * 7 % 4)
    val text = (0 until sentences).joinToString(" ") { lines[(i * 3 + it) % lines.size] }
    val seconds = i * 9
    Turn(i, (i * 5 + i / 3) % speakers.size, "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60), text)
}

/** Frame starts, from `withFrameNanos`, and the end of the frame's drawing, from a canvas drawn last. */
private class FrameRecorder {
    val vsync = ArrayList<Long>(4096)
    val start = ArrayList<Long>(4096)
    val drawEnd = ArrayList<Long>(4096)
    private var pendingStart = -1L

    fun frame(vsyncNanos: Long) {
        vsync += vsyncNanos
        pendingStart = System.nanoTime()
    }

    fun drawn() {
        if (pendingStart < 0) return
        start += pendingStart
        drawEnd += System.nanoTime()
        pendingStart = -1L
    }

    fun summary(arm: String, theme: String, seconds: Double): String {
        fun p(values: List<Double>, q: Double): Double =
            if (values.isEmpty()) Double.NaN else values.sorted()[((values.size - 1) * q).toInt()]
        val intervals = vsync.zipWithNext { a, b -> (b - a) / 1e6 }
        val work = start.indices.map { (drawEnd[it] - start[it]) / 1e6 }
        val longIntervals = intervals.count { it > 16.7 * 1.5 }
        return """{"arm":"$arm","theme":"$theme","seconds":$seconds,"frames":${vsync.size},""" +
            """"interval_ms":{"p50":${p(intervals, .5)},"p95":${p(intervals, .95)},"p99":${p(intervals, .99)},"max":${intervals.maxOrNull()}},""" +
            """"intervals_over_25ms":$longIntervals,""" +
            """"work_ms":{"samples":${work.size},"p50":${p(work, .5)},"p95":${p(work, .95)},"p99":${p(work, .99)},"max":${work.maxOrNull()}}}"""
    }
}

@Composable
private fun TurnRow(arm: String, turn: Turn) {
    val colors = Toon.colors
    val body = ToonTypeScale.Body.textStyle.copy(color = colors.text, fontSize = 16.sp, lineHeight = 25.6.sp)
    val label = ToonTypeScale.Label.textStyle.copy(color = colors.textMuted)
    if (arm == "T") {
        val name = speakers[turn.speaker]
        val kind = when {
            name == "Я" -> ToonSpeakerKind.Me
            name.startsWith("Голос") -> ToonSpeakerKind.Unnamed
            else -> ToonSpeakerKind.Named
        }
        ToonTranscriptTurn(
            speaker = name,
            paragraphs = listOf(turn.text),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            kind = kind,
            shape = turn.speaker % 8,
            color = turn.speaker % 3,
            time = turn.time,
            seed = turn.index,
        )
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        when (arm) {
            "C" -> ToonListItem(
                title = speakers[turn.speaker],
                sub = turn.time,
                icon = ToonIcons.Person,
                trailing = ToonListTrailing.None,
                index = turn.speaker % 3,
                last = true,
                width = 640.dp,
            )
            "B" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToonIcon(ToonIcons.Person, contentDescription = null, size = 32.dp, filled = turn.speaker % 2 == 0)
                Column {
                    BasicText(speakers[turn.speaker], style = ToonTypeScale.Title.textStyle.copy(color = colors.text))
                    BasicText(turn.time, style = label)
                }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(speakers[turn.speaker], style = ToonTypeScale.Title.textStyle.copy(color = colors.text))
                BasicText(turn.time, style = label)
            }
        }
        BasicText(turn.text, style = body, modifier = Modifier.widthIn(max = 640.dp).padding(start = if (arm == "B") 40.dp else 0.dp))
    }
}

@Composable
private fun Transcript(arm: String, seconds: Double, recorder: FrameRecorder, done: () -> Unit) {
    val state = rememberLazyListState()
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        // Warm up: fonts, the stage's tile, the first screens of items.
        repeat(90) { withFrameNanos { }; state.scrollBy(30f) }
        state.scrollToItem(0)
        val end = System.nanoTime() + (seconds * 1e9).toLong()
        while (System.nanoTime() < end) {
            withFrameNanos { recorder.frame(it); tick = it }
            state.scrollBy(30f)
            if (!state.canScrollForward) state.scrollToItem(0)
        }
        done()
    }
    Box(Modifier.fillMaxSize()) {
        ToonStage(Modifier.fillMaxSize()) {
            LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
                items(transcript, key = { it.index }) { TurnRow(arm, it) }
            }
        }
        // Drawn last, and invalidated every frame through `tick`: its draw is the end of the frame's
        // drawing. Arm D blocks here for 25 ms, which the meter must see.
        Canvas(Modifier.size(1.dp)) {
            if (tick >= 0 && arm == "D") {
                val until = System.nanoTime() + 25_000_000
                while (System.nanoTime() < until) { /* busy: the control's cost */ }
            }
            recorder.drawn()
        }
    }
}

/** toon-ui's tokens carried into appframe's Material-typed title bar: the bridge RQ8 asks the price of. */
@Composable
private fun ToonMaterialBridge(content: @Composable () -> Unit) {
    val c = Toon.colors
    val title = ToonTypeScale.Title.textStyle
    MaterialTheme(
        colorScheme = lightColorScheme(
            surfaceVariant = c.surface, onSurfaceVariant = c.text,
            surface = c.surface, onSurface = c.text, primary = c.primary, onPrimary = c.onPrimary,
        ),
        typography = Typography(labelLarge = title.copy(fontSize = 15.sp)),
        content = content,
    )
}

@Composable
private fun ToonTitleBarSample() {
    ToonMaterialBridge {
        TitleBar(
            state = WindowState(size = DpSize(1280.dp, 52.dp)),
            onCloseRequest = {},
            title = "pisar",
            // macOS's own height clips the kit's 48 dp icon buttons; the design's title bar is 52 dp.
            style = TitleBarStyle.MacOs.copy(height = 52.dp),
            actions = {
                ToonIconButton(ToonIcons.Search, contentDescription = "Search")
                Spacer(Modifier.width(4.dp))
                ToonIconButton(ToonIcons.Settings, contentDescription = "Settings")
                Spacer(Modifier.width(8.dp))
            },
        )
    }
}

private fun renderTitleBars(out: File) {
    out.mkdirs()
    for ((name, tokens) in themes) {
        val scene = ImageComposeScene(width = 1280 * 2, height = 76 * 2, density = Density(2f)) {
            ToonTheme(tokens, reduceMotion = true) {
                Box(Modifier.fillMaxSize()) { ToonStage(Modifier.fillMaxSize()) { ToonTitleBarSample() } }
            }
        }
        var image = scene.render(0)
        // Fonts are resources loaded on first use: render until the frame stops changing, at most 2 s.
        for (step in 1..40) image = scene.render(step * 50_000_000L)
        File(out, "TitleBar_$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}

private fun Array<String>.option(name: String): String? = indexOf(name).takeIf { it >= 0 }?.let { getOrNull(it + 1) }

fun main(argv: Array<String>) {
    when (argv.firstOrNull()) {
        "titlebar" -> {
            renderTitleBars(File(argv.option("--out") ?: "build/titlebar"))
            exitProcess(0)
        }
        "frames" -> {
            val arm = argv.option("--arm") ?: "B"
            val themeName = argv.option("--theme") ?: "light"
            val tokens: ToonTokens = themes.getValue(themeName)
            val seconds = argv.option("--seconds")?.toDouble() ?: 20.0
            val out = File(argv.option("--out") ?: "build/frames-$arm-$themeName.json")
            val recorder = FrameRecorder()
            application {
                Window(
                    onCloseRequest = ::exitApplication,
                    state = rememberWindowState(size = DpSize(1280.dp, 800.dp)),
                    title = "pisar RQ8 — arm $arm, $themeName",
                ) {
                    ToonTheme(tokens, reduceMotion = false) {
                        Transcript(arm, seconds, recorder) {
                            out.parentFile?.mkdirs()
                            out.writeText(recorder.summary(arm, themeName, seconds) + "\n")
                            exitApplication()
                        }
                    }
                }
            }
        }
        else -> {
            System.err.println("usage: frames --arm A|B|C|D|T --theme light|night|cel --seconds S --out FILE | titlebar --out DIR")
            exitProcess(64)
        }
    }
}
