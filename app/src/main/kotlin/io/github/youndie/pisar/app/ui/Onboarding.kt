package io.github.youndie.pisar.app.ui

import io.github.youndie.pisar.app.companion.ControlMessage.Grants
import io.github.youndie.pisar.app.processing.Installer
import io.github.youndie.pisar.app.recording.CaptureProbe
import io.github.youndie.pisar.app.recording.SystemAccess
import io.github.youndie.pisar.app.recording.meterFraction
import io.github.youndie.pisar.pipeline.ModelPackage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * The first run's steps (B-49), behind [OnboardingScreen]'s two buttons.
 *
 * - **Welcome** goes on to the first step still needed.
 * - **Microphone** and **SystemAudio** ask the system through [access]; each is skipped when it is already
 *   granted, and both when [access] is null (Windows asks for neither). The microphone goes on whatever the
 *   answer; the system's audio refused or not granted goes to **Denied**.
 * - **Denied** opens the system's settings, or checks again and goes on once it is granted.
 * - **ModelDownload** downloads only when the owner presses «Загрузить» (D5); it is skipped when the
 *   models are in.
 * - **TestCapture** runs [probe] while it is shown; «Всё работает» ends the first run through [finished],
 *   and «Не слышно» goes to **Denied** where the permission can be at fault.
 *
 * Every call to the system or the companion runs on [executor], never on the UI's thread.
 */
