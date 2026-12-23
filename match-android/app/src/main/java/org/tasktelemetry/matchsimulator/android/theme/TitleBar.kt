package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun TitleBar(leading: String, trailing: String?, modifier: Modifier = Modifier) {
    val dimensions = MatchTheme.dimensions
    val rowModifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)
    val arrangement = Arrangement.spacedBy(dimensions.smallSpacing)
    Row(modifier = rowModifier, horizontalArrangement = arrangement) {
        val leadingModifier = Modifier.weight(dimensions.titleLeadingWeight)
        TitleBox(leading, leadingModifier)
        if (trailing != null) {
            val trailingModifier = Modifier.weight(dimensions.titleTrailingWeight)
            TitleBox(trailing, trailingModifier)
        }
    }
}

@Composable
fun InfoBar(text: String, modifier: Modifier = Modifier, bevel: BevelColors? = null) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val barBevel = bevel ?: BevelColors(colors.tileHighlight, colors.tileShade)
    val barModifier = modifier
        .fillMaxWidth()
        .background(colors.tile, MatchTheme.tileShape)
        .retroBevel(barBevel.highlight, barBevel.shade, dimensions.tileBevel)
        .padding(dimensions.spacing)
    Box(modifier = barModifier, contentAlignment = Alignment.CenterStart) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.bodyText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TitleBox(text: String, modifier: Modifier) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val textStyle = retroTextStyle(colors.tileText)
    val boxModifier = modifier
        .heightIn(min = dimensions.titleBarHeight)
        .fillMaxHeight()
        .background(colors.tile, MatchTheme.tileShape)
        .retroBevel(colors.tileHighlight, colors.tileShade, dimensions.tileBevel)
        .padding(horizontal = dimensions.smallSpacing)
    Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
        RetroText(text, style = textStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
