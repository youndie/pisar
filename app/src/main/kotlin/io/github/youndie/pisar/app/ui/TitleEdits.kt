package io.github.youndie.pisar.app.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.runtime.State
import androidx.compose.ui.text.AnnotatedString

/** Every edit handed on in the edit itself, before anything recomposes. */
internal class ReportEdits(
    private val onEdit: State<(String) -> Unit>,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val next = asCharSequence().toString()
        if (next != originalText.toString()) onEdit.value(next)
    }
}

/**
 * The title's Cyrillic in the kit's backing face (B-39) while the field holds exactly [backed]'s
 * text; any other text is drawn as it is typed.
 */
internal class BackedTitle(
    private val backed: State<AnnotatedString>,
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val title = backed.value
        if (asCharSequence().toString() == title.text) {
            title.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
        }
    }
}
