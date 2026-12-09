package org.tasktelemetry.matchsimulator.android.match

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
    val title = stringResource(R.string.ratings_title)
    val backLabel = stringResource(R.string.ratings_back)
    val view = remember(ratings, homeName, awayName) { ratingsViewOf(ratings, homeName, awayName) }
    ScreenColumn {
        TitleBar(title, null)
        RatingsBoard(view, Modifier.weight(1f))
        RetroTile(backLabel, onBack, Modifier.fillMaxWidth())
    }
}

private fun ratingsViewOf(ratings: MatchRatings, homeName: String, awayName: String): MatchRatingsView {
    val presenter = MatchRatingsPresenter.italian()
    return presenter.ratingsOf(ratings, homeName, awayName)
}

@Composable
private fun RatingsBoard(view: MatchRatingsView, modifier: Modifier) {
    RetroBoard(modifier = modifier.fillMaxWidth()) {
        if (view.hasRatings()) {
            RatingsList(view)
        } else {
            Text(view.emptyText(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
        }
    }
}

@Composable
private fun RatingsList(view: MatchRatingsView) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        teamSection(view.home())
        teamSection(view.away())
    }
}

private fun LazyListScope.teamSection(team: MatchRatingsView.Team) {
    if (team.lines().isEmpty()) {
        return
    }
    item {
        Text(
            team.teamName(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MatchTheme.colors.tileText,
        )
    }
    items(team.lines()) { line -> RatingRow(line) }
}

@Composable
private fun RatingRow(line: MatchRatingsView.Line) {
    val weight = if (line.best()) FontWeight.Bold else FontWeight.Normal
    val color = if (line.best()) MaterialTheme.colorScheme.primary else MatchTheme.colors.boardText
    val spacing = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    val style = MaterialTheme.typography.bodyMedium
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = spacing) {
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
