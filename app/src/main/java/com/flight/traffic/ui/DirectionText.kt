package com.flight.traffic.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

private const val ARROW_SCALE = 1.35f
private const val ARROW_RAISE = 0.08f

private val arrowStyle = SpanStyle(
    fontSize = ARROW_SCALE.em,
    baselineShift = BaselineShift(ARROW_RAISE),
)

/** Renders direction arrows larger and closer to the text midline. */
internal fun directionAnnotated(text: String): AnnotatedString {
    if ('→' !in text && '↔' !in text) return AnnotatedString(text)
    return buildAnnotatedString {
        var chunk = 0
        for (index in text.indices) {
            val char = text[index]
            if (char != '→' && char != '↔') continue
            if (index > chunk) append(text.substring(chunk, index))
            withStyle(arrowStyle) { append(char) }
            chunk = index + 1
        }
        if (chunk < text.length) append(text.substring(chunk))
    }
}

@Composable
internal fun DirectionText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = remember(text) { directionAnnotated(text) },
        modifier = modifier,
        style = style,
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
    )
}
