package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.summary.MatchRatings
import org.tasktelemetry.matchsimulator.summary.report.MatchRatingsPresenter
import org.tasktelemetry.matchsimulator.summary.report.MatchRatingsView

@Composable
fun RatingsScreen(ratings: MatchRatings, homeName: String, awayName: String, onBack: () -> Unit) {
    RatingsContent(ratings, homeName, awayName, null, onBack)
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
) {
    val title = stringResource(R.string.ratings_title)
    val backLabel = stringResource(R.string.ratings_back)
    val view = remember(ratings, homeName, awayName) { ratingsViewOf(ratings, homeName, awayName) }
    ScreenColumn {
        TitleBar(title, null)
        RatingsBoard(view, links, Modifier.weight(1f))
        RetroTile(backLabel, onBack, Modifier.fillMaxWidth())
    }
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        teamSection(view.home(), links)
        teamSection(view.away(), links)
    }
}

private fun LazyListScope.teamSection(team: MatchRatingsView.Team, links: RatingsDetailLinks?) {
    if (team.lines().isEmpty()) {
        return
    }
    item {
        val titleModifier = teamTapModifierOf(team.teamName(), links)
        Text(
            team.teamName(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MatchTheme.colors.tileText,
            modifier = titleModifier,
        )
    }
    items(team.lines()) { line ->
        val rowModifier = playerTapModifierOf(team.teamName(), line.playerName(), links)
        RatingRow(line, rowModifier)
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
private fun RatingRow(line: MatchRatingsView.Line, tapModifier: Modifier) {
    val weight = if (line.best()) FontWeight.Bold else FontWeight.Normal
    val color = if (line.best()) MaterialTheme.colorScheme.primary else MatchTheme.colors.boardText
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
