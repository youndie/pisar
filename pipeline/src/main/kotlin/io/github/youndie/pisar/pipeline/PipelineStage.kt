package io.github.youndie.pisar.pipeline

/**
 * The three stages the design's `Meeting_Processing` shows, in the order they run (research §1.2). The
 * pipeline reports the first two; [VoiceMatching] is the store's, as it imports the meeting, and the app's
 * processor reports it (B-56).
 */
public enum class PipelineStage {
    Transcription,
    Diarization,
    VoiceMatching,
}
