package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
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
    val selectedTeam = state.selectedTeam
    val fullWidth = Modifier.fillMaxWidth()
    ScreenColumn {
        val listModifier = Modifier.weight(1f)
        TitleBar(title, null)
        LazyColumn(modifier = listModifier) {
            groups.forEach { group -> groupItems(group, selectedTeam, controls) }
        }
        RetroTile(startLabel, controls::confirmTeam, fullWidth, enabled = selectedTeam != null)
    }
}

private fun LazyListScope.groupItems(group: TeamChoiceGroupView, selectedTeam: String?, controls: LeagueControls) {
    val teams = group.teams()
    item { GroupTitle(group.title()) }
    items(teams) { team ->
        val isSelected = team.teamName() == selectedTeam
        TeamRow(team, isSelected, controls)
    }
}

@Composable
private fun GroupTitle(title: String) {
    val titleModifier = Modifier.padding(vertical = MatchTheme.dimensions.smallSpacing)
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = titleModifier,
    )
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
        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { controls.selectTeam(name) })
        .padding(dimensions.spacing)
    val arrangement = Arrangement.spacedBy(dimensions.smallSpacing)
    Column(modifier = rowModifier, verticalArrangement = arrangement) {
        Text(name, style = MaterialTheme.typography.bodyLarge)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
    }
}
