package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun RetroBoard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val innerPadding = dimensions.tileBevel + dimensions.smallSpacing
    val boardModifier = modifier
        .background(colors.board, MatchTheme.tileShape)
        .retroBevel(colors.tileShade, colors.tileShade, dimensions.tileBevel)
        .padding(innerPadding)
    Column(modifier = boardModifier, content = content)
}
