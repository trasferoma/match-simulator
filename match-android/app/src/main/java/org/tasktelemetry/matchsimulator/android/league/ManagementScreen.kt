package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.ManagementView

@Composable
fun ManagementScreen(state: LeagueScreenState.Management, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(view.title(), null)
        InfoBar(view.bandLine())
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            ApprovalValue(view)
            ObjectiveLines(view)
            ChangesSection(view.lastClosingTitle(), view.lastClosingLines())
            ChangesSection(view.recentTitle(), view.recentLines())
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ApprovalValue(view: ManagementView) {
    val valueModifier = Modifier.semantics(mergeDescendants = true) { contentDescription = view.valueLine() }
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(modifier = valueModifier, verticalArrangement = spacing) {
        Text(view.valueLine(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        ApprovalBar(view.valuePoints(), view.maxPoints())
    }
}

@Composable
private fun ObjectiveLines(view: ManagementView) {
    ObjectiveLine(view.objectiveLine())
    ObjectiveLine(view.objectiveStatusLine())
    ObjectiveLine(view.cupObjectiveLine())
    ObjectiveLine(view.cupStatusLine())
}

@Composable
private fun ObjectiveLine(text: String) {
    if (text.isBlank()) {
        return
    }
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ApprovalBar(valuePoints: Int, maxPoints: Int) {
    val colors = MatchTheme.colors
    val trackModifier = Modifier
        .fillMaxWidth()
        .height(MatchTheme.dimensions.skillBarHeight)
        .background(colors.tileShade)
    val fraction = fillFractionOf(valuePoints, maxPoints)
    val fillModifier = Modifier
        .fillMaxWidth(fraction)
        .fillMaxHeight()
        .background(colors.tileText)
    Box(modifier = trackModifier) {
        Box(modifier = fillModifier)
    }
}

private fun fillFractionOf(valuePoints: Int, maxPoints: Int): Float {
    if (maxPoints <= 0) {
        return 0f
    }
    return (valuePoints.toFloat() / maxPoints).coerceIn(0f, 1f)
}

@Composable
private fun ChangesSection(title: String, lines: List<String>) {
    if (title.isBlank()) {
        return
    }
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    lines.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
}
