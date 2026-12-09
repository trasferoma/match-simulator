package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroDialog
import org.tasktelemetry.matchsimulator.android.theme.RetroTab
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceGroupView
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceLineView

@Composable
fun LeagueTeamChoiceScreen(state: LeagueScreenState.ChoosingTeam, controls: LeagueControls) {
    val title = stringResource(R.string.league_choose_team_title)
    val startLabel = stringResource(R.string.league_start_championship)
    val groups = state.choice.groups()
    val group = groups[state.selectedGroup]
    val teams = group.teams()
    val selectedTeam = state.selectedTeam
    val fullWidth = Modifier.fillMaxWidth()
    if (state.confirmationRequested && selectedTeam != null) {
        TeamConfirmationDialog(selectedTeam, controls)
    }
    ScreenColumn {
        val listModifier = Modifier.weight(1f)
        TitleBar(title, null)
        if (groups.size > 1) {
            GroupTabs(groups, state.selectedGroup, controls)
        }
        LazyColumn(modifier = listModifier) {
            items(teams) { team ->
                val isSelected = team.teamName() == selectedTeam
                TeamRow(team, isSelected, controls)
            }
        }
        RetroTile(startLabel, controls::requestTeamConfirmation, fullWidth, enabled = selectedTeam != null)
    }
}

@Composable
private fun GroupTabs(groups: List<TeamChoiceGroupView>, selectedIndex: Int, controls: LeagueControls) {
    val scrollState = rememberScrollState()
    val tabsModifier = Modifier.horizontalScroll(scrollState)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = tabsModifier, horizontalArrangement = arrangement) {
        groups.forEachIndexed { index, group ->
            RetroTab(group.title(), index == selectedIndex, { controls.selectTeamGroup(index) })
        }
    }
}

@Composable
private fun TeamConfirmationDialog(teamName: String, controls: LeagueControls) {
    val message = stringResource(R.string.league_guide_team_message, teamName)
    val confirmLabel = stringResource(R.string.league_guide_team_confirm)
    val cancelLabel = stringResource(R.string.league_cancel)
    RetroDialog(null, message, confirmLabel, controls::confirmTeam, cancelLabel, controls::cancelTeamConfirmation)
}

@Composable
private fun TeamRow(team: TeamChoiceLineView, isSelected: Boolean, controls: LeagueControls) {
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val name = team.teamName()
    val detail = stringResource(R.string.league_team_detail, team.tierLabel(), team.ambitionLabel())
    val rowBackground = if (isSelected) colors.selectedRowBackground else colors.screenBackground
    val rowModifier = Modifier
        .fillMaxWidth()
        .background(rowBackground)
        .padding(dimensions.spacing)
    val select = Modifier
        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { controls.selectTeam(name) })
    val arrangement = Arrangement.spacedBy(dimensions.smallSpacing)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        val selectModifier = select.weight(1f)
        Column(modifier = selectModifier, verticalArrangement = arrangement) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
        DetailAction(name, controls)
    }
}

@Composable
private fun DetailAction(name: String, controls: LeagueControls) {
    val label = stringResource(R.string.league_team_open_detail)
    val actionModifier = Modifier
        .clickable(role = Role.Button, onClick = { controls.openTeamDetail(name) })
        .padding(MatchTheme.dimensions.spacing)
    Text(
        label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = actionModifier,
    )
}
