package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import io.github.youndie.pisar.app.companion.ControlMessage
import io.github.youndie.pisar.app.mcp.McpState
import io.github.youndie.pisar.app.recording.Capture
import io.github.youndie.pisar.app.recording.Levels
import io.github.youndie.pisar.app.recording.RecordingState
import io.github.youndie.pisar.app.recording.SystemSource
import io.github.youndie.pisar.app.recording.chrome
import io.github.youndie.pisar.app.recording.zoom
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.pisar.store.AudioDeletion
import io.github.youndie.pisar.store.AudioDeletionReason
import io.github.youndie.toon.component.ToonSidebarGroup
import io.github.youndie.toon.component.ToonSidebarRecording
import io.github.youndie.toon.component.ToonSpeakerKind
import io.github.youndie.toon.component.ToonTitleBar
import io.github.youndie.toon.theme.ToonStage
import io.github.youndie.toon.theme.ToonTheme
import io.github.youndie.toon.theme.ToonThemes
import io.github.youndie.toon.tokens.ToonTokens
import io.github.youndie.viddik.annotations.ViddikScreenshot
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

// B-27: one fixture per state a screen document ticks and names in its `design:` block, named as the
// state's reference (`<Screen>_<State>_InkGouacheLight`, 1280 x 800) so `viddikDesignParity` pairs them.
// `scripts/design-coverage.py`, in `make check`, fails on a ticked state with a reference and no fixture
// here. Motion is reduced, as in the references (reference/design/README.md).

private const val TITLE = "Созвон 12 ноя, 18:10"

/** The fixtures' clock, stopped: a capture started at 0 reads 12:07, the design's timer. */
private const val CAPTURE_NOW = 727_500_000_000L

private object Recording : RecordingActions {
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

private object Mcp : McpActions {
    override fun turnOn() = Unit

    override fun turnOff() = Unit

    override fun newToken() = Unit

    override fun copy(text: String) = Unit
}

/** A capture started at 0 on the fixtures' stopped clock, so it reads 12:07, the design's timer, however long the fixture takes. */
private fun capture() =
    Capture(
        zoom,
        TITLE,
        File("recordings/fixture"),
        0L,
        listOf("Марина", "Тимур", "Оля"),
    )

private val moscow = ZoneId.of("Europe/Moscow")

// B-26: the window — stage, title bar, sidebar, split handle — with nothing recorded yet, at both sizes
// in the three themes. A fixture has no window controls, so the title bar draws their places, as the
// design does; in the app appframe draws the controls there.
@Composable
private fun LibraryEmptyIn(theme: ToonTokens) =
    ToonTheme(theme, reduceMotion = true) {
        ToonStage(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                ToonTitleBar("", trafficSlots = true) { RecordButton(RecordingState.Idle, Recording) }
                WindowBody(sidebar = { width ->
                    LibrarySidebar(emptyList(), width, "", {}, settingsOpen = false, onNav = {})
                }) {
                    RecordingScreen(RecordingState.Idle, Recording)
                }
            }
        }
    }

@ViddikScreenshot(group = "Library", name = "Empty_InkGouacheLight", width = 1280, height = 800)
@Composable
fun LibraryEmptyLight() = LibraryEmptyIn(ToonThemes.InkGouacheLight)

@ViddikScreenshot(group = "Library", name = "Empty_InkGouacheNight", width = 1280, height = 800)
@Composable
fun LibraryEmptyNight() = LibraryEmptyIn(ToonThemes.InkGouacheNight)

@ViddikScreenshot(group = "Library", name = "Empty_BrightCel", width = 1280, height = 800)
@Composable
fun LibraryEmptyCel() = LibraryEmptyIn(ToonThemes.BrightCel)

