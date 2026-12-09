package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.InstantResultView

@Composable
fun InstantResultScreen(state: LeagueScreenState.InstantResult, controls: LeagueControls) {
    val view = state.result
    val ratingsLabel = stringResource(R.string.result_ratings)
    val backLabel = stringResource(R.string.league_back_to_league)
    val fullWidth = Modifier.fillMaxWidth()
    val sectionSpacing = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(view.title(), null)
        InstantScore(view)
        Column(modifier = scrollModifier, verticalArrangement = sectionSpacing) {
            InstantSection(view.goalsTitle(), view.goals())
            InstantSection(view.incidentsTitle(), view.incidents())
        }
        RetroTile(ratingsLabel, controls::showRatings, fullWidth)
        RetroTile(backLabel, controls::leaveInstantResult, fullWidth)
    }
}

@Composable
private fun InstantScore(view: InstantResultView) {
    val scoreText = view.scoreText()
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.spacing)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = spacing,
    ) {
        InstantTeamNames(view)
        RetroText(scoreText, style = MaterialTheme.typography.displayMedium)
        InstantLine(view.fieldScoreLine())
        InstantLine(view.shootoutLine())
        InstantLine(view.qualificationLine())
    }
}

@Composable
private fun InstantTeamNames(view: InstantResultView) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(view.homeName(), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            view.awayName(),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun InstantLine(line: String) {
    if (line.isBlank()) {
        return
    }
    InfoBar(line)
}

@Composable
private fun InstantSection(title: String, lines: List<String>) {
    if (lines.isEmpty()) {
        return
    }
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(verticalArrangement = spacing) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        lines.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
    }
}
