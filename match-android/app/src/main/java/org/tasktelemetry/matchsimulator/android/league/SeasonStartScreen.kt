package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.SeasonStartView

private const val LABEL_WEIGHT = 2f
private const val AMOUNT_WEIGHT = 1f

@Composable
fun SeasonStartScreen(state: LeagueScreenState.SeasonStartSheet, controls: LeagueControls) {
    val view = state.view
    val continueLabel = stringResource(R.string.league_continue)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    val fullWidth = Modifier.fillMaxWidth()
    ScreenColumn {
        val scrollModifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        TitleBar(view.title(), null)
        Column(modifier = scrollModifier, verticalArrangement = spacing) {
            AcademySection(view)
            MoneySection(view)
            ExpectationsSection(view)
        }
        RetroTile(continueLabel, controls::continueAfterSeasonStart, fullWidth)
    }
}

@Composable
private fun AcademySection(view: SeasonStartView) {
    SectionTitle(view.academyTitle())
    Text(view.academySummary(), style = MaterialTheme.typography.bodyMedium)
    view.academyLines().forEach { line -> AcademyPlayer(line) }
}

@Composable
private fun AcademyPlayer(line: SeasonStartView.AcademyLine) {
    val player = line.player()
    val summary = stringResource(
        R.string.league_evolution_arrived,
        player.name(),
        player.roleText(),
        player.ageText(),
        player.starsText(),
    )
    val traits = stringResource(R.string.league_evolution_traits, player.growthText(), player.resilienceText())
    Text(summary, style = MaterialTheme.typography.bodyMedium)
    Text(traits, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
    Text(line.contractText(), style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
}

@Composable
private fun MoneySection(view: SeasonStartView) {
    val block = view.money().orElse(null) ?: return
    val fullWidth = Modifier.fillMaxWidth()
    SectionTitle(block.title())
    RetroBoard(modifier = fullWidth) {
        if (block.hasClubSizeLine()) {
            ClubSizeAnnouncement(block.clubSizeLine())
        }
        BoardText(block.previousBalanceLine(), FontWeight.Normal)
        block.lines().forEach { line -> MoneyRow(line) }
        BoardText(block.startingBalanceLine(), FontWeight.Bold)
    }
}

@Composable
private fun ClubSizeAnnouncement(text: String) {
    val colors = MatchTheme.colors
    val padding = MatchTheme.dimensions.smallSpacing
    val announcementModifier = Modifier.fillMaxWidth().background(colors.userRowBackground).padding(padding)
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = colors.userRowText,
        modifier = announcementModifier,
    )
}

@Composable
private fun MoneyRow(line: SeasonStartView.MoneyLine) {
    val style = MaterialTheme.typography.bodyMedium
    val weight = if (line.highlighted()) FontWeight.Bold else FontWeight.Normal
    val color = MatchTheme.colors.boardText
    val fullWidth = Modifier.fillMaxWidth()
    Row(modifier = fullWidth) {
        val labelModifier = Modifier.weight(LABEL_WEIGHT)
        val amountModifier = Modifier.weight(AMOUNT_WEIGHT)
        Text(line.label(), style = style, fontWeight = weight, color = color, modifier = labelModifier)
        Text(
            line.amount(),
            style = style,
            fontWeight = weight,
            color = color,
            textAlign = TextAlign.End,
            modifier = amountModifier,
        )
        Text(
            line.balanceAfter(),
            style = style,
            fontWeight = weight,
            color = color,
            textAlign = TextAlign.End,
            modifier = amountModifier,
        )
    }
}

@Composable
private fun BoardText(text: String, weight: FontWeight) {
    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = weight, color = MatchTheme.colors.boardText)
}

@Composable
private fun ExpectationsSection(view: SeasonStartView) {
    SectionTitle(view.expectationsTitle())
    ExpectationLine(view.objectiveLine())
    ExpectationLine(view.objectiveStatusLine())
    ExpectationLine(view.cupObjectiveLine())
}

@Composable
private fun ExpectationLine(text: String) {
    if (text.isBlank()) {
        return
    }
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}
