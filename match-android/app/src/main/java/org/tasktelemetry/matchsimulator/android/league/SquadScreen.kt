package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView

private const val FILLED_STAR = "★"
private const val EMPTY_STAR = "☆"

@Composable
fun SquadScreen(state: LeagueScreenState.TeamSheet) {
    val squad = state.squad
    val players = squad.players()
    val maxStars = squad.maxStars()
    ScreenColumn {
        val listModifier = Modifier.weight(1f)
        TitleBar(squad.teamName(), null)
        Text(squad.coachLine(), style = MaterialTheme.typography.bodyLarge)
        Text(squad.ambitionLabel(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
        LazyColumn(modifier = listModifier) {
            items(players) { player -> PlayerRow(player, maxStars) }
        }
    }
}

@Composable
private fun PlayerRow(player: SquadPlayerView, maxStars: Int) {
    val dimensions = MatchTheme.dimensions
    val stars = player.stars()
    val starsDescription = stringResource(R.string.dugout_stars_description, stars, maxStars)
    val starsText = starsOf(stars, maxStars)
    val rowModifier = Modifier.fillMaxWidth().padding(vertical = dimensions.smallSpacing)
    val starsModifier = Modifier.semantics { contentDescription = starsDescription }
    val arrangement = Arrangement.spacedBy(dimensions.spacing)
    Row(modifier = rowModifier, horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically) {
        val nameModifier = Modifier.weight(1f)
        Text(player.name(), style = MaterialTheme.typography.bodyLarge, modifier = nameModifier)
        Text(player.roleLabel(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
        Text(starsText, color = MaterialTheme.colorScheme.primary, modifier = starsModifier)
    }
}

private fun starsOf(stars: Int, maxStars: Int): String {
    val filled = FILLED_STAR.repeat(stars)
    val empty = EMPTY_STAR.repeat(maxStars - stars)
    return filled + empty
}
