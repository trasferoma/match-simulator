package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroBoard
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.LeaderLineView
import org.tasktelemetry.matchsimulator.league.presentation.LeadersGroupView

private data class LeadersList(val title: String, val lines: List<LeaderLineView>, val emptyText: String)

@Composable
fun LeadersScreen(state: LeagueScreenState.Leaders, controls: LeagueControls) {
    val doneLabel = stringResource(R.string.league_done)
    val groups = state.board.groups()
    val group = groups[state.selectedGroup]
    val leaders = leadersListOf(group, state.selectedKind)
    ScreenColumn {
        val boardModifier = Modifier.weight(1f).fillMaxWidth()
        TitleBar(leaders.title, null)
        if (groups.size > 1) {
            GroupTabs(groups, state.selectedGroup, controls)
        }
        KindTabs(group, state.selectedKind, controls)
        RetroBoard(modifier = boardModifier) {
            LeadersContent(leaders)
        }
        RetroTile(doneLabel, controls::back, Modifier.fillMaxWidth())
    }
}

private fun leadersListOf(group: LeadersGroupView, kind: LeadersKind): LeadersList =
    when (kind) {
        LeadersKind.SCORERS -> LeadersList(group.scorersTitle(), group.scorerLines(), group.scorersEmptyText())
        LeadersKind.GOALKEEPERS ->
            LeadersList(group.goalkeepersTitle(), group.goalkeeperLines(), group.goalkeepersEmptyText())
    }

@Composable
private fun GroupTabs(groups: List<LeadersGroupView>, selectedIndex: Int, controls: LeagueControls) {
    val scrollState = rememberScrollState()
    val tabsModifier = Modifier.horizontalScroll(scrollState)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        groups.forEachIndexed { index, group ->
            RetroTab(group.title(), index == selectedIndex, { controls.selectLeadersGroup(index) })
        }
    }
}

@Composable
private fun KindTabs(group: LeadersGroupView, selectedKind: LeadersKind, controls: LeagueControls) {
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(horizontalArrangement = arrangement) {
        RetroTab(
            group.scorersTitle(),
            selectedKind == LeadersKind.SCORERS,
            { controls.selectLeadersKind(LeadersKind.SCORERS) },
        )
        RetroTab(
            group.goalkeepersTitle(),
            selectedKind == LeadersKind.GOALKEEPERS,
            { controls.selectLeadersKind(LeadersKind.GOALKEEPERS) },
        )
    }
}

@Composable
private fun LeadersContent(leaders: LeadersList) {
    if (leaders.lines.isEmpty()) {
        Text(leaders.emptyText, style = MaterialTheme.typography.bodyMedium, color = MatchTheme.colors.boardText)
        return
    }
    LazyColumn {
        items(leaders.lines) { line -> LeaderLine(line) }
    }
}

@Composable
private fun LeaderLine(line: LeaderLineView) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val rowBackground = if (line.ofUserTeam()) colors.userRowBackground else Color.Transparent
    val textColor = if (line.ofUserTeam()) colors.userRowText else colors.boardText
    val rowModifier = Modifier.fillMaxWidth().background(rowBackground).padding(vertical = dimensions.smallSpacing)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val playerModifier = Modifier.weight(1f).padding(horizontal = dimensions.smallSpacing)
        val positionModifier = Modifier.width(dimensions.standingsGoalsWidth)
        Text(
            line.positionText(),
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = positionModifier,
        )
        Column(modifier = playerModifier) {
            Text(line.playerName(), style = MaterialTheme.typography.bodyMedium, color = textColor, maxLines = 1)
            Text(line.teamName(), style = MaterialTheme.typography.bodySmall, color = textColor, maxLines = 1)
            Text(line.figureText(), style = MaterialTheme.typography.bodySmall, color = textColor)
        }
    }
}
