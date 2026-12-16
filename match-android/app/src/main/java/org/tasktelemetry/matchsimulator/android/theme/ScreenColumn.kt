package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    val dimensions = MatchTheme.dimensions
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(dimensions.screenPadding),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacing),
        content = content,
    )
}

@Composable
fun ScrollableScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    val dimensions = MatchTheme.dimensions
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(scrollState).padding(dimensions.screenPadding),
        verticalArrangement = Arrangement.spacedBy(dimensions.spacing),
        content = content,
    )
}
