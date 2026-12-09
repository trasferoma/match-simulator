package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar

@Composable
fun SeasonSummaryScreen(state: LeagueScreenState.SeasonSummary, controls: LeagueControls) {
    val review = state.review
    val newSeasonLabel = stringResource(R.string.league_new_season)
    val fullWidth = Modifier.fillMaxWidth()
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(review.title(), review.positionLine())
        InfoBar(review.movementLine())
        CupLine(review.cupLine())
        Column(modifier = scrollModifier) {
            review.movementLines().forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
        }
        RetroTile(newSeasonLabel, controls::startNewSeason, fullWidth)
    }
}

@Composable
private fun CupLine(line: String) {
    if (line.isBlank()) {
        return
    }
    InfoBar(line)
}
