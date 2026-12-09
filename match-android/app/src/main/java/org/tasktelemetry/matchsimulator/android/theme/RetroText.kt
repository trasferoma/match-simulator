package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

private val LEGIBLE_DIGIT_STYLE = SpanStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold)

private val DIGIT_RUN = Regex("[0-9]+")

@Composable
fun RetroText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val annotatedText = withLegibleDigits(text)
    Text(annotatedText, modifier, style = style, textAlign = textAlign, maxLines = maxLines, overflow = overflow)
}

internal fun digitRanges(text: String): List<IntRange> =
    DIGIT_RUN.findAll(text)
        .map { it.range }
        .toList()

internal fun withLegibleDigits(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    digitRanges(text).forEach { addStyle(LEGIBLE_DIGIT_STYLE, it.first, it.last + 1) }
}
