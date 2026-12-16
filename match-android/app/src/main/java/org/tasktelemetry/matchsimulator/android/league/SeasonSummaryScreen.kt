package org.tasktelemetry.matchsimulator.android.league

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.MovementLineView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonEvolutionView
import org.tasktelemetry.matchsimulator.league.presentation.StarsTrend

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
        LeadersBoard(review.leadersTitle(), review.leadersLines())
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
private fun LeadersBoard(title: String, lines: List<String>) {
    if (lines.isEmpty()) {
        return
    }
    RetroBoard(modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MatchTheme.colors.boardText,
        )
        lines.forEach { line ->
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MatchTheme.colors.boardText,
                modifier = Modifier.padding(vertical = MatchTheme.dimensions.smallSpacing),
            )
        }
    }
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
        ReleasedLines(evolution)
        SoldLines(evolution)
        ArrivedLines(evolution)
    }
}

@Composable
private fun EvolvedLines(evolution: SeasonEvolutionView) {
    evolution.stayingGroups().forEach { group -> EvolvedGroup(group, evolution.maxStars()) }
    UnchangedSummary(evolution.unchangedSummary())
}

@Composable
private fun EvolvedGroup(group: SeasonEvolutionView.EvolvedGroup, maxStars: Int) {
    SectionTitle(group.title(), MaterialTheme.typography.titleSmall)
    group.lines().forEach { line -> EvolvedPlayer(line, maxStars) }
}

@Composable
private fun EvolvedPlayer(line: SeasonEvolutionView.EvolvedLine, maxStars: Int) {
    when (line.starsTrend()) {
        StarsTrend.GAINED ->
            StarsChangedPlayer(line, maxStars, R.string.league_evolution_stars_gained, MatchTheme.colors.positiveText)
        StarsTrend.LOST ->
            StarsChangedPlayer(line, maxStars, R.string.league_evolution_stars_lost, MatchTheme.colors.errorText)
        StarsTrend.STEADY -> SteadyPlayer(line)
    }
}

@Composable
private fun StarsChangedPlayer(
    line: SeasonEvolutionView.EvolvedLine,
    maxStars: Int,
    @StringRes summaryRes: Int,
    color: Color,
) {
    val starsBefore = starsOf(line.starsBefore(), maxStars)
    val starsAfter = starsOf(line.starsAfter(), maxStars)
    val summary = stringResource(summaryRes, line.name(), starsBefore, starsAfter)
    val detail = stringResource(R.string.league_evolution_detail, line.ageText(), line.averageText())
    Text(summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    Text(detail, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
    Text(line.causeText(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
}

@Composable
private fun SteadyPlayer(line: SeasonEvolutionView.EvolvedLine) {
    val summary = stringResource(R.string.league_evolution_evolved, line.name(), line.ageText(), line.averageText())
    Text(summary, style = MaterialTheme.typography.bodyMedium)
    Text(line.causeText(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
}

@Composable
private fun UnchangedSummary(summary: String) {
    if (summary.isBlank()) {
        return
    }
    Text(summary, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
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
private fun ReleasedLines(evolution: SeasonEvolutionView) {
    if (evolution.released().isEmpty()) {
        return
    }
    SectionTitle(evolution.releasedTitle(), MaterialTheme.typography.titleSmall)
    evolution.released().forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun SoldLines(evolution: SeasonEvolutionView) {
    if (evolution.sold().isEmpty()) {
        return
    }
    SectionTitle(evolution.soldTitle(), MaterialTheme.typography.titleSmall)
    evolution.sold().forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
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
