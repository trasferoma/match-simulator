package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun RetroTab(
    label: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val isLit = isSelected && enabled
    val background = if (!enabled) colors.tileDisabled else if (isLit) colors.tile else colors.dimTile
    val textColor = if (!enabled) colors.tileDisabledText else if (isLit) colors.tileText else colors.dimTileText
    val bevelHighlight = if (isLit) colors.tileHighlight else background
    val bevelShade = if (isLit) colors.tileShade else background
    val textStyle = retroTextStyle(textColor)
    val tabModifier = modifier
        .background(background, MatchTheme.tileShape)
        .retroBevel(bevelHighlight, bevelShade, dimensions.tileBevel)
        .selectable(selected = isSelected, enabled = enabled, role = Role.Tab, onClick = onSelect)
        .padding(horizontal = dimensions.spacing, vertical = dimensions.smallSpacing)
    Box(modifier = tabModifier, contentAlignment = Alignment.Center) {
        RetroText(label, style = textStyle, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
