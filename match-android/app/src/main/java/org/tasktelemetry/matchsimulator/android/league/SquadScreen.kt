package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView

@Composable
fun SquadScreen(state: LeagueScreenState.TeamSheet, controls: LeagueControls) {
    val squad = state.squad
    val players = squad.players()
    val maxStars = squad.maxStars()
    val doneLabel = stringResource(R.string.league_done)
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(squad.teamName(), null)
        Text(squad.coachLine(), style = MaterialTheme.typography.bodyLarge)
        Text(squad.ambitionLabel(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
        RetroBoard(modifier = boardModifier) {
            val listModifier = Modifier.weight(1f)
            SquadHeader()
            LazyColumn(modifier = listModifier) {
                itemsIndexed(players) { index, player -> PlayerRow(player, index, maxStars, controls) }
            }
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun SquadHeader() {
    val name = stringResource(R.string.league_column_player_name)
    val role = stringResource(R.string.league_column_player_role)
    val stars = stringResource(R.string.league_column_player_stars)
    val headerColor = MatchTheme.colors.tileText
    SquadCellsRow(Modifier, name, role, headerColor) { StarsCell(stars, headerColor, Modifier) }
}

@Composable
private fun PlayerRow(player: SquadPlayerView, index: Int, maxStars: Int, controls: LeagueControls) {
    val stars = player.stars()
    val starsDescription = stringResource(R.string.dugout_stars_description, stars, maxStars)
    val starsText = starsOf(stars, maxStars)
    val starsColor = MaterialTheme.colorScheme.primary
    val starsModifier = Modifier.semantics { contentDescription = starsDescription }
    val rowClick = Modifier.clickable(role = Role.Button) { controls.openPlayer(index) }
    SquadCellsRow(rowClick, player.name(), player.roleLabel(), MatchTheme.colors.boardText) {
        StarsCell(starsText, starsColor, starsModifier)
    }
}

@Composable
private fun SquadCellsRow(
    modifier: Modifier,
    name: String,
    role: String,
    textColor: Color,
    starsCell: @Composable () -> Unit,
) {
    val dimensions = MatchTheme.dimensions
    val rowModifier = modifier.fillMaxWidth().padding(vertical = dimensions.smallSpacing)
    val roleModifier = Modifier.width(dimensions.squadRoleWidth)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val nameModifier = Modifier.weight(1f)
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = nameModifier,
        )
        Text(role, style = MaterialTheme.typography.bodyMedium, color = textColor, maxLines = 1, modifier = roleModifier)
        starsCell()
    }
}

@Composable
private fun StarsCell(text: String, color: Color, modifier: Modifier) {
    val cellModifier = modifier.width(MatchTheme.dimensions.squadStarsWidth)
    Text(text, color = color, textAlign = TextAlign.End, maxLines = 1, modifier = cellModifier)
}