@ViddikScreenshot(group = "Library", name = "Empty_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun LibraryEmptyLightSmall() = LibraryEmptyIn(ToonThemes.InkGouacheLight)

@ViddikScreenshot(group = "Library", name = "Empty_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun LibraryEmptyNightSmall() = LibraryEmptyIn(ToonThemes.InkGouacheNight)

@ViddikScreenshot(group = "Library", name = "Empty_BrightCel_960x600", width = 960, height = 600)
@Composable
fun LibraryEmptyCelSmall() = LibraryEmptyIn(ToonThemes.BrightCel)

// B-40: a meeting open beside the sidebar — the design's sample, the Russian meeting at 1280 × 800 and
// the English one at 960 × 600, as the references draw them.
@Composable
private fun MeetingContentIn(
    theme: ToonTokens,
    key: String,
    state: String = "",
) = ToonTheme(theme, reduceMotion = true) {
    ToonStage(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToonTitleBar("", trafficSlots = true) { RecordButton(RecordingState.Idle, Recording) }
            WindowBody(
                sidebar = { width ->
                    LibrarySidebar(
                        DesignSample.library,
                        width,
                        "",
                        {},
                        settingsOpen = false,
                        onNav = {},
                        selected = key,
                    )
                },
                panelSeed = MEETING_PANEL,
            ) { MeetingView(DesignSample.meeting(key, state)) }
        }
    }
}

@ViddikScreenshot(group = "Meeting", name = "Content_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingContentLight() = MeetingContentIn(ToonThemes.InkGouacheLight, "ru")

@ViddikScreenshot(group = "Meeting", name = "Content_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingContentNight() = MeetingContentIn(ToonThemes.InkGouacheNight, "ru")

@ViddikScreenshot(group = "Meeting", name = "Content_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingContentCel() = MeetingContentIn(ToonThemes.BrightCel, "ru")

@ViddikScreenshot(group = "Meeting", name = "Content_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingContentLightSmall() = MeetingContentIn(ToonThemes.InkGouacheLight, "en")

@ViddikScreenshot(group = "Meeting", name = "Content_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingContentNightSmall() = MeetingContentIn(ToonThemes.InkGouacheNight, "en")

@ViddikScreenshot(group = "Meeting", name = "Content_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingContentCelSmall() = MeetingContentIn(ToonThemes.BrightCel, "en")

// B-51: the banners over the transcript, the sample's voices a profile named or left unnamed.
@ViddikScreenshot(group = "Meeting", name = "AutoNamed_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingAutoNamedInkGouacheLight() = MeetingContentIn(ToonThemes.InkGouacheLight, "ru", "AutoNamed")

@ViddikScreenshot(group = "Meeting", name = "AutoNamed_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingAutoNamedInkGouacheLightSmall() = MeetingContentIn(ToonThemes.InkGouacheLight, "en", "AutoNamed")

@ViddikScreenshot(group = "Meeting", name = "AutoNamed_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingAutoNamedInkGouacheNight() = MeetingContentIn(ToonThemes.InkGouacheNight, "ru", "AutoNamed")

@ViddikScreenshot(group = "Meeting", name = "AutoNamed_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingAutoNamedInkGouacheNightSmall() = MeetingContentIn(ToonThemes.InkGouacheNight, "en", "AutoNamed")

@ViddikScreenshot(group = "Meeting", name = "AutoNamed_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingAutoNamedBrightCel() = MeetingContentIn(ToonThemes.BrightCel, "ru", "AutoNamed")

@ViddikScreenshot(group = "Meeting", name = "AutoNamed_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingAutoNamedBrightCelSmall() = MeetingContentIn(ToonThemes.BrightCel, "en", "AutoNamed")

@ViddikScreenshot(group = "Meeting", name = "UnnamedSpeakers_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingUnnamedSpeakersInkGouacheLight() = MeetingContentIn(ToonThemes.InkGouacheLight, "ru", "UnnamedSpeakers")

@ViddikScreenshot(group = "Meeting", name = "UnnamedSpeakers_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingUnnamedSpeakersInkGouacheLightSmall() = MeetingContentIn(ToonThemes.InkGouacheLight, "en", "UnnamedSpeakers")

@ViddikScreenshot(group = "Meeting", name = "UnnamedSpeakers_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingUnnamedSpeakersInkGouacheNight() = MeetingContentIn(ToonThemes.InkGouacheNight, "ru", "UnnamedSpeakers")

@ViddikScreenshot(group = "Meeting", name = "UnnamedSpeakers_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingUnnamedSpeakersInkGouacheNightSmall() = MeetingContentIn(ToonThemes.InkGouacheNight, "en", "UnnamedSpeakers")

@ViddikScreenshot(group = "Meeting", name = "UnnamedSpeakers_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingUnnamedSpeakersBrightCel() = MeetingContentIn(ToonThemes.BrightCel, "ru", "UnnamedSpeakers")

@ViddikScreenshot(group = "Meeting", name = "UnnamedSpeakers_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingUnnamedSpeakersBrightCelSmall() = MeetingContentIn(ToonThemes.BrightCel, "en", "UnnamedSpeakers")

// B-41: the library's states over an open meeting, as the design's Library page sets each one up.
private val pinned = ToonSidebarRecording(PINNED_RECORDING, "Созвон 12 ноя, 18:10", "00:12:07", "Zoom")

@Composable
private fun LibraryIn(
    theme: ToonTokens,
    key: String,
    query: String = "",
    results: List<ToonSidebarGroup>? = null,
    recording: ToonSidebarRecording? = null,
    find: Boolean = false,
    progress: MeetingProgress? = null,
    audio: (MeetingPage) -> MeetingAudio = { MeetingAudio() },
    edit: MeetingEdit = MeetingEdit(),
) = ToonTheme(theme, reduceMotion = true) {
    val page = DesignSample.meeting(key)
    val focus = remember { FocusRequester() }
    val meetingFind =
        if (find) {
            MeetingFind(DesignSample.find(key), focus = focus)
        } else {
            null
        }
    if (meetingFind != null) LaunchedEffect(Unit) { focus.requestFocus() }
    ToonStage(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToonTitleBar("", trafficSlots = true) { RecordButton(RecordingState.Idle, Recording) }
            WindowBody(
                sidebar = { width ->
                    LibrarySidebar(
                        DesignSample.library,
                        width,
                        query,
                        {},
                        settingsOpen = false,
                        onNav = {},
                        selected = key,
                        recording = recording,
                        results = results,
                    )
                },
                panelSeed = MEETING_PANEL,
            ) { MeetingView(page, find = meetingFind, progress = progress, audio = audio(page), edit = edit) }
        }
    }
}

@ViddikScreenshot(group = "Library", name = "Content_InkGouacheLight", width = 1280, height = 800)
@Composable
fun LibraryContentLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru")

@ViddikScreenshot(group = "Library", name = "Content_InkGouacheNight", width = 1280, height = 800)
@Composable
fun LibraryContentNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru")

@ViddikScreenshot(group = "Library", name = "Content_BrightCel", width = 1280, height = 800)
@Composable
fun LibraryContentCel() = LibraryIn(ToonThemes.BrightCel, "ru")

@ViddikScreenshot(group = "Library", name = "Content_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun LibraryContentLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en")

@ViddikScreenshot(group = "Library", name = "Content_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun LibraryContentNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en")

@ViddikScreenshot(group = "Library", name = "Content_BrightCel_960x600", width = 960, height = 600)
@Composable
fun LibraryContentCelSmall() = LibraryIn(ToonThemes.BrightCel, "en")

@ViddikScreenshot(group = "Library", name = "Recording_InkGouacheLight", width = 1280, height = 800)
@Composable
fun LibraryRecordingLight() = LibraryIn(ToonThemes.InkGouacheLight, "en", recording = pinned)

@ViddikScreenshot(group = "Library", name = "Recording_InkGouacheNight", width = 1280, height = 800)
@Composable
fun LibraryRecordingNight() = LibraryIn(ToonThemes.InkGouacheNight, "en", recording = pinned)

@ViddikScreenshot(group = "Library", name = "Recording_BrightCel", width = 1280, height = 800)
@Composable
fun LibraryRecordingCel() = LibraryIn(ToonThemes.BrightCel, "en", recording = pinned)

@ViddikScreenshot(group = "Library", name = "Recording_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun LibraryRecordingLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", recording = pinned)

@ViddikScreenshot(group = "Library", name = "Recording_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun LibraryRecordingNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", recording = pinned)

@ViddikScreenshot(group = "Library", name = "Recording_BrightCel_960x600", width = 960, height = 600)
@Composable
fun LibraryRecordingCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", recording = pinned)

@ViddikScreenshot(group = "Library", name = "SearchResults_InkGouacheLight", width = 1280, height = 800)
@Composable
fun LibrarySearchResultsLight() =
    LibraryIn(ToonThemes.InkGouacheLight, "ru", DesignSample.query, DesignSample.results, find = true)

@ViddikScreenshot(group = "Library", name = "SearchResults_InkGouacheNight", width = 1280, height = 800)
@Composable
fun LibrarySearchResultsNight() =
    LibraryIn(ToonThemes.InkGouacheNight, "ru", DesignSample.query, DesignSample.results, find = true)

@ViddikScreenshot(group = "Library", name = "SearchResults_BrightCel", width = 1280, height = 800)
@Composable
fun LibrarySearchResultsCel() =
    LibraryIn(ToonThemes.BrightCel, "ru", DesignSample.query, DesignSample.results, find = true)

@ViddikScreenshot(group = "Library", name = "SearchResults_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun LibrarySearchResultsLightSmall() =
    LibraryIn(ToonThemes.InkGouacheLight, "ru", DesignSample.query, DesignSample.results, find = true)

@ViddikScreenshot(group = "Library", name = "SearchResults_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun LibrarySearchResultsNightSmall() =
    LibraryIn(ToonThemes.InkGouacheNight, "ru", DesignSample.query, DesignSample.results, find = true)

@ViddikScreenshot(group = "Library", name = "SearchResults_BrightCel_960x600", width = 960, height = 600)
@Composable
fun LibrarySearchResultsCelSmall() =
    LibraryIn(ToonThemes.BrightCel, "ru", DesignSample.query, DesignSample.results, find = true)

@ViddikScreenshot(group = "Library", name = "NoResults_InkGouacheLight", width = 1280, height = 800)
@Composable
fun LibraryNoResultsLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", DesignSample.nothing, emptyList())

@ViddikScreenshot(group = "Library", name = "NoResults_InkGouacheNight", width = 1280, height = 800)
@Composable
fun LibraryNoResultsNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", DesignSample.nothing, emptyList())

@ViddikScreenshot(group = "Library", name = "NoResults_BrightCel", width = 1280, height = 800)
@Composable
fun LibraryNoResultsCel() = LibraryIn(ToonThemes.BrightCel, "ru", DesignSample.nothing, emptyList())

@ViddikScreenshot(group = "Library", name = "NoResults_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun LibraryNoResultsLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", DesignSample.nothing, emptyList())

@ViddikScreenshot(group = "Library", name = "NoResults_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun LibraryNoResultsNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", DesignSample.nothing, emptyList())

@ViddikScreenshot(group = "Library", name = "NoResults_BrightCel_960x600", width = 960, height = 600)
@Composable
fun LibraryNoResultsCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", DesignSample.nothing, emptyList())

// B-42: the meeting before its transcript — the design's stages at «Готово», 46 % and «Ждёт», and a
// failure on diarization — under the sample meeting's header.
private val processing = stagesAt(PipelineStage.Diarization, 0.46)
private val failed = MeetingProgress.Failed("Сбой на разделении по голосам", {}, {})

@ViddikScreenshot(group = "Meeting", name = "Processing_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingProcessingLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", progress = processing)

@ViddikScreenshot(group = "Meeting", name = "Processing_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingProcessingNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", progress = processing)

@ViddikScreenshot(group = "Meeting", name = "Processing_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingProcessingCel() = LibraryIn(ToonThemes.BrightCel, "ru", progress = processing)

@ViddikScreenshot(group = "Meeting", name = "Processing_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingProcessingLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", progress = processing)

@ViddikScreenshot(group = "Meeting", name = "Processing_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingProcessingNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", progress = processing)

@ViddikScreenshot(group = "Meeting", name = "Processing_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingProcessingCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", progress = processing)

@ViddikScreenshot(group = "Meeting", name = "Failed_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingFailedLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", progress = failed)

@ViddikScreenshot(group = "Meeting", name = "Failed_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingFailedNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", progress = failed)

@ViddikScreenshot(group = "Meeting", name = "Failed_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingFailedCel() = LibraryIn(ToonThemes.BrightCel, "ru", progress = failed)

@ViddikScreenshot(group = "Meeting", name = "Failed_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingFailedLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", progress = failed)

@ViddikScreenshot(group = "Meeting", name = "Failed_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingFailedNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", progress = failed)

@ViddikScreenshot(group = "Meeting", name = "Failed_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingFailedCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", progress = failed)

// B-43: the find in a meeting, the sample's own words — «миграц» in the Russian meeting, «reindex» in
// the English one — at the first match.
@ViddikScreenshot(group = "Meeting", name = "Find_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingFindLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", find = true)

@ViddikScreenshot(group = "Meeting", name = "Find_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingFindNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", find = true)

@ViddikScreenshot(group = "Meeting", name = "Find_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingFindCel() = LibraryIn(ToonThemes.BrightCel, "ru", find = true)

@ViddikScreenshot(group = "Meeting", name = "Find_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingFindLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", find = true)

@ViddikScreenshot(group = "Meeting", name = "Find_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingFindNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", find = true)

@ViddikScreenshot(group = "Meeting", name = "Find_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingFindCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", find = true)

// B-44: the third turn playing, as the design's Meeting_Playing has it, and the audio gone by retention
// on 20 November, as Meeting_AudioDeleted says it.
private val playingThird: (
    MeetingPage,
) -> MeetingAudio = { MeetingAudio(playing = true, seconds = it.turns[2].seconds) }
private val goneByRetention: (MeetingPage) -> MeetingAudio = {
    MeetingAudio(
        deleted =
            audioDeletedLine(
                AudioDeletion("fixture", Instant.parse("2026-11-20T09:00:00Z"), AudioDeletionReason.Retention),
                moscow,
            ),
    )
}

@ViddikScreenshot(group = "Meeting", name = "Playing_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingPlayingLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", audio = playingThird)

@ViddikScreenshot(group = "Meeting", name = "Playing_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingPlayingNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", audio = playingThird)

@ViddikScreenshot(group = "Meeting", name = "Playing_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingPlayingCel() = LibraryIn(ToonThemes.BrightCel, "ru", audio = playingThird)

@ViddikScreenshot(group = "Meeting", name = "Playing_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingPlayingLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", audio = playingThird)

@ViddikScreenshot(group = "Meeting", name = "Playing_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingPlayingNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", audio = playingThird)

@ViddikScreenshot(group = "Meeting", name = "Playing_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingPlayingCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", audio = playingThird)

@ViddikScreenshot(group = "Meeting", name = "AudioDeleted_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingAudioDeletedLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", audio = goneByRetention)

@ViddikScreenshot(group = "Meeting", name = "AudioDeleted_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingAudioDeletedNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", audio = goneByRetention)

@ViddikScreenshot(group = "Meeting", name = "AudioDeleted_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingAudioDeletedCel() = LibraryIn(ToonThemes.BrightCel, "ru", audio = goneByRetention)

@ViddikScreenshot(group = "Meeting", name = "AudioDeleted_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingAudioDeletedLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", audio = goneByRetention)

@ViddikScreenshot(group = "Meeting", name = "AudioDeleted_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingAudioDeletedNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", audio = goneByRetention)

@ViddikScreenshot(group = "Meeting", name = "AudioDeleted_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingAudioDeletedCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", audio = goneByRetention)

// B-45: adding someone from the header with «Ан» typed, and the first turn's speaker being chosen.
private val addingAn = MeetingEdit(adding = "Ан", suggestions = listOf("Анна Ким", "Андрей Белов"))
private val reassigningFirst = MeetingEdit(reassigning = 0)

@ViddikScreenshot(group = "Meeting", name = "AddParticipant_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingAddParticipantLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", edit = addingAn)

@ViddikScreenshot(group = "Meeting", name = "AddParticipant_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingAddParticipantNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", edit = addingAn)

@ViddikScreenshot(group = "Meeting", name = "AddParticipant_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingAddParticipantCel() = LibraryIn(ToonThemes.BrightCel, "ru", edit = addingAn)

@ViddikScreenshot(group = "Meeting", name = "AddParticipant_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingAddParticipantLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", edit = addingAn)

@ViddikScreenshot(group = "Meeting", name = "AddParticipant_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingAddParticipantNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", edit = addingAn)

@ViddikScreenshot(group = "Meeting", name = "AddParticipant_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingAddParticipantCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", edit = addingAn)

@ViddikScreenshot(group = "Meeting", name = "ReassignTurn_InkGouacheLight", width = 1280, height = 800)
@Composable
fun MeetingReassignTurnLight() = LibraryIn(ToonThemes.InkGouacheLight, "ru", edit = reassigningFirst)

@ViddikScreenshot(group = "Meeting", name = "ReassignTurn_InkGouacheNight", width = 1280, height = 800)
@Composable
fun MeetingReassignTurnNight() = LibraryIn(ToonThemes.InkGouacheNight, "ru", edit = reassigningFirst)

@ViddikScreenshot(group = "Meeting", name = "ReassignTurn_BrightCel", width = 1280, height = 800)
@Composable
fun MeetingReassignTurnCel() = LibraryIn(ToonThemes.BrightCel, "ru", edit = reassigningFirst)

@ViddikScreenshot(group = "Meeting", name = "ReassignTurn_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun MeetingReassignTurnLightSmall() = LibraryIn(ToonThemes.InkGouacheLight, "en", edit = reassigningFirst)

@ViddikScreenshot(group = "Meeting", name = "ReassignTurn_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun MeetingReassignTurnNightSmall() = LibraryIn(ToonThemes.InkGouacheNight, "en", edit = reassigningFirst)

@ViddikScreenshot(group = "Meeting", name = "ReassignTurn_BrightCel_960x600", width = 960, height = 600)
@Composable
fun MeetingReassignTurnCelSmall() = LibraryIn(ToonThemes.BrightCel, "en", edit = reassigningFirst)

// B-46: the people screen, the sample's people, and its two dialogs over the whole window, as the design's
// PisarWindow lays the kit's ToonDialog there.
@Composable
private fun SpeakersIn(
    theme: ToonTokens,
    rows: List<PersonRow>,
    dialog: PeopleDialog? = null,
) = ToonTheme(theme, reduceMotion = true) {
    Box(Modifier.fillMaxSize()) {
        ToonStage(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                ToonTitleBar("", trafficSlots = true) { RecordButton(RecordingState.Idle, Recording) }
                WindowBody(
                    sidebar = { width ->
                        LibrarySidebar(
                            if (rows.isEmpty()) emptyList() else DesignSample.library,
                            width,
                            "",
                            {},
                            settingsOpen = false,
                            onNav = {},
                            speakersOpen = true,
                        )
                    },
                    panelSeed = if (rows.isEmpty()) PLACEHOLDER_PANEL else SPEAKERS_PANEL,
                ) { SpeakersView(rows) }
            }
        }
        dialog?.let { PeopleDialogView(it, onCancel = {}) }
    }
}

private val merging = PeopleDialog.Merge("Голос 5", "Денис Орлов")
private val deleting = PeopleDialog.Delete("Лена Гарсия")

@ViddikScreenshot(group = "Speakers", name = "Empty_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SpeakersEmptyLight() = SpeakersIn(ToonThemes.InkGouacheLight, emptyList())

@ViddikScreenshot(group = "Speakers", name = "Empty_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SpeakersEmptyNight() = SpeakersIn(ToonThemes.InkGouacheNight, emptyList())

@ViddikScreenshot(group = "Speakers", name = "Empty_BrightCel", width = 1280, height = 800)
@Composable
fun SpeakersEmptyCel() = SpeakersIn(ToonThemes.BrightCel, emptyList())

@ViddikScreenshot(group = "Speakers", name = "Content_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SpeakersContentLight() = SpeakersIn(ToonThemes.InkGouacheLight, DesignSample.people)

@ViddikScreenshot(group = "Speakers", name = "Content_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SpeakersContentNight() = SpeakersIn(ToonThemes.InkGouacheNight, DesignSample.people)

@ViddikScreenshot(group = "Speakers", name = "Content_BrightCel", width = 1280, height = 800)
@Composable
fun SpeakersContentCel() = SpeakersIn(ToonThemes.BrightCel, DesignSample.people)

@ViddikScreenshot(group = "Speakers", name = "Merge_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SpeakersMergeLight() = SpeakersIn(ToonThemes.InkGouacheLight, DesignSample.people, merging)

@ViddikScreenshot(group = "Speakers", name = "Merge_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SpeakersMergeNight() = SpeakersIn(ToonThemes.InkGouacheNight, DesignSample.people, merging)

@ViddikScreenshot(group = "Speakers", name = "Merge_BrightCel", width = 1280, height = 800)
@Composable
fun SpeakersMergeCel() = SpeakersIn(ToonThemes.BrightCel, DesignSample.people, merging)

@ViddikScreenshot(group = "Speakers", name = "DeleteProfile_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SpeakersDeleteProfileLight() = SpeakersIn(ToonThemes.InkGouacheLight, DesignSample.people, deleting)

@ViddikScreenshot(group = "Speakers", name = "DeleteProfile_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SpeakersDeleteProfileNight() = SpeakersIn(ToonThemes.InkGouacheNight, DesignSample.people, deleting)

@ViddikScreenshot(group = "Speakers", name = "DeleteProfile_BrightCel", width = 1280, height = 800)
@Composable
fun SpeakersDeleteProfileCel() = SpeakersIn(ToonThemes.BrightCel, DesignSample.people, deleting)

// B-47: the recording panel in the window — the recording pinned and chosen in the sidebar, the title
// bar's «Стоп» running — at the design's levels (the microphone at 0.6 of the meter, the call at 0.7), and
// the clocks stopped at 18:22:07 on 12 November, twelve minutes and seven seconds in.
private val designLevels = Levels(call = 0.1259f, microphone = 0.0631f)
private val wallAt: () -> ZonedDateTime = { ZonedDateTime.of(2026, 11, 12, 18, 22, 7, 0, moscow) }

@Composable
private fun RecordingWindowIn(
    theme: ToonTokens,
    state: RecordingState,
    levels: Levels,
    callEnded: Boolean = false,
    live: List<LiveTurn>? = null,
) = CompositionLocalProvider(LocalNanoClock provides { CAPTURE_NOW }, LocalWallClock provides wallAt) {
    ToonTheme(theme, reduceMotion = true) {
        Box(Modifier.fillMaxSize()) {
            ToonStage(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    ToonTitleBar("", trafficSlots = true) { RecordButton(state, Recording) }
                    WindowBody(
                        sidebar = { width ->
                            LibrarySidebar(
                                DesignSample.library,
                                width,
                                "",
                                {},
                                settingsOpen = false,
                                onNav = {},
                                selected = PINNED_RECORDING,
                                recording =
                                    pinnedRecording(
                                        if (state ==
                                            RecordingState.Stopping
                                        ) {
                                            RecordingState.Recording(capture())
                                        } else {
                                            state
                                        },
                                    ),
                            )
                        },
                        panelSeed = RECORDING_PANEL,
                    ) { RecordingScreen(state, Recording, levels = levels, stoppingCapture = capture(), live = live) }
                }
            }
            if (callEnded) CallEndedDialog(onStop = {}, onKeep = {})
        }
    }
}

private fun silentLevels() = Levels(call = 0f, microphone = 0.0631f)

// The live text on the panel (B-80). Not in the design: the kit's stickers and type in the panel's style,
// the first minutes of a made-up release call, few lines and many.
private val liveCall =
    listOf(
        false to "Всем привет, начинаем? Сегодня три вопроса: релиз, бюджет на дизайн и кто едет на конференцию.",
        true to "Привет. Давай с релиза, там больше всего неясного.",
        false to "Хорошо. Сборка-кандидат готова со вторника, но тесты на Windows падают через раз.",
        false to "Я посмотрела: это гонка в тесте сжатия, не в продукте.",
        true to "Тогда чиним тест и не двигаем дату. Кто возьмёт?",
        false to "Я возьму, к четвергу будет.",
        true to "Отлично. Бюджет на дизайн: макетов для нового экрана нет, рисуем сами из кита.",
        false to "Согласна, дизайнера сейчас не найдём быстрее, чем за месяц.",
        false to "Но тогда давайте хотя бы снимем скриншоты во всех трёх темах и посмотрим вместе.",
        true to "Да, приложу к пулл-реквесту. Конференция — кто хочет поехать?",
    )

private fun liveLines(n: Int) =
    liveTurns(
        liveCall.take(n).mapIndexed { i, (me, text) ->
            io.github.youndie.pisar.mcp.LiveText(
                i,
                4.0 + i * 11.5,
                4.0 + i * 11.5 + 8,
                if (me) "me" else "unattributed",
                text,
            )
        },
    )

@Composable
private fun liveRecording(
    theme: ToonTokens,
    n: Int,
) = RecordingWindowIn(theme, RecordingState.Recording(capture()), designLevels, live = liveLines(n))

@ViddikScreenshot(group = "Recording", name = "LiveFew_InkGouacheLight", width = 1280, height = 800)
@Composable
fun RecordingLiveFewLight() = liveRecording(ToonThemes.InkGouacheLight, 2)

@ViddikScreenshot(group = "Recording", name = "LiveFew_InkGouacheNight", width = 1280, height = 800)
@Composable
fun RecordingLiveFewNight() = liveRecording(ToonThemes.InkGouacheNight, 2)

@ViddikScreenshot(group = "Recording", name = "LiveFew_BrightCel", width = 1280, height = 800)
@Composable
fun RecordingLiveFewCel() = liveRecording(ToonThemes.BrightCel, 2)

@ViddikScreenshot(group = "Recording", name = "LiveMany_InkGouacheLight", width = 1280, height = 800)
@Composable
fun RecordingLiveManyLight() = liveRecording(ToonThemes.InkGouacheLight, 10)

@ViddikScreenshot(group = "Recording", name = "LiveMany_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun RecordingLiveManyLightSmall() = liveRecording(ToonThemes.InkGouacheLight, 10)

@ViddikScreenshot(group = "Recording", name = "LiveMany_InkGouacheNight", width = 1280, height = 800)
@Composable
fun RecordingLiveManyNight() = liveRecording(ToonThemes.InkGouacheNight, 10)

@ViddikScreenshot(group = "Recording", name = "LiveMany_BrightCel", width = 1280, height = 800)
@Composable
fun RecordingLiveManyCel() = liveRecording(ToonThemes.BrightCel, 10)

@ViddikScreenshot(group = "Recording", name = "LiveEmpty_InkGouacheLight", width = 1280, height = 800)
@Composable
fun RecordingLiveEmptyLight() = liveRecording(ToonThemes.InkGouacheLight, 0)

// «Созвон закончен?» (B-76) over a running recording. Not in the design: the kit's dialog, as the people
// screen's are.
@ViddikScreenshot(group = "Recording", name = "CallEnded_InkGouacheLight", width = 1280, height = 800)
@Composable
fun RecordingCallEndedLight() =
    RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Recording(capture()), silentLevels(), callEnded = true)

@ViddikScreenshot(group = "Recording", name = "CallEnded_InkGouacheNight", width = 1280, height = 800)
@Composable
fun RecordingCallEndedNight() =
    RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Recording(capture()), silentLevels(), callEnded = true)

@ViddikScreenshot(group = "Recording", name = "CallEnded_BrightCel", width = 1280, height = 800)
@Composable
fun RecordingCallEndedCel() =
    RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Recording(capture()), silentLevels(), callEnded = true)

@ViddikScreenshot(group = "Recording", name = "Recording_InkGouacheLight", width = 1280, height = 800)
@Composable
fun RecordingRecordingLight() =
    RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Recording(capture()), designLevels)

@ViddikScreenshot(group = "Recording", name = "Recording_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun RecordingRecordingLightSmall() =
    RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Recording(capture()), designLevels)

@ViddikScreenshot(group = "Recording", name = "Recording_InkGouacheNight", width = 1280, height = 800)
@Composable
fun RecordingRecordingNight() =
    RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Recording(capture()), designLevels)

@ViddikScreenshot(group = "Recording", name = "Recording_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun RecordingRecordingNightSmall() =
    RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Recording(capture()), designLevels)

@ViddikScreenshot(group = "Recording", name = "Recording_BrightCel", width = 1280, height = 800)
@Composable
fun RecordingRecordingCel() = RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Recording(capture()), designLevels)

@ViddikScreenshot(group = "Recording", name = "Recording_BrightCel_960x600", width = 960, height = 600)
@Composable
fun RecordingRecordingCelSmall() =
    RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Recording(capture()), designLevels)

@ViddikScreenshot(group = "Recording", name = "Silent_InkGouacheLight", width = 1280, height = 800)
@Composable
fun RecordingSilentLight() =
    RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Silent(capture()), silentLevels())

@ViddikScreenshot(group = "Recording", name = "Silent_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun RecordingSilentLightSmall() =
    RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Silent(capture()), silentLevels())

@ViddikScreenshot(group = "Recording", name = "Silent_InkGouacheNight", width = 1280, height = 800)
@Composable
fun RecordingSilentNight() =
    RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Silent(capture()), silentLevels())

@ViddikScreenshot(group = "Recording", name = "Silent_InkGouacheNight_960x600", width = 960, height = 600)
@Composable
fun RecordingSilentNightSmall() =
    RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Silent(capture()), silentLevels())

@ViddikScreenshot(group = "Recording", name = "Silent_BrightCel", width = 1280, height = 800)
@Composable
fun RecordingSilentCel() = RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Silent(capture()), silentLevels())

@ViddikScreenshot(group = "Recording", name = "Silent_BrightCel_960x600", width = 960, height = 600)
@Composable
fun RecordingSilentCelSmall() =
    RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Silent(capture()), silentLevels())

@ViddikScreenshot(
    group = "Recording",
    name = "Stopping_InkGouacheLight",
    width = 1280,
    height = 800,
    captureAtMillis = 500,
)
@Composable
fun RecordingStoppingLight() = RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Stopping, designLevels)

@ViddikScreenshot(
    group = "Recording",
    name = "Stopping_InkGouacheLight_960x600",
    width = 960,
    height = 600,
    captureAtMillis = 500,
)
@Composable
fun RecordingStoppingLightSmall() = RecordingWindowIn(ToonThemes.InkGouacheLight, RecordingState.Stopping, designLevels)

@ViddikScreenshot(
    group = "Recording",
    name = "Stopping_InkGouacheNight",
    width = 1280,
    height = 800,
    captureAtMillis = 500,
)
@Composable
fun RecordingStoppingNight() = RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Stopping, designLevels)

@ViddikScreenshot(
    group = "Recording",
    name = "Stopping_InkGouacheNight_960x600",
    width = 960,
    height = 600,
    captureAtMillis = 500,
)
@Composable
fun RecordingStoppingNightSmall() = RecordingWindowIn(ToonThemes.InkGouacheNight, RecordingState.Stopping, designLevels)

@ViddikScreenshot(group = "Recording", name = "Stopping_BrightCel", width = 1280, height = 800, captureAtMillis = 500)
@Composable
fun RecordingStoppingCel() = RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Stopping, designLevels)

@ViddikScreenshot(
    group = "Recording",
    name = "Stopping_BrightCel_960x600",
    width = 960,
    height = 600,
    captureAtMillis = 500,
)
@Composable
fun RecordingStoppingCelSmall() = RecordingWindowIn(ToonThemes.BrightCel, RecordingState.Stopping, designLevels)

// B-48: Settings in the window, the sample's library beside it: every model here (or the voices' coming
// down, 210 of 480 MB), the design's storage figures, audio kept 90 days, and MCP off or on.
private val modelsHere = modelRows { true }
private val voicesComing = modelRows { it == io.github.youndie.pisar.pipeline.ModelManifest.parakeetV3 }
private val designStorage =
    StorageInfo("~/Library/Application Support/pisar", "Занято 12,4 ГБ", "214 созвонов, из них 9,8 ГБ — аудио")
private val mcpOn =
    McpState.On("http://127.0.0.1:7429/mcp", "pisar_tk_9f3c0d6e8b1a4c27a21e", Instant.parse("2026-11-12T15:41:00Z"))

@Composable
private fun SettingsIn(
    theme: Int,
    mcp: McpState = McpState.Off(),
    models: List<ModelRow> = modelsHere,
    downloading: String? = null,
    systemAudio: String = ControlMessage.Grants.GRANTED,
) = ToonTheme(
    listOf(ToonThemes.InkGouacheLight, ToonThemes.InkGouacheNight, ToonThemes.BrightCel)[theme],
    reduceMotion = true,
) {
    ToonStage(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToonTitleBar("", trafficSlots = true) { RecordButton(RecordingState.Idle, Recording) }
            WindowBody(
                sidebar = { width ->
                    LibrarySidebar(DesignSample.library, width, "", {}, settingsOpen = true, onNav = {})
                },
                panelSeed = SETTINGS_PANEL,
            ) {
                SettingsScreen(
                    mcp,
                    Mcp,
                    retentionDays = 90,
                    zone = moscow,
                    models = models,
                    downloading = downloading,
                    storage = designStorage,
                    look = Look(theme),
                    permissions = SettingsPermissions(ControlMessage.Grants.GRANTED, systemAudio) {},
                )
            }
        }
    }
}

@ViddikScreenshot(group = "Settings", name = "Default_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SettingsDefaultInkGouacheLight() = SettingsIn(0)

@ViddikScreenshot(group = "Settings", name = "Default_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SettingsDefaultInkGouacheNight() = SettingsIn(1)

@ViddikScreenshot(group = "Settings", name = "Default_BrightCel", width = 1280, height = 800)
@Composable
fun SettingsDefaultBrightCel() = SettingsIn(2)

@ViddikScreenshot(group = "Settings", name = "McpOff_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SettingsMcpOffInkGouacheLight() = SettingsIn(0)

@ViddikScreenshot(group = "Settings", name = "McpOff_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SettingsMcpOffInkGouacheNight() = SettingsIn(1)

@ViddikScreenshot(group = "Settings", name = "McpOff_BrightCel", width = 1280, height = 800)
@Composable
fun SettingsMcpOffBrightCel() = SettingsIn(2)

@ViddikScreenshot(group = "Settings", name = "McpOn_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SettingsMcpOnInkGouacheLight() = SettingsIn(0, mcp = mcpOn)

@ViddikScreenshot(group = "Settings", name = "McpOn_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SettingsMcpOnInkGouacheNight() = SettingsIn(1, mcp = mcpOn)

@ViddikScreenshot(group = "Settings", name = "McpOn_BrightCel", width = 1280, height = 800)
@Composable
fun SettingsMcpOnBrightCel() = SettingsIn(2, mcp = mcpOn)

/**
 * Not in the design: the window's new default size and the smallest, where Settings goes to one column
 * so the MCP buttons stay inside the panel (live test, 2026-11-14).
 */
@ViddikScreenshot(group = "Settings", name = "McpOn_InkGouacheLight_1100x720", width = 1100, height = 720)
@Composable
fun SettingsMcpOnDefaultWindow() = SettingsIn(0, mcp = mcpOn)

@ViddikScreenshot(group = "Settings", name = "McpOn_InkGouacheLight_960x600", width = 960, height = 600)
@Composable
fun SettingsMcpOnOneColumn() = SettingsIn(0, mcp = mcpOn)

@ViddikScreenshot(group = "Settings", name = "PermissionMissing_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SettingsPermissionMissingInkGouacheLight() = SettingsIn(0, systemAudio = ControlMessage.Grants.DENIED)

@ViddikScreenshot(group = "Settings", name = "PermissionMissing_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SettingsPermissionMissingInkGouacheNight() = SettingsIn(1, systemAudio = ControlMessage.Grants.DENIED)

@ViddikScreenshot(group = "Settings", name = "PermissionMissing_BrightCel", width = 1280, height = 800)
@Composable
fun SettingsPermissionMissingBrightCel() = SettingsIn(2, systemAudio = ControlMessage.Grants.DENIED)

@ViddikScreenshot(group = "Settings", name = "ModelDownloading_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SettingsModelDownloadingInkGouacheLight() =
    SettingsIn(0, models = voicesComing, downloading = downloadLine(210_000_000, 480_000_000))

@ViddikScreenshot(group = "Settings", name = "ModelDownloading_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SettingsModelDownloadingInkGouacheNight() =
    SettingsIn(1, models = voicesComing, downloading = downloadLine(210_000_000, 480_000_000))

@ViddikScreenshot(group = "Settings", name = "ModelDownloading_BrightCel", width = 1280, height = 800)
@Composable
fun SettingsModelDownloadingBrightCel() =
    SettingsIn(2, models = voicesComing, downloading = downloadLine(210_000_000, 480_000_000))

// B-52: «Кто это?» over the Russian meeting, the design's own voice and candidates.
private val namingSample =
    NamingPage(
        MeetingPerson("ol", "Голос 3", "3", ToonSpeakerKind.Unnamed),
        "23 реплики · 3 мин 10 с",
        listOf(
            "04:12" to "Давайте. Регресс по вебу мы прошли на семьдесят процентов.",
            "04:31" to "По e2e беда. Флаки-тесты, четыре штуки, падают через раз.",
            "05:02" to "Новые, наверное, да. Старые два — нет, там реально гонка в тесте.",
        ),
        listOf(NamingCandidate("Лена Гарсия", "Л", 5, 2, "в списке созвона")),
        listOf(
            NamingCandidate("Оля Смирнова", "О", 4, 2, "похожий голос"),
            NamingCandidate("Анна Ким", "А", 7, 0, ""),
            NamingCandidate("Олег Пак", "О", 1, 1, ""),
        ),
        NamingClip(252.0, 264.0),
    )

@Composable
private fun NamingIn(theme: ToonTokens) =
    ToonTheme(theme, reduceMotion = true) {
        Box(Modifier.fillMaxSize()) {
            LibraryIn(theme, "ru")
            NamingOver({ w -> NamingSheet(namingSample, w, clipAt = 4.0) })
        }
    }

@ViddikScreenshot(group = "Speakers", name = "Naming_InkGouacheLight", width = 1280, height = 800)
@Composable
fun SpeakersNamingLight() = NamingIn(ToonThemes.InkGouacheLight)

@ViddikScreenshot(group = "Speakers", name = "Naming_InkGouacheNight", width = 1280, height = 800)
@Composable
fun SpeakersNamingNight() = NamingIn(ToonThemes.InkGouacheNight)

@ViddikScreenshot(group = "Speakers", name = "Naming_BrightCel", width = 1280, height = 800)
@Composable
fun SpeakersNamingCel() = NamingIn(ToonThemes.BrightCel)

// B-58: a voice whose one line runs to a page, with a dozen known people, in the smallest window: three
// lines of it, the body scrolled, the buttons in the window.
private val namingLong =
    NamingPage(
        MeetingPerson("v2", "Голос 2", "2", ToonSpeakerKind.Unnamed),
        "1 реплика · 9 мин 0 с",
        listOf(
            "00:00" to
                List(60) { "Давайте пройдём по регрессу ещё раз, с самого начала и по каждому пункту." }
                    .joinToString(" "),
        ),
        emptyList(),
        List(12) { NamingCandidate("Участник ${it + 1}", "У", it % 8, it % 3, "") },
        NamingClip(0.0, 15.0),
    )

@ViddikScreenshot(group = "Speakers", name = "Naming_LongLine_InkGouacheLight", width = 960, height = 600)
@Composable
fun SpeakersNamingLongLine() =
    ToonTheme(ToonThemes.InkGouacheLight, reduceMotion = true) {
        Box(Modifier.fillMaxSize()) {
            LibraryIn(ToonThemes.InkGouacheLight, "ru")
            NamingOver({ w -> NamingSheet(namingLong, w) })
        }
    }

// B-53: the setup sheet over the Russian meeting, as the design's Recording page lays it, at both sizes
// in the three themes. The microphone is the design's.
private val macBook = ControlMessage.Input("BuiltInMicrophoneDevice", "MacBook Pro", isDefault = true)

private val setup =
    RecordingState.Setup(listOf(zoom, chrome, SystemSource), zoom, TITLE, listOf("Марина", "Тимур"), listOf(macBook))

@Composable
private fun SetupIn(
    theme: ToonTokens,
    state: RecordingState,
    key: String,
) = ToonTheme(theme, reduceMotion = true) {
    CompositionLocalProvider(LocalNanoClock provides { CAPTURE_NOW }) {
        Box(Modifier.fillMaxSize()) {
            LibraryIn(theme, key)
            NamingOver({ w ->
                SetupSheet(state, Recording, w, levels = designLevels, from = setup, onSettings = {})
            })
        }
    }
}

private val noSource = RecordingState.SetupNoSource(TITLE, listOf("Марина", "Тимур"), listOf(macBook))
private val refused = RecordingState.StartFailed("capture_failed", "the system refused the audio tap: no permission")

@ViddikScreenshot(
    group = "Recording",
    name = "Setup_InkGouacheLight",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingSetupLight() = SetupIn(ToonThemes.InkGouacheLight, setup, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Setup_InkGouacheLight_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingSetupLightSmall() = SetupIn(ToonThemes.InkGouacheLight, setup, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Setup_InkGouacheNight",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingSetupNight() = SetupIn(ToonThemes.InkGouacheNight, setup, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Setup_InkGouacheNight_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingSetupNightSmall() = SetupIn(ToonThemes.InkGouacheNight, setup, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Setup_BrightCel",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingSetupCel() = SetupIn(ToonThemes.BrightCel, setup, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Setup_BrightCel_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingSetupCelSmall() = SetupIn(ToonThemes.BrightCel, setup, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "SetupNoSource_InkGouacheLight",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingSetupNoSourceLight() = SetupIn(ToonThemes.InkGouacheLight, noSource, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "SetupNoSource_InkGouacheLight_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingSetupNoSourceLightSmall() = SetupIn(ToonThemes.InkGouacheLight, noSource, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "SetupNoSource_InkGouacheNight",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingSetupNoSourceNight() = SetupIn(ToonThemes.InkGouacheNight, noSource, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "SetupNoSource_InkGouacheNight_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingSetupNoSourceNightSmall() = SetupIn(ToonThemes.InkGouacheNight, noSource, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "SetupNoSource_BrightCel",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingSetupNoSourceCel() = SetupIn(ToonThemes.BrightCel, noSource, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "SetupNoSource_BrightCel_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingSetupNoSourceCelSmall() = SetupIn(ToonThemes.BrightCel, noSource, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Starting_InkGouacheLight",
    width = 1280,
    height = 800,
    captureAtMillis = 500,
)
@Composable
fun RecordingStartingLight() = SetupIn(ToonThemes.InkGouacheLight, RecordingState.Starting(zoom), "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Starting_InkGouacheLight_960x600",
    width = 960,
    height = 600,
    captureAtMillis = 500,
)
@Composable
fun RecordingStartingLightSmall() = SetupIn(ToonThemes.InkGouacheLight, RecordingState.Starting(zoom), "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Starting_InkGouacheNight",
    width = 1280,
    height = 800,
    captureAtMillis = 500,
)
@Composable
fun RecordingStartingNight() = SetupIn(ToonThemes.InkGouacheNight, RecordingState.Starting(zoom), "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Starting_InkGouacheNight_960x600",
    width = 960,
    height = 600,
    captureAtMillis = 500,
)
@Composable
fun RecordingStartingNightSmall() = SetupIn(ToonThemes.InkGouacheNight, RecordingState.Starting(zoom), "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Starting_BrightCel",
    width = 1280,
    height = 800,
    captureAtMillis = 500,
)
@Composable
fun RecordingStartingCel() = SetupIn(ToonThemes.BrightCel, RecordingState.Starting(zoom), "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "Starting_BrightCel_960x600",
    width = 960,
    height = 600,
    captureAtMillis = 500,
)
@Composable
fun RecordingStartingCelSmall() = SetupIn(ToonThemes.BrightCel, RecordingState.Starting(zoom), "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "StartFailed_InkGouacheLight",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingStartFailedLight() = SetupIn(ToonThemes.InkGouacheLight, refused, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "StartFailed_InkGouacheLight_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingStartFailedLightSmall() = SetupIn(ToonThemes.InkGouacheLight, refused, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "StartFailed_InkGouacheNight",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingStartFailedNight() = SetupIn(ToonThemes.InkGouacheNight, refused, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "StartFailed_InkGouacheNight_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingStartFailedNightSmall() = SetupIn(ToonThemes.InkGouacheNight, refused, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "StartFailed_BrightCel",
    width = 1280,
    height = 800,
)
@Composable
fun RecordingStartFailedCel() = SetupIn(ToonThemes.BrightCel, refused, "ru")

@ViddikScreenshot(
    group = "Recording",
    name = "StartFailed_BrightCel_960x600",
    width = 960,
    height = 600,
)
@Composable
fun RecordingStartFailedCelSmall() = SetupIn(ToonThemes.BrightCel, refused, "ru")
