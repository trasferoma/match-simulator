package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.CupBoardView
import org.tasktelemetry.matchsimulator.league.presentation.CupTieView
import org.tasktelemetry.matchsimulator.league.presentation.CupTurnView
import org.tasktelemetry.matchsimulator.league.presentation.CupViewMode

@Composable
fun CupScreen(state: LeagueScreenState.CupBoard, controls: LeagueControls) {
    val board = state.board
    val doneLabel = stringResource(R.string.league_done)
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(board.title(), null)
        if (board.mode() == CupViewMode.BRACKET) {
            CupViewTabs(board, state.selectedView, controls)
        }
        RetroBoard(modifier = boardModifier) {
            CupContent(state, controls)
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

@Composable
private fun CupViewTabs(board: CupBoardView, selectedView: CupViewMode, controls: LeagueControls) {
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
        val tabModifier = Modifier.weight(1f)
        RetroTab(
            board.bracketTitle(),
            selectedView == CupViewMode.BRACKET,
            { controls.selectCupView(CupViewMode.BRACKET) },
            tabModifier,
        )
        RetroTab(
            board.turnsTitle(),
            selectedView == CupViewMode.TABLE,
            { controls.selectCupView(CupViewMode.TABLE) },
            tabModifier,
        )
    }
}

@Composable
private fun ColumnScope.CupContent(state: LeagueScreenState.CupBoard, controls: LeagueControls) {
    val contentModifier = Modifier.weight(1f)
    if (state.selectedView == CupViewMode.BRACKET) {
        CupBracket(state.board.bracketColumns(), controls::openTeamDetail, contentModifier)
        return
    }
    CupTurns(state, controls, contentModifier)
}

@Composable
private fun CupTurns(state: LeagueScreenState.CupBoard, controls: LeagueControls, modifier: Modifier) {
    val turns = state.board.turns()
    if (turns.isEmpty()) {
        return
    }
    val turn = turns[state.selectedTurn]
    Column(modifier = modifier) {
        if (turns.size > 1) {
            CupTurnTabs(turns, state.selectedTurn, controls)
        }
        LazyColumn {
            items(turn.ties()) { tie -> CupTieRow(tie, controls::openTeamDetail) }
            item { CupByesNotice(turn, controls::openTeamDetail) }
        }
    }
}

@Composable
private fun CupTurnTabs(turns: List<CupTurnView>, selectedIndex: Int, controls: LeagueControls) {
    val scrollState = rememberScrollState()
    val tabsModifier = Modifier.horizontalScroll(scrollState)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        turns.forEachIndexed { index, turn ->
            RetroTab(turn.name(), index == selectedIndex, { controls.selectCupTurn(index) })
        }
    }
}

@Composable
private fun CupTieRow(tie: CupTieView, onOpenTeam: (String) -> Unit) {
    val colors = MatchTheme.colors
    val smallSpacing = MatchTheme.dimensions.smallSpacing
    val rowBackground = if (tie.userTie()) colors.userRowBackground else Color.Transparent
    val textColor = if (tie.userTie()) colors.userRowText else colors.boardText
    val rowModifier = Modifier.background(rowBackground).fillMaxWidth().padding(vertical = smallSpacing)
    Column(modifier = rowModifier) {
        CupTieScoreLine(tie, textColor, onOpenTeam)
        if (tie.shootoutLine().isNotEmpty()) {
            CupShootoutLine(tie.shootoutLine(), textColor)
        }
    }
}

@Composable
private fun CupTieScoreLine(tie: CupTieView, textColor: Color, onOpenTeam: (String) -> Unit) {
    val goals = stringResource(R.string.league_goals, tie.homeGoals(), tie.awayGoals())
    val goalsModifier = Modifier.width(MatchTheme.dimensions.standingsGoalsWidth)
    val homeFontWeight = fontWeightOf(tie, tie.homeTeam())
    val awayFontWeight = fontWeightOf(tie, tie.awayTeam())
    val homeTeam = tie.homeTeam()
    val awayTeam = tie.awayTeam()
    Row(verticalAlignment = Alignment.CenterVertically) {
        val teamModifier = Modifier.weight(1f).padding(horizontal = MatchTheme.dimensions.smallSpacing)
        CupTeamName(homeTeam, homeFontWeight, textColor, TextAlign.End, teamModifier) { onOpenTeam(homeTeam) }
        Text(
            goals,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = goalsModifier,
        )
        CupTeamName(awayTeam, awayFontWeight, textColor, TextAlign.Start, teamModifier) { onOpenTeam(awayTeam) }
    }
}

internal fun fontWeightOf(tie: CupTieView, team: String): FontWeight =
    if (tie.winner() == team) FontWeight.Bold else FontWeight.Normal

@Composable
private fun CupTeamName(
    name: String,
    weight: FontWeight,
    textColor: Color,
    align: TextAlign,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val nameModifier = modifier.clickable(onClick = onOpen)
    Text(
        name,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = weight,
        color = textColor,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = nameModifier,
    )
}

@Composable
private fun CupShootoutLine(line: String, textColor: Color) {
    Text(
        line,
        style = MaterialTheme.typography.bodySmall,
        color = textColor,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CupByesNotice(turn: CupTurnView, onOpenTeam: (String) -> Unit) {
    val byeTeams = turn.byeTeams()
    if (byeTeams.isEmpty()) {
        return
    }
    val colors = MatchTheme.colors
    val smallSpacing = MatchTheme.dimensions.smallSpacing
    val background = if (turn.userResting()) colors.userRowBackground else Color.Transparent
    val textColor = if (turn.userResting()) colors.userRowText else colors.boardText
    val noticeModifier = Modifier.background(background).fillMaxWidth().padding(vertical = smallSpacing)
    Column(modifier = noticeModifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            turn.byesLabel(),
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            textAlign = TextAlign.Center,
        )
        byeTeams.forEach { team -> CupByeTeam(team, textColor, onOpenTeam) }
    }
}

@Composable
private fun CupByeTeam(team: String, textColor: Color, onOpenTeam: (String) -> Unit) {
    val teamModifier = Modifier.clickable { onOpenTeam(team) }
    Text(
        team,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
        textAlign = TextAlign.Center,
        modifier = teamModifier,
    )
}
