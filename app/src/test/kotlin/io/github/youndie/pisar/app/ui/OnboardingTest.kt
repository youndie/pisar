package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.app.companion.ControlMessage.Grants
import io.github.youndie.pisar.app.recording.CaptureProbe
import io.github.youndie.pisar.app.recording.Levels
import io.github.youndie.pisar.app.recording.SystemAccess
import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.ModelPackage
import java.util.concurrent.Executor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The first run's steps behind its two buttons (B-49), on fakes and an executor that runs at once. */
class OnboardingTest {
    private class FakeAccess(
        var grants: Grants = Grants(Grants.UNDETERMINED, Grants.UNDETERMINED),
        val answers: MutableMap<String, String> = mutableMapOf(),
    ) : SystemAccess {
        val asked = mutableListOf<String>()

        override fun status() = grants

        override fun request(permission: String): Grants {
            asked += permission
            val answer = answers[permission] ?: Grants.DENIED
            grants =
                if (permission ==
                    SystemAccess.MICROPHONE
                ) {
                    grants.copy(microphone = answer)
                } else {
                    grants.copy(systemAudio = answer)
                }
            return grants
        }
    }

    private class FakeProbe : CaptureProbe {
        var running = 0
        var levels: ((Levels) -> Unit)? = null

        override fun start(
            onNames: (String, String) -> Unit,
            onLevels: (Levels) -> Unit,
        ): AutoCloseable {
            running++
            onNames("MacBook Pro Microphone", "сейчас: Safari")
            levels = onLevels
            return AutoCloseable {
                running--
                levels = null
            }
        }
    }

    private class Run(
        val access: FakeAccess? = FakeAccess(),
        installed: Set<ModelPackage> = emptySet(),
        val failDownload: Boolean = false,
    ) {
        val installedNow = installed.toMutableSet()
        val probe = FakeProbe()
        var settingsOpened = 0
        var finished = 0
        val onboarding =
            Onboarding(
                access = access,
                models = ModelManifest.all,
                modelLines = onboardingModels(),
                isInstalled = { it in installedNow },
                installer = { model, progress ->
                    if (failDownload) error("no network")
                    progress(model.size / 2, model.size)
                    progress(model.size, model.size)
                    installedNow += model
                },
                probe = probe,
                openSystemSettings = { settingsOpened++ },
                finished = { finished++ },
                executor = Executor { it.run() },
            )
        val step get() = onboarding.state.value.step
    }

    @Test
    fun `a first run on a Mac goes through every step, asking the system for each permission`() {
        val run =
            Run(FakeAccess(answers = mutableMapOf("microphone" to Grants.GRANTED, "systemAudio" to Grants.GRANTED)))
        assertEquals(OnboardingStep.Welcome, run.step)
        run.onboarding.primary()
        assertEquals(OnboardingStep.Microphone, run.step)
        run.onboarding.primary()
        assertEquals(OnboardingStep.SystemAudio, run.step)
        run.onboarding.primary()
        assertEquals(listOf("microphone", "systemAudio"), run.access!!.asked)
        assertEquals(OnboardingStep.ModelDownload, run.step)
        assertEquals(0, run.finished, "not finished yet")
        run.onboarding.primary()
        assertTrue(run.onboarding.state.value.modelsReady)
        assertEquals(ModelManifest.all.toSet(), run.installedNow, "every model installed")
        run.onboarding.primary()
        assertEquals(OnboardingStep.TestCapture, run.step)
        assertEquals(1, run.probe.running)
        run.probe.levels!!(Levels(call = 0.5f))
        assertTrue(run.onboarding.state.value.callLevel > 0f, "the call's meter moved")
        assertEquals("сейчас: Safari", run.onboarding.state.value.callSource)
        run.onboarding.primary()
        assertEquals(1, run.finished)
        assertEquals(0, run.probe.running, "the probe stops with the first run")
    }

    @Test
    fun `nothing is downloaded until the owner asks, and a failed download says why and can be retried`() {
        val run = Run(access = null, failDownload = true)
        run.onboarding.primary()
        assertEquals(OnboardingStep.ModelDownload, run.step)
        assertNull(run.onboarding.state.value.download)
        assertTrue(run.installedNow.isEmpty())
        run.onboarding.primary()
        assertNull(run.onboarding.state.value.download)
        assertEquals("no network", run.onboarding.state.value.downloadFailed)
        assertEquals(OnboardingStep.ModelDownload, run.step)
    }

    @Test
    fun `what is granted or installed already is skipped, and on Windows both permissions are`() {
        val all = ModelManifest.all.toSet()
        val granted = Run(FakeAccess(Grants(Grants.GRANTED, Grants.GRANTED)), installed = all)
        granted.onboarding.primary()
        assertEquals(OnboardingStep.TestCapture, granted.step)
        assertTrue(granted.access!!.asked.isEmpty())
        val windows = Run(access = null)
        windows.onboarding.primary()
        assertEquals(OnboardingStep.ModelDownload, windows.step)
    }

    @Test
    fun `the system's audio refused leads to Denied, which opens the settings and goes on once it is granted`() {
        val run = Run(FakeAccess(Grants(Grants.GRANTED, Grants.UNDETERMINED)))
        run.onboarding.primary()
        assertEquals(OnboardingStep.SystemAudio, run.step)
        run.onboarding.primary()
        assertEquals(OnboardingStep.Denied, run.step)
        run.onboarding.primary()
        assertEquals(1, run.settingsOpened)
        run.onboarding.secondary()
        assertEquals(OnboardingStep.Denied, run.step, "still not granted")
        run.access!!.grants = Grants(Grants.GRANTED, Grants.GRANTED)
        run.onboarding.secondary()
        assertEquals(OnboardingStep.ModelDownload, run.step)
    }

    @Test
    fun `«Не сейчас» goes on without asking, and «Не слышно» stops the check and shows where to allow it`() {
        val run = Run(installed = ModelManifest.all.toSet())
        run.onboarding.primary()
        run.onboarding.secondary()
        assertEquals(OnboardingStep.SystemAudio, run.step)
        run.onboarding.secondary()
        assertEquals(OnboardingStep.TestCapture, run.step)
        assertTrue(run.access!!.asked.isEmpty())
        run.onboarding.secondary()
        assertEquals(OnboardingStep.Denied, run.step)
        assertEquals(0, run.probe.running)
        assertFalse(run.finished > 0)
    }

    @Test
    fun `the download's line says how much and about how long`() {
        assertEquals(
            "Загружаю 790 МБ из 2,1 ГБ · около 2 минут",
            downloadWords(OnboardingDownload(790_000_000, 2_100_000_000, 120)),
        )
        assertEquals(
            "Загружаю 790 МБ из 2,1 ГБ · около 21 минуты",
            downloadWords(OnboardingDownload(790_000_000, 2_100_000_000, 1_260)),
        )
        assertEquals("Загружаю 0 МБ из 480 МБ", downloadWords(OnboardingDownload(0, 480_000_000)))
    }
}
