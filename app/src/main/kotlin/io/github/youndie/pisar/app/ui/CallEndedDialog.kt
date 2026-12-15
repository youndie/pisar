package io.github.youndie.pisar.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.youndie.toon.component.ToonDialog

/**
 * «Созвон закончен?» over the window (B-76): every other application that held a microphone during the
 * recording has let go of it. «Остановить» stops the recording, «Отмена» keeps it; without an answer it
 * goes on.
 */
@Composable
fun CallEndedDialog(
    onStop: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToonDialog(
        "Созвон закончен?",
        confirm = "Остановить",
        cancel = "Отмена",
        modifier = modifier.testTag("Recording_CallEnded"),
        body = "Приложение созвона больше не держит микрофон. Остановить запись?",
        destructive = false,
        onConfirm = onStop,
        onCancel = onKeep,
    )
}
