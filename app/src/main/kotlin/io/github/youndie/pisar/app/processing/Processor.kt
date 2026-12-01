package io.github.youndie.pisar.app.processing

import io.github.youndie.pisar.pipeline.Diarizer
import io.github.youndie.pisar.pipeline.ModelException
import io.github.youndie.pisar.pipeline.ModelManifest
import io.github.youndie.pisar.pipeline.ModelPackage
import io.github.youndie.pisar.pipeline.ModelStore
import io.github.youndie.pisar.pipeline.ParakeetRecognizer
import io.github.youndie.pisar.pipeline.PipelineStage
import io.github.youndie.pisar.pipeline.Recognizer
import io.github.youndie.pisar.pipeline.RecordingCompression
import io.github.youndie.pisar.pipeline.SherpaDiarizer
import io.github.youndie.pisar.pipeline.TranscriptionPipeline
import io.github.youndie.pisar.store.MeetingStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Where the recording just made is in its processing; what the panel standing in for `Meeting_Processing` shows. */
sealed interface ProcessingState {
    data object Idle : ProcessingState

    /** The models processing needs are not installed: which, and how much they weigh, for the owner to agree to. */
    data class NeedsModels(
        val recording: File,
        val missing: List<ModelPackage>,
    ) : ProcessingState {
        val bytes: Long get() = missing.sumOf { it.size }
    }

    /** `Settings_ModelDownloading`: one package coming down, [left] more after it. */
    data class Downloading(
        val recording: File,
        val model: ModelPackage,
        val done: Long,
        val total: Long,
        val left: Int,
    ) : ProcessingState

    /** `Meeting_Processing`: a stage of the pipeline and how far it is; [queued] recordings wait behind it. */
    data class Working(
        val recording: File,
        val stage: PipelineStage,
        val fraction: Double,
        val queued: Int,
    ) : ProcessingState

    /** Transcribed, diarized and in the store. */
    data class Done(
        val recording: File,
        val meetingId: String,
        val segments: Int,
        val voices: Int,
    ) : ProcessingState

    data class Failed(
        val recording: File,
        val reason: String,
    ) : ProcessingState
}

/** What processing runs on: the models research §1.2 chose, or fakes in tests. */
interface Engines {
    /** Every package processing needs installed. */
    val required: List<ModelPackage>

    fun recognizer(models: ModelStore): Recognizer

    fun diarizer(models: ModelStore): Diarizer
}

/** Parakeet v3, pyannote segmentation and TitaNet small (research §1.2, consequences 6 and 7; B-06). */
object SherpaEngines : Engines {
    override val required: List<ModelPackage> = ModelManifest.all

    override fun recognizer(models: ModelStore): Recognizer =
        ParakeetRecognizer(models.directory(ModelManifest.parakeetV3))

    override fun diarizer(models: ModelStore): Diarizer =
        SherpaDiarizer(
            models.file(ModelManifest.pyannoteSegmentation, "model.int8.onnx"),
            models.file(
                ModelManifest.speakerEmbedding,
                ModelManifest.speakerEmbedding.files
                    .single()
                    .name,
            ),
        )
}

/** Installs a model package: the store's download, or a fake. */
fun interface Installer {
    fun install(
        model: ModelPackage,
        progress: (done: Long, total: Long) -> Unit,
    )
}

/**
 * Turns each stored recording into a meeting (B-36): the pipeline transcribes and diarizes it, and the
 * store imports it. One recording at a time, on a thread of its own, in the order they were stored. The
 * models are loaded for a recording and released after it, so the 1.9 GB they take is not held while the
 * app waits for the next call. A missing model stops the queue at [ProcessingState.NeedsModels] until the
 * owner agrees to [installModels] — nothing is downloaded unasked (D5).
 */
