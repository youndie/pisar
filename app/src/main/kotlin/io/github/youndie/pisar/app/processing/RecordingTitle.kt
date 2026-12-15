package io.github.youndie.pisar.app.processing

import io.github.youndie.pisar.app.recording.retitleRecording
import io.github.youndie.pisar.store.MeetingStore
import java.io.File

/**
 * Renames a recording that ended and is being processed, or whose processing failed (B-75). It has no
 * meeting yet: the store imports `meta.json`'s title when processing ends. So the file is written first
 * and the store second: an import that reads the file after the edit takes the new title, and one that
 * read it before has made the meeting the store then renames. The store serialises the two.
 */
fun retitleProcessing(
    store: MeetingStore,
    directory: File,
    title: String,
) {
    if (retitleRecording(directory, title)) store.retitle(directory.name, title)
}
