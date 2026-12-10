package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.MovementLineView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonEvolutionView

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
            review.movementLines().forEach { line -> MovementLine(line, controls) }
            EvolutionSection(state.evolution)
        }
        RetroTile(newSeasonLabel, controls::startNewSeason, fullWidth)
    }
}

@Composable
private fun MovementLine(line: MovementLineView, controls: LeagueControls) {
    val rowModifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { controls.openTeamDetail(line.teamName()) }
    Text(line.text(), modifier = rowModifier, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun CupLine(line: String) {
    if (line.isBlank()) {
        return
    }
    InfoBar(line)
}

@Composable
private fun EvolutionSection(evolution: SeasonEvolutionView?) {
    if (evolution == null) {
        return
    }
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacing) {
        SectionTitle(evolution.title(), MaterialTheme.typography.titleMedium)
        EvolvedLines(evolution)
        RetiredLines(evolution)
        ArrivedLines(evolution)
    }
}

@Composable
private fun EvolvedLines(evolution: SeasonEvolutionView) {
    if (evolution.staying().isEmpty()) {
        return
    }
    SectionTitle(evolution.stayingTitle(), MaterialTheme.typography.titleSmall)
    evolution.staying().forEach { line -> EvolvedPlayer(line) }
}

@Composable
private fun EvolvedPlayer(line: SeasonEvolutionView.EvolvedLine) {
    val summary = stringResource(
        R.string.league_evolution_evolved,
        line.name(),
        line.ageText(),
        line.averageText(),
        line.starsText(),
    )
    Text(summary, style = MaterialTheme.typography.bodyMedium)
    Text(line.causeText(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
}

@Composable
private fun RetiredLines(evolution: SeasonEvolutionView) {
    if (evolution.retired().isEmpty()) {
        return
    }
    SectionTitle(evolution.retiredTitle(), MaterialTheme.typography.titleSmall)
    evolution.retired().forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun ArrivedLines(evolution: SeasonEvolutionView) {
    if (evolution.arrived().isEmpty()) {
        return
    }
    SectionTitle(evolution.arrivedTitle(), MaterialTheme.typography.titleSmall)
    evolution.arrived().forEach { line -> ArrivedPlayer(line) }
}

@Composable
private fun ArrivedPlayer(line: SeasonEvolutionView.ArrivedLine) {
    val summary = stringResource(
        R.string.league_evolution_arrived,
        line.name(),
        line.roleText(),
        line.ageText(),
        line.starsText(),
    )
    val traits = stringResource(R.string.league_evolution_traits, line.growthText(), line.resilienceText())
    Text(summary, style = MaterialTheme.typography.bodyMedium)
    Text(traits, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
}

@Composable
private fun SectionTitle(title: String, style: TextStyle) {
    Text(title, style = style, fontWeight = FontWeight.Bold)
}