class Processor(
    private val models: ModelStore,
    private val store: MeetingStore,
    private val engines: Engines = SherpaEngines,
    private val installer: Installer = Installer { model, progress -> models.install(model, progress) },
    private val executor: ExecutorService =
        Executors.newSingleThreadExecutor { Thread(it, "pisar-processing").apply { isDaemon = true } },
) : AutoCloseable {
    private val mutable = MutableStateFlow<ProcessingState>(ProcessingState.Idle)
    val state: StateFlow<ProcessingState> = mutable.asStateFlow()
    private val lock = Any()
    private val queue = ArrayDeque<File>()
    private val waitingFlow = MutableStateFlow<List<File>>(emptyList())

    /** The recordings queued behind the one in [state], in order: what the sidebar lists as waiting. */
    val waiting: StateFlow<List<File>> = waitingFlow.asStateFlow()

    /** Called under [lock] after every change to [queue]. */
    private fun published() {
        waitingFlow.value = queue.toList()
    }

    /** Queues a stored recording. */
    fun process(recording: File) {
        synchronized(lock) {
            queue.addLast(recording)
            published()
        }
        executor.execute(::drain)
    }

    /**
     * Queues every recording under [recordings] that ended (it has `end.json`) and is not in the store yet,
     * oldest first: what an app quit mid-processing, or before it began, leaves behind (live test,
     * 2026-11-14). Returns them.
     */
    fun resume(recordings: File): List<File> {
        val known = store.meetings().map { it.id }.toSet()
        val left =
            recordings
                .listFiles { f -> f.isDirectory && f.resolve("end.json").isFile && f.name !in known }
                .orEmpty()
                .sortedBy { it.name }
        left.forEach(::process)
        return left
    }

    /**
     * Queues, behind whatever is being processed, the compression of every meeting whose recording still
     * holds WAV (B-55): the meetings made before compression existed, or one an app quit left half done.
     */
    fun compressStored() {
        executor.execute {
            store
                .meetings()
                .filter { RecordingCompression.pending(it.directory) }
                .forEach { compress(it.directory, it.id) }
        }
    }

    /**
     * [recording]'s channels to Ogg Opus, the store following each before its WAV goes. A failure keeps the
     * WAV, which plays as before: compression saves space and nothing else depends on it.
     */
    private fun compress(
        recording: File,
        meetingId: String,
    ) {
        try {
            RecordingCompression.compress(
                recording,
            ) { channel, file -> store.replaceAudio(meetingId, channel.key, file) }
        } catch (e: IOException) {
            System.err.println("pisar: $recording stays WAV: ${e.message}")
        } catch (e: RuntimeException) {
            System.err.println("pisar: $recording stays WAV: ${e.message}")
        }
    }

    /** The owner agreed to the download: install what is missing, then go on with the queue. */
    fun installModels() {
        executor.execute(::installThenDrain)
    }

    /** After a failure: the recording that failed goes first again. */
    fun retry() {
        val failed = mutable.value as? ProcessingState.Failed ?: return
        synchronized(lock) {
            if (queue.firstOrNull() != failed.recording) queue.addFirst(failed.recording)
            published()
        }
        executor.execute(::drain)
    }

    override fun close() {
        executor.shutdownNow()
    }

    private fun drain() {
        while (true) {
            val next = synchronized(lock) { queue.firstOrNull() } ?: return
            val missing = engines.required.filterNot(models::isInstalled)
            if (missing.isNotEmpty()) {
                mutable.value = ProcessingState.NeedsModels(next, missing)
                return
            }
            synchronized(lock) {
                queue.removeFirst()
                published()
            }
            run(next)
        }
    }

    private fun run(recording: File) {
        val waiting = { synchronized(lock) { queue.size } }
        try {
            mutable.value = ProcessingState.Working(recording, PipelineStage.Transcription, 0.0, waiting())
            val transcript =
                engines.recognizer(models).use { recognizer ->
                    engines.diarizer(models).use { diarizer ->
                        TranscriptionPipeline(recognizer, diarizer).transcribe(recording) { stage, fraction ->
                            mutable.value = ProcessingState.Working(recording, stage, fraction, waiting())
                        }
                    }
                }
            // The store matches the meeting's voices against the profiles as it imports it (B-19): that is
            // the third stage, and the panel says so while it runs (B-56).
            mutable.value = ProcessingState.Working(recording, PipelineStage.VoiceMatching, 0.0, waiting())
            val id = store.import(recording)
            mutable.value = ProcessingState.Done(recording, id, transcript.segments.size, transcript.voices.size)
            compress(recording, id)
        } catch (e: IOException) {
            mutable.value = ProcessingState.Failed(recording, e.message ?: e.javaClass.simpleName)
        } catch (e: RuntimeException) {
            // A broken recording, a store that refuses it: the panel says so and the queue goes on.
            mutable.value = ProcessingState.Failed(recording, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun installThenDrain() {
        val needs = mutable.value as? ProcessingState.NeedsModels ?: return
        needs.missing.forEachIndexed { i, model ->
            try {
                installer.install(model) { done, total ->
                    mutable.value =
                        ProcessingState.Downloading(needs.recording, model, done, total, needs.missing.size - i - 1)
                }
            } catch (e: ModelException) {
                mutable.value = ProcessingState.Failed(needs.recording, "${model.name}: ${e.message}")
                return
            } catch (e: IOException) {
                mutable.value = ProcessingState.Failed(needs.recording, "${model.name}: ${e.message}")
                return
            }
        }
        drain()
    }
}
