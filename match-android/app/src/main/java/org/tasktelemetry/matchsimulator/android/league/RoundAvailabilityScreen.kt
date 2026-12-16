package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.AvailabilityGroupView

@Composable
fun RoundAvailabilityScreen(state: LeagueScreenState.RoundAvailability, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(view.title(), null)
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            view.groups().forEach { group -> AvailabilityGroup(group) }
            SaleLines(view.saleLines())
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun SaleLines(lines: List<String>) {
    lines.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun AvailabilityGroup(group: AvailabilityGroupView) {
    Text(group.title(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    group.lines().forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
}
