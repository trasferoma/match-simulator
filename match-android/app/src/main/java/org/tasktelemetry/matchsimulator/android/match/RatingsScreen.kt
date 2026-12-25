package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.summary.MatchRatings
import org.tasktelemetry.matchsimulator.summary.report.MatchRatingsPresenter
import org.tasktelemetry.matchsimulator.summary.report.MatchRatingsView

private const val HOME_TAB = 0
private const val TEAM_BEST_ALPHA = 0.65f

@Composable
fun RatingsScreen(
    ratings: MatchRatings,
    homeName: String,
    awayName: String,
    onBack: () -> Unit,
    indicativeNotice: Boolean = false,
) {
    RatingsContent(ratings, homeName, awayName, null, onBack, indicativeNotice)
}

@Composable
fun RatingsScreen(
    ratings: MatchRatings,
    homeName: String,
    awayName: String,
    links: RatingsDetailLinks,
    onBack: () -> Unit,
) {
    RatingsContent(ratings, homeName, awayName, links, onBack)
}

@Composable
private fun RatingsContent(
    ratings: MatchRatings,
    homeName: String,
    awayName: String,
    links: RatingsDetailLinks?,
    onBack: () -> Unit,
    indicativeNotice: Boolean = false,
) {
    val title = stringResource(R.string.ratings_title)
    val backLabel = stringResource(R.string.ratings_back)
    val view = remember(ratings, homeName, awayName) { ratingsViewOf(ratings, homeName, awayName) }
    ScreenColumn {
        TitleBar(title, null)
        if (indicativeNotice) {
            IndicativeNotice()
        }
        RatingsBoard(view, links, Modifier.weight(1f))
        RetroTile(backLabel, onBack, Modifier.fillMaxWidth())
    }
}

@Composable
fun IndicativeNotice() {
    val notice = stringResource(R.string.indicative_ratings_notice)
    Text(notice, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
}

private fun ratingsViewOf(ratings: MatchRatings, homeName: String, awayName: String): MatchRatingsView {
    val presenter = MatchRatingsPresenter.italian()
    return presenter.ratingsOf(ratings, homeName, awayName)
}

@Composable
private fun RatingsBoard(view: MatchRatingsView, links: RatingsDetailLinks?, modifier: Modifier) {
    RetroBoard(modifier = modifier.fillMaxWidth()) {
        if (view.hasRatings()) {
            RatingsList(view, links)
        } else {
            Text(view.emptyText(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
        }
    }
}

@Composable
private fun RatingsList(view: MatchRatingsView, links: RatingsDetailLinks?) {
    var selectedTeam by rememberSaveable { mutableIntStateOf(HOME_TAB) }
    val teams = listOf(view.home(), view.away())
    val columnModifier = Modifier.fillMaxSize()
    Column(modifier = columnModifier, verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        TeamTabs(teams, selectedTeam) { selectedTeam = it }
        TeamCard(teams[selectedTeam], links, Modifier.weight(1f))
    }
}

@Composable
private fun TeamTabs(teams: List<MatchRatingsView.Team>, selected: Int, onSelect: (Int) -> Unit) {
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
        teams.forEachIndexed { index, team ->
            RetroTab(team.teamName(), index == selected, { onSelect(index) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun TeamCard(team: MatchRatingsView.Team, links: RatingsDetailLinks?, modifier: Modifier) {
    val titleModifier = teamTapModifierOf(team.teamName(), links)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        if (links != null) {
            Text(
                team.teamName(),
                style = MaterialTheme.typography.labelLarge,
                color = MatchTheme.colors.mutedText,
                modifier = titleModifier,
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
            items(team.lines()) { line ->
                val rowModifier = playerTapModifierOf(team.teamName(), line.playerName(), links)
                RatingRow(line, rowModifier)
            }
        }
    }
}

private fun teamTapModifierOf(teamName: String, links: RatingsDetailLinks?): Modifier {
    if (links == null) {
        return Modifier
    }
    return Modifier.clickable(role = Role.Button, onClick = { links.onTeam(teamName) })
}

private fun playerTapModifierOf(teamName: String, playerName: String, links: RatingsDetailLinks?): Modifier {
    if (links == null || !links.canOpenPlayer(teamName, playerName)) {
        return Modifier
    }
    return Modifier.clickable(role = Role.Button, onClick = { links.onPlayer(teamName, playerName) })
}

@Composable
private fun ratingColorOf(line: MatchRatingsView.Line): Color =
    when {
        line.best() -> MaterialTheme.colorScheme.primary
        line.bestOfTeam() -> MaterialTheme.colorScheme.primary.copy(alpha = TEAM_BEST_ALPHA)
        else -> MatchTheme.colors.boardText
    }

@Composable
private fun RatingRow(line: MatchRatingsView.Line, tapModifier: Modifier) {
    val highlighted = line.best() || line.bestOfTeam()
    val weight = if (highlighted) FontWeight.Bold else FontWeight.Normal
    val color = ratingColorOf(line)
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    val style = MaterialTheme.typography.bodyMedium
    Row(modifier = tapModifier.fillMaxWidth(), horizontalArrangement = spacing) {
        Text(
            line.playerName(),
            style = style,
            fontWeight = weight,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(line.roleText(), style = style, fontWeight = weight, color = color, maxLines = 1)
        Text(line.minutesText(), style = style, fontWeight = weight, color = color, maxLines = 1)
        Text(line.ratingText(), style = style, fontWeight = weight, color = color, maxLines = 1)
    }
}
