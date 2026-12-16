package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.toon.component.ToonTitleBar
import io.github.youndie.toon.theme.ToonStage
import io.github.youndie.toon.theme.ToonTheme
import io.github.youndie.toon.theme.ToonThemes
import io.github.youndie.toon.tokens.ToonTokens
import io.github.youndie.viddik.annotations.ViddikScreenshot

// B-49: the first run's six states in the three themes, at the references' one size. The window has no
// sidebar and no record button; the title bar draws the window controls' places, as the design does.

private object OnboardingNoActions : OnboardingActions {
    override fun primary() = Unit

    override fun secondary() = Unit
}

private val MODELS = ModelManifest.all.sumOf { it.size }

/** The design's sample for each state: its download at 38 %, its meters at 0.6. */
internal fun onboardingSample(step: OnboardingStep): OnboardingState =
    OnboardingState(
        step = step,
        models = onboardingModels(),
        // The design's 38 % of the models this app installs (the design lists other models, of 2.1 GB).
        download = OnboardingDownload(MODELS * 38 / 100, MODELS, 120).takeIf { step == OnboardingStep.ModelDownload },
        microphone = "MacBook Pro",
        callSource = "сейчас: Safari",
        microphoneLevel = 0.6f,
        callLevel = 0.6f,
    )

@Composable
private fun OnboardingIn(
    theme: ToonTokens,
    step: OnboardingStep,
) = ToonTheme(theme, reduceMotion = true) {
    ToonStage(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToonTitleBar("", trafficSlots = true) {}
            Box(Modifier.weight(1f)) { OnboardingScreen(onboardingSample(step), OnboardingNoActions) }
        }
    }
}

@ViddikScreenshot(group = "Onboarding", name = "Welcome_InkGouacheLight", width = 1280, height = 800)
@Composable
fun OnboardingWelcomeLight() = OnboardingIn(ToonThemes.InkGouacheLight, OnboardingStep.Welcome)

@ViddikScreenshot(group = "Onboarding", name = "Welcome_InkGouacheNight", width = 1280, height = 800)
@Composable
fun OnboardingWelcomeNight() = OnboardingIn(ToonThemes.InkGouacheNight, OnboardingStep.Welcome)

@ViddikScreenshot(group = "Onboarding", name = "Welcome_BrightCel", width = 1280, height = 800)
@Composable
fun OnboardingWelcomeCel() = OnboardingIn(ToonThemes.BrightCel, OnboardingStep.Welcome)

@ViddikScreenshot(group = "Onboarding", name = "Microphone_InkGouacheLight", width = 1280, height = 800)
@Composable
fun OnboardingMicrophoneLight() = OnboardingIn(ToonThemes.InkGouacheLight, OnboardingStep.Microphone)

@ViddikScreenshot(group = "Onboarding", name = "Microphone_InkGouacheNight", width = 1280, height = 800)
@Composable
fun OnboardingMicrophoneNight() = OnboardingIn(ToonThemes.InkGouacheNight, OnboardingStep.Microphone)

@ViddikScreenshot(group = "Onboarding", name = "Microphone_BrightCel", width = 1280, height = 800)
@Composable
fun OnboardingMicrophoneCel() = OnboardingIn(ToonThemes.BrightCel, OnboardingStep.Microphone)

@ViddikScreenshot(group = "Onboarding", name = "SystemAudio_InkGouacheLight", width = 1280, height = 800)
@Composable
fun OnboardingSystemAudioLight() = OnboardingIn(ToonThemes.InkGouacheLight, OnboardingStep.SystemAudio)

@ViddikScreenshot(group = "Onboarding", name = "SystemAudio_InkGouacheNight", width = 1280, height = 800)
@Composable
fun OnboardingSystemAudioNight() = OnboardingIn(ToonThemes.InkGouacheNight, OnboardingStep.SystemAudio)

@ViddikScreenshot(group = "Onboarding", name = "SystemAudio_BrightCel", width = 1280, height = 800)
@Composable
fun OnboardingSystemAudioCel() = OnboardingIn(ToonThemes.BrightCel, OnboardingStep.SystemAudio)

@ViddikScreenshot(group = "Onboarding", name = "ModelDownload_InkGouacheLight", width = 1280, height = 800)
@Composable
fun OnboardingModelDownloadLight() = OnboardingIn(ToonThemes.InkGouacheLight, OnboardingStep.ModelDownload)

@ViddikScreenshot(group = "Onboarding", name = "ModelDownload_InkGouacheNight", width = 1280, height = 800)
@Composable
fun OnboardingModelDownloadNight() = OnboardingIn(ToonThemes.InkGouacheNight, OnboardingStep.ModelDownload)

@ViddikScreenshot(group = "Onboarding", name = "ModelDownload_BrightCel", width = 1280, height = 800)
@Composable
fun OnboardingModelDownloadCel() = OnboardingIn(ToonThemes.BrightCel, OnboardingStep.ModelDownload)

@ViddikScreenshot(group = "Onboarding", name = "TestCapture_InkGouacheLight", width = 1280, height = 800)
@Composable
fun OnboardingTestCaptureLight() = OnboardingIn(ToonThemes.InkGouacheLight, OnboardingStep.TestCapture)

@ViddikScreenshot(group = "Onboarding", name = "TestCapture_InkGouacheNight", width = 1280, height = 800)
@Composable
fun OnboardingTestCaptureNight() = OnboardingIn(ToonThemes.InkGouacheNight, OnboardingStep.TestCapture)

@ViddikScreenshot(group = "Onboarding", name = "TestCapture_BrightCel", width = 1280, height = 800)
@Composable
fun OnboardingTestCaptureCel() = OnboardingIn(ToonThemes.BrightCel, OnboardingStep.TestCapture)

@ViddikScreenshot(group = "Onboarding", name = "Denied_InkGouacheLight", width = 1280, height = 800)
@Composable
fun OnboardingDeniedLight() = OnboardingIn(ToonThemes.InkGouacheLight, OnboardingStep.Denied)

@ViddikScreenshot(group = "Onboarding", name = "Denied_InkGouacheNight", width = 1280, height = 800)
@Composable
fun OnboardingDeniedNight() = OnboardingIn(ToonThemes.InkGouacheNight, OnboardingStep.Denied)

@ViddikScreenshot(group = "Onboarding", name = "Denied_BrightCel", width = 1280, height = 800)
@Composable
fun OnboardingDeniedCel() = OnboardingIn(ToonThemes.BrightCel, OnboardingStep.Denied)
