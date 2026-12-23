package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.TrackedOutcome
import org.tasktelemetry.matchsimulator.league.presentation.TrackedTeamLineView

@Composable
fun TrackedTeamsScreen(state: LeagueScreenState.TrackedTeamsSheet, controls: LeagueControls) {
    val view = state.view
    val continueLabel = stringResource(R.string.league_continue)
    val lines = view.lines()
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(view.title(), null)
        RetroBoard(modifier = boardModifier) {
            val scrollModifier = Modifier.verticalScroll(rememberScrollState())
            Column(modifier = scrollModifier) {
                lines.forEachIndexed { index, line ->
                    if (index > 0) {
                        HorizontalDivider(color = MatchTheme.colors.mutedText)
                    }
                    TrackedTeamBlock(line)
                }
            }
        }
        RetroTile(continueLabel, controls::continueAfterTrackedTeams, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TrackedTeamBlock(line: TrackedTeamLineView) {
    val colors = MatchTheme.colors
    val bodyStyle = MaterialTheme.typography.bodyMedium
    val blockModifier = Modifier.fillMaxWidth().padding(vertical = MatchTheme.dimensions.smallSpacing)
    val outcomeColor = outcomeColorOf(line.outcome())
    Column(modifier = blockModifier, verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                line.teamName(),
                style = bodyStyle,
                fontWeight = FontWeight.Bold,
                color = colors.tileText,
                modifier = Modifier.weight(1f),
            )
            Text(line.outcomeLabel(), style = bodyStyle, fontWeight = FontWeight.Bold, color = outcomeColor)
        }
        Text(line.score(), style = bodyStyle, color = colors.boardText)
        Text(line.standing(), style = bodyStyle, color = colors.mutedText)
    }
}

@Composable
private fun outcomeColorOf(outcome: TrackedOutcome): Color {
    val colors = MatchTheme.colors
    return when (outcome) {
        TrackedOutcome.WON -> colors.positiveText
        TrackedOutcome.LOST -> colors.errorText
        TrackedOutcome.DRAWN -> colors.mutedText
    }
}