class Onboarding(
    private val access: SystemAccess?,
    private val models: List<ModelPackage>,
    private val modelLines: List<OnboardingModel>,
    private val isInstalled: (ModelPackage) -> Boolean,
    private val installer: Installer,
    private val probe: CaptureProbe,
    private val openSystemSettings: () -> Unit,
    private val finished: () -> Unit,
    private val nanoTime: () -> Long = System::nanoTime,
    private val executor: Executor =
        Executors.newSingleThreadExecutor { Thread(it, "pisar-onboarding").apply { isDaemon = true } },
) : OnboardingActions,
    AutoCloseable {
    private val mutable =
        MutableStateFlow(OnboardingState(models = modelLines))
    val state: StateFlow<OnboardingState> = mutable.asStateFlow()

    @Volatile private var grants: Grants? = null

    @Volatile private var running: AutoCloseable? = null

    override fun primary() {
        when (mutable.value.step) {
            OnboardingStep.Welcome -> {
                background { grants = access?.status() }.then { advance(OnboardingStep.Welcome) }
            }

            OnboardingStep.Microphone -> {
                ask(SystemAccess.MICROPHONE) { advance(OnboardingStep.Microphone) }
            }

            OnboardingStep.SystemAudio -> {
                ask(SystemAccess.SYSTEM_AUDIO) { audioAnswered() }
            }

            OnboardingStep.ModelDownload -> {
                if (mutable.value.modelsReady) {
                    advance(
                        OnboardingStep.ModelDownload,
                    )
                } else {
                    download()
                }
            }

            OnboardingStep.TestCapture -> {
                finish()
            }

            OnboardingStep.Denied -> {
                openSystemSettings()
            }
        }
    }

    override fun secondary() {
        when (mutable.value.step) {
            OnboardingStep.Microphone, OnboardingStep.SystemAudio -> advance(mutable.value.step)
            OnboardingStep.TestCapture -> if (access != null) show(OnboardingStep.Denied)
            OnboardingStep.Denied -> background { grants = access?.status() }.then { audioAnswered() }
            else -> Unit
        }
    }

    /** The probe stops, if it runs; the executor is the caller's to shut down when it gave one. */
    override fun close() {
        stopProbe()
    }

    private fun audioAnswered() {
        if (grants?.systemAudio == Grants.GRANTED) advance(OnboardingStep.SystemAudio) else show(OnboardingStep.Denied)
    }

    private fun ask(
        permission: String,
        then: () -> Unit,
    ) {
        val system = access ?: return then()
        mutable.update { it.copy(asking = true) }
        background { grants = system.request(permission) ?: grants }.then {
            mutable.update { it.copy(asking = false) }
            then()
        }
    }

    /** The step after [from] that is still needed. */
    private fun advance(from: OnboardingStep) {
        val order =
            listOf(
                OnboardingStep.Microphone,
                OnboardingStep.SystemAudio,
                OnboardingStep.ModelDownload,
                OnboardingStep.TestCapture,
            )
        val after = if (from == OnboardingStep.Denied) OnboardingStep.SystemAudio else from
        val next = order.dropWhile { it.ordinal <= after.ordinal }.firstOrNull { needed(it) }
        if (next == null) finish() else show(next)
    }

    private fun needed(step: OnboardingStep): Boolean =
        when (step) {
            OnboardingStep.Microphone -> access != null && grants?.microphone != Grants.GRANTED
            OnboardingStep.SystemAudio -> access != null && grants?.systemAudio != Grants.GRANTED
            OnboardingStep.ModelDownload -> !models.all(isInstalled)
            else -> true
        }

    private fun show(step: OnboardingStep) {
        if (step != OnboardingStep.TestCapture) stopProbe()
        mutable.update { it.copy(step = step, asking = false) }
        if (step == OnboardingStep.TestCapture) startProbe()
    }

    private fun download() {
        val missing = models.filterNot(isInstalled)
        val total = missing.sumOf { it.size }
        val started = nanoTime()
        mutable.update { it.copy(download = OnboardingDownload(0, total), downloadFailed = null) }
        background {
            var before = 0L
            for (model in missing) {
                installer.install(model) { done, _ ->
                    val got = before + done
                    val seconds = (nanoTime() - started) / 1e9
                    val left = if (got > 0 && seconds >= 1) ((total - got) * seconds / got).toLong() else null
                    mutable.update { it.copy(download = OnboardingDownload(got, total, left)) }
                }
                before += model.size
            }
        }.then(
            failed = { e -> mutable.update { it.copy(download = null, downloadFailed = e.message ?: "$e") } },
        ) {
            mutable.update { it.copy(download = OnboardingDownload(total, total, 0), modelsReady = true) }
        }
    }

    private fun startProbe() {
        executor.execute {
            if (mutable.value.step != OnboardingStep.TestCapture || running != null) return@execute
            running =
                runCatching {
                    probe.start(
                        onNames = {
                            microphone,
                            source,
                            ->
                            mutable.update { it.copy(microphone = microphone, callSource = source) }
                        },
                    ) { levels ->
                        mutable.update {
                            it.copy(
                                microphoneLevel = levels.microphone?.let(::meterFraction) ?: it.microphoneLevel,
                                callLevel = levels.call?.let(::meterFraction) ?: it.callLevel,
                            )
                        }
                    }
                }.onFailure { System.err.println("pisar: the sound check did not start: ${it.message}") }.getOrNull()
        }
    }

    private fun stopProbe() {
        val probe = running ?: return
        running = null
        executor.execute {
            runCatching { probe.close() }.onFailure {
                System.err.println(
                    "pisar: the sound check did not stop: ${it.message}",
                )
            }
        }
        mutable.update { it.copy(microphoneLevel = 0f, callLevel = 0f) }
    }

    private fun finish() {
        stopProbe()
        executor.execute(finished)
    }

    /** Work for [executor], and what runs after it there. */
    private fun background(work: () -> Unit) = Pending(work)

    private inner class Pending(
        private val work: () -> Unit,
    ) {
        fun then(
            failed: (Throwable) -> Unit = { e ->
                System.err.println("pisar: onboarding: ${e.message}")
                mutable.update { it.copy(asking = false) }
            },
            done: () -> Unit,
        ) {
            executor.execute {
                val outcome = runCatching(work)
                outcome.exceptionOrNull()?.let(failed) ?: done()
            }
        }
    }
}
