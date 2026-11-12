package io.github.youndie.pisar.pipeline

/**
 * Voice activity detection, transcription, diarization and voice matching (research §1.2). Empty
 * until RQ3 and RQ4 settle the models; the stages are the three the design's `Meeting_Processing`
 * shows, in the order they run.
 */
public enum class PipelineStage {
    Transcription,
    Diarization,
    VoiceMatching,
}
