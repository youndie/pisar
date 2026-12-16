package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.toon.theme.ToonTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The first run's content (B-49): what each state's buttons say and whether they can be pressed. */
@OptIn(ExperimentalTestApi::class)
class OnboardingScreenTest {
    private class Pressed : OnboardingActions {
        val presses = mutableListOf<String>()

        override fun primary() {
            presses += "primary"
        }

        override fun secondary() {
            presses += "secondary"
        }
    }

    @Test
    fun `the buttons go to the actions, and wait while the system's prompt is up`() {
        val pressed = Pressed()
        runComposeUiTest {
            var state by androidx.compose.runtime.mutableStateOf(OnboardingState(step = OnboardingStep.SystemAudio))
            setContent { ToonTheme { OnboardingScreen(state, pressed) } }
            onNodeWithText("Разрешить звук системы").performClick()
            onNodeWithText("Не сейчас").performClick()
            assertEquals(listOf("primary", "secondary"), pressed.presses)
            onNodeWithTag("onboarding-step").assertTextEquals("ШАГ 3 ИЗ 5")
            state = state.copy(asking = true)
            waitForIdle()
            onNodeWithTag("onboarding-primary").assertIsNotEnabled()
            onNodeWithTag("onboarding-secondary").assertIsNotEnabled()
            state = OnboardingState(step = OnboardingStep.Denied)
            waitForIdle()
            onNodeWithTag("onboarding-step").assertTextEquals("ШАГ 3 ИЗ 5")
            onNodeWithText("Открыть Системные настройки").assertIsEnabled()
        }
    }

    @Test
    fun `the models are asked for first, then the button waits for the download to end`() {
        runComposeUiTest {
            var state by androidx.compose.runtime.mutableStateOf(
                OnboardingState(step = OnboardingStep.ModelDownload, models = onboardingModels()),
            )
            setContent { ToonTheme { OnboardingScreen(state, Pressed()) } }
            onNodeWithText("Загрузить").assertIsEnabled()
            state = state.copy(download = OnboardingDownload(790_000_000, 2_100_000_000, 120))
            waitForIdle()
            onNodeWithText("Дальше").assertIsNotEnabled()
            onNodeWithText("Загружаю 790 МБ из 2,1 ГБ · около 2 минут").assertExists()
            state = state.copy(download = OnboardingDownload(2_100_000_000, 2_100_000_000, 0), modelsReady = true)
            waitForIdle()
            onNodeWithText("Дальше").assertIsEnabled()
        }
    }
}
