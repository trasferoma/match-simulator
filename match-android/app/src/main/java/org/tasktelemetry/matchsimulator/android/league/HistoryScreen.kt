package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.SeasonHistoryLineView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonHistoryView

@Composable
fun HistoryScreen(state: LeagueScreenState.History, controls: LeagueControls) {
    val view = state.view
    val doneLabel = stringResource(R.string.league_done)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(view.title(), null)
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            HistoryContent(view)
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun HistoryContent(view: SeasonHistoryView) {
    if (view.lines().isEmpty()) {
        Text(view.emptyText(), style = MaterialTheme.typography.bodyMedium)
        return
    }
    view.lines().forEach { line -> HistoryEntry(line) }
}

@Composable
private fun HistoryEntry(line: SeasonHistoryLineView) {
    val details = listOf(line.cupLine(), line.scorersLine(), line.goalkeepersLine()).filter { it.isNotBlank() }
    Column {
        InfoBar(line.seasonLine())
        if (details.isNotEmpty()) {
            HistoryDetails(details)
        }
    }
}

@Composable
private fun HistoryDetails(details: List<String>) {
    RetroBoard(modifier = Modifier.fillMaxWidth()) {
        details.forEach { detail ->
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MatchTheme.colors.boardText,
                modifier = Modifier.padding(vertical = MatchTheme.dimensions.smallSpacing),
            )
        }
    }
}
