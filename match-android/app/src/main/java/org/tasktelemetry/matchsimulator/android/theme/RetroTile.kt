package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

private const val TILE_MAX_LINES = 2

data class BevelColors(val highlight: Color, val shade: Color)

@Composable
fun cupBevel(): BevelColors {
    val colors = MatchTheme.colors
    return BevelColors(colors.cupTileHighlight, colors.cupTileShade)
}

@Composable
fun RetroTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    bevel: BevelColors? = null,
) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val background = if (enabled) colors.tile else colors.tileDisabled
    val textColor = if (enabled) colors.tileText else colors.tileDisabledText
    val normalBevel = BevelColors(colors.tileHighlight, colors.tileShade)
    val enabledBevel = bevel ?: normalBevel
    val bevelHighlight = if (enabled) enabledBevel.highlight else colors.tileDisabled
    val bevelShade = if (enabled) enabledBevel.shade else colors.tileDisabled
    val textStyle = retroTextStyle(textColor)
    val tileModifier = modifier
        .heightIn(min = dimensions.tileMinHeight)
        .background(background, MatchTheme.tileShape)
        .retroBevel(bevelHighlight, bevelShade, dimensions.tileBevel)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(dimensions.spacing)
    Box(modifier = tileModifier, contentAlignment = Alignment.Center) {
        RetroText(
            label,
            style = textStyle,
            textAlign = TextAlign.Center,
            maxLines = TILE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TileRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val rowModifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    Row(modifier = rowModifier, horizontalArrangement = arrangement, content = content)
}

fun RowScope.tileCell(): Modifier = Modifier.weight(1f).fillMaxHeight()

@Composable
internal fun retroTextStyle(color: Color): TextStyle {
    val dimensions = MatchTheme.dimensions
    val shadowOffsetPx = with(LocalDensity.current) { dimensions.tileTextShadowOffset.toPx() }
    val shadowOffset = Offset(shadowOffsetPx, shadowOffsetPx)
    val shadow = Shadow(MatchTheme.colors.tileTextShadow, shadowOffset, blurRadius = 0f)
    val base = MaterialTheme.typography.headlineSmall
    return base.copy(color = color, fontSize = dimensions.tileTextSize, shadow = shadow)
}

internal fun Modifier.retroBevel(highlight: Color, shade: Color, width: Dp): Modifier = drawBehind {
    val thickness = width.toPx()
    drawBevel(highlight, shade, thickness)
}

private fun DrawScope.drawBevel(highlight: Color, shade: Color, thickness: Float) {
    val horizontalEdge = Size(size.width, thickness)
    val verticalEdge = Size(thickness, size.height)
    val bottomEdgeStart = Offset(0f, size.height - thickness)
    val rightEdgeStart = Offset(size.width - thickness, 0f)
    drawRect(highlight, size = horizontalEdge)
    drawRect(highlight, size = verticalEdge)
    drawRect(shade, topLeft = bottomEdgeStart, size = horizontalEdge)
    drawRect(shade, topLeft = rightEdgeStart, size = verticalEdge)
}
