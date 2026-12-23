package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.StandingsLineView
import org.tasktelemetry.matchsimulator.league.presentation.StandingsView

private data class StandingsCells(
    val position: String,
    val team: String,
    val played: String,
    val wins: String,
    val draws: String,
    val losses: String,
    val goals: String,
    val points: String,
    val tracked: Boolean = false,
)

@Composable
fun StandingsScreen(state: LeagueScreenState.Standings, controls: LeagueControls) {
    val title = stringResource(R.string.league_standings)
    val doneLabel = stringResource(R.string.league_done)
    val tables = state.board.tables()
    val table = tables[state.selectedTable]
    val lines = table.lines()
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(title, null)
        if (tables.size > 1) {
            TableTabs(tables, state.selectedTable, controls)
        }
        RetroBoard(modifier = boardModifier) {
            val listModifier = Modifier.weight(1f)
            StandingsHeader()
            LazyColumn(modifier = listModifier) {
                items(lines) { line -> StandingsLine(line, controls) }
            }
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TableTabs(tables: List<StandingsView>, selectedIndex: Int, controls: LeagueControls) {
    val scrollState = rememberScrollState()
    val tabsModifier = Modifier.horizontalScroll(scrollState)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        tables.forEachIndexed { index, table ->
            RetroTab(table.title(), index == selectedIndex, { controls.selectTable(index) })
        }
    }
}

@Composable
private fun StandingsHeader() {
    val position = stringResource(R.string.league_column_position)
    val team = stringResource(R.string.league_column_team)
    val played = stringResource(R.string.league_column_played)
    val wins = stringResource(R.string.league_column_wins)
    val draws = stringResource(R.string.league_column_draws)
    val losses = stringResource(R.string.league_column_losses)
    val goals = stringResource(R.string.league_column_goals)
    val points = stringResource(R.string.league_column_points)
    val cells = StandingsCells(position, team, played, wins, draws, losses, goals, points)
    StandingsCellsRow(cells, MatchTheme.colors.tileText, Modifier)
}

@Composable
private fun StandingsLine(line: StandingsLineView, controls: LeagueControls) {
    val colors = MatchTheme.colors
    val cells = cellsOf(line)
    val rowBackground = if (line.userTeam()) colors.userRowBackground else Color.Transparent
    val textColor = if (line.userTeam()) colors.userRowText else colors.boardText
    val teamName = line.teamName()
    val rowModifier = Modifier.background(rowBackground).clickable { controls.openTeamDetail(teamName) }
    StandingsCellsRow(cells, textColor, rowModifier)
}

@Composable
private fun cellsOf(line: StandingsLineView): StandingsCells {
    val goals = stringResource(R.string.league_goals, line.goalsFor(), line.goalsAgainst())
    val position = line.position().toString()
    val played = line.played().toString()
    val wins = line.wins().toString()
    val draws = line.draws().toString()
    val losses = line.losses().toString()
    val points = line.points().toString()
    return StandingsCells(position, line.teamName(), played, wins, draws, losses, goals, points, line.tracked())
}

@Composable
private fun StandingsCellsRow(cells: StandingsCells, textColor: Color, modifier: Modifier) {
    val dimensions = MatchTheme.dimensions
    val rowModifier = modifier.fillMaxWidth().padding(vertical = dimensions.smallSpacing)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val teamModifier = Modifier.weight(1f).padding(horizontal = dimensions.smallSpacing)
        val markerColor = if (cells.tracked) textColor else Color.Transparent
        val markerModifier = Modifier.size(dimensions.smallSpacing).background(markerColor)
        FixedCell(cells.position, dimensions.standingsPositionWidth, textColor)
        Box(modifier = markerModifier)
        Text(
            cells.team,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            maxLines = 2,
            modifier = teamModifier,
        )
        FixedCell(cells.played, dimensions.standingsNumberWidth, textColor)
        FixedCell(cells.wins, dimensions.standingsNumberWidth, textColor)
        FixedCell(cells.draws, dimensions.standingsNumberWidth, textColor)
        FixedCell(cells.losses, dimensions.standingsNumberWidth, textColor)
        FixedCell(cells.goals, dimensions.standingsGoalsWidth, textColor)
        FixedCell(cells.points, dimensions.standingsPointsWidth, textColor)
    }
}

@Composable
private fun FixedCell(text: String, width: Dp, textColor: Color) {
    val cellModifier = Modifier.width(width)
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = cellModifier,
    )
}
