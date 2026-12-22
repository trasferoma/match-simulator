package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView
import org.tasktelemetry.matchsimulator.league.presentation.TeamTrackingView

private val ROLE_SYMBOL_CELL_WIDTH = 48.dp

@Composable
fun SquadScreen(state: LeagueScreenState.TeamSheet, controls: LeagueControls) {
    val squad = state.squad
    val groups = squad.groups()
    val maxStars = squad.maxStars()
    val doneLabel = stringResource(R.string.league_done)
    val chooseLabel = stringResource(R.string.league_choose_this_team)
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(squad.teamName(), null)
        Text(squad.coachLine(), style = MaterialTheme.typography.bodyLarge)
        Text(squad.ambitionLabel(), style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.mutedText)
        RetroBoard(modifier = boardModifier) {
            val listModifier = Modifier.weight(1f)
            SquadHeader()
            LazyColumn(modifier = listModifier) {
                groups.forEach { group ->
                    item { SquadGroupTitle(group.title()) }
                    items(group.players()) { player -> PlayerRow(player, maxStars, controls) }
                }
            }
        }
        val tracking = state.tracking
        if (tracking != null) {
            TrackingButton(tracking, controls)
        }
        if (state.canChooseTeam) {
            RetroTile(chooseLabel, controls::chooseSheetTeam, Modifier.fillMaxWidth())
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TrackingButton(tracking: TeamTrackingView, controls: LeagueControls) {
    val colors = MatchTheme.colors
    val typography = MaterialTheme.typography
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        RetroTile(tracking.buttonLabel(), controls::toggleTracking, Modifier.fillMaxWidth(), tracking.enabled())
        Text(tracking.note(), color = colors.bodyText, style = typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SquadHeader() {
    val name = stringResource(R.string.league_column_player_name)
    val role = stringResource(R.string.league_column_player_role)
    val stars = stringResource(R.string.league_column_player_stars)
    val headerColor = MatchTheme.colors.tileText
    val nameCell = @Composable { cellModifier: Modifier -> HeaderNameCell(name, headerColor, cellModifier) }
    SquadCellsRow(Modifier, nameCell, role, headerColor) { StarsCell(stars, headerColor, Modifier) }
}

@Composable
private fun PlayerRow(player: SquadPlayerView, maxStars: Int, controls: LeagueControls) {
    val boardText = MatchTheme.colors.boardText
    val rowClick = rowClickOf(player, controls)
    val nameCell = @Composable { cellModifier: Modifier -> SquadNameCell(player, boardText, cellModifier) }
    SquadCellsRow(rowClick, nameCell, player.roleSymbol(), boardText) {
        PlayerStarsCell(player, maxStars)
    }
}

@Composable
private fun SquadNameCell(player: SquadPlayerView, textColor: Color, modifier: Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        PlayerNameCell(player, textColor, Modifier.weight(1f))
        PlayerMarksCell(player)
    }
}

@Composable
internal fun SaleMark(mark: String) {
    if (mark.isBlank()) {
        return
    }
    val markModifier = Modifier.padding(start = MatchTheme.dimensions.smallSpacing)
    Text(mark, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = markModifier)
}

@Composable
internal fun PlayerStarsCell(player: SquadPlayerView, maxStars: Int) {
    RatingStarsCell(player.stars(), maxStars)
}

@Composable
internal fun RatingStarsCell(stars: Int, maxStars: Int) {
    val starsDescription = stringResource(R.string.dugout_stars_description, stars, maxStars)
    val starsText = starsOf(stars, maxStars)
    val starsColor = MaterialTheme.colorScheme.primary
    val starsModifier = Modifier.semantics { contentDescription = starsDescription }
    StarsCell(starsText, starsColor, starsModifier)
}

private fun rowClickOf(player: SquadPlayerView, controls: LeagueControls): Modifier {
    if (player.youth()) {
        return Modifier
    }
    return Modifier.clickable(role = Role.Button) { controls.openPlayer(player.index()) }
}

@Composable
private fun HeaderNameCell(name: String, color: Color, modifier: Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        val headerModifier = Modifier.weight(1f).padding(start = LETTER_CELL_WIDTH)
        Text(name, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1, modifier = headerModifier)
        Spacer(Modifier.width(MARKS_CELL_WIDTH))
    }
}

@Composable
private fun SquadCellsRow(
    modifier: Modifier,
    nameCell: @Composable (Modifier) -> Unit,
    role: String,
    textColor: Color,
    starsCell: @Composable () -> Unit,
) {
    val dimensions = MatchTheme.dimensions
    val rowModifier = modifier.fillMaxWidth().padding(vertical = dimensions.smallSpacing)
    val roleModifier = Modifier.width(ROLE_SYMBOL_CELL_WIDTH)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val nameModifier = Modifier.weight(1f)
        nameCell(nameModifier)
        Text(role, style = MaterialTheme.typography.bodyMedium, color = textColor, maxLines = 1, modifier = roleModifier)
        starsCell()
    }
}

@Composable
private fun StarsCell(text: String, color: Color, modifier: Modifier) {
    val cellModifier = modifier.width(MatchTheme.dimensions.squadStarsWidth)
    Text(text, color = color, textAlign = TextAlign.End, maxLines = 1, modifier = cellModifier)
}
