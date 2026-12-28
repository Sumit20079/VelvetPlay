package com.music.velvet.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * The name on a box whose width is not up to it. On a narrow phone, or in wide
 * letters, it gets smaller before a word is broken in two or the end is cut off.
 */
@Composable
internal fun FitText(text: String, modifier: Modifier = Modifier, color: Color = Color.White, style: TextStyle, maxLines: Int = 1, textAlign: TextAlign? = null) {
    var scale by remember(text, style) { mutableStateOf(1f) }
    Text(
        text, modifier, color, style.fontSize * scale, textAlign = textAlign, style = style,
        maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (scale > .55f && (it.hasVisualOverflow || it.breaksAWord())) scale -= .06f },
    )
}

private fun TextLayoutResult.breaksAWord(): Boolean {
    val text = layoutInput.text.text
    return (0 until lineCount - 1).any { line ->
        val end = getLineEnd(line)
        end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
    }
}
