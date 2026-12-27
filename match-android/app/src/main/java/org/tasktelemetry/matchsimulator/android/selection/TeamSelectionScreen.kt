package org.tasktelemetry.matchsimulator.android.selection

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroText
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.engine.MatchSide

@Composable
fun TeamSelectionScreen(
    teams: List<BundledTeam>,
    choice: TeamChoice,
    seedRejected: Boolean,
    lineup: FriendlyLineupState,
    offersEngineChoice: Boolean,
    onChoice: (TeamChoice) -> Unit,
    onOpenLineup: () -> Unit,
    onPlay: () -> Unit,
) {
    val homeLabel = stringResource(R.string.home_team_label)
    val awayLabel = stringResource(R.string.away_team_label)
    val chooseHome = { fileName: String ->
        val changed = choice.withHome(fileName)
        onChoice(changed)
    }
    val chooseAway = { fileName: String ->
        val changed = choice.withAway(fileName)
        onChoice(changed)
    }
    val chooseControlledSide = { side: MatchSide? ->
        val changed = choice.withControlledSide(side)
        onChoice(changed)
    }
    val chooseViewMode = { mode: MatchViewMode ->
        val changed = choice.withViewMode(mode)
        onChoice(changed)
    }
    val chooseEngine = { engine: MatchEngineChoice ->
        val changed = choice.withEngine(engine)
        onChoice(changed)
    }
    val typeSeed = { text: String ->
        val changed = choice.withSeedText(text)
        onChoice(changed)
    }
    val title = stringResource(R.string.game_title)
    val sameTeamHint = stringResource(R.string.same_team_hint)
    val playLabel = stringResource(R.string.play)
    val lineupLabel = stringResource(R.string.league_lineup)
    val guidedTeam = choice.guidedTeam(teams)
    val canPlay = choice.canPlayWith(teams) && lineup.isReadyFor(guidedTeam)
    val fullWidth = Modifier.fillMaxWidth()
    ScreenColumn {
        RetroText(title, style = MaterialTheme.typography.headlineSmall)
        TeamPicker(homeLabel, teams, choice.homeFileName, chooseHome)
        TeamPicker(awayLabel, teams, choice.awayFileName, chooseAway)
        Text(sameTeamHint, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.mutedText)
        ControlledSidePicker(choice.controlledSide, chooseControlledSide)
        if (offersEngineChoice) {
            EnginePicker(choice.engine, chooseEngine)
        }
        if (choice.engine == MatchEngineChoice.CURRENT) {
            ViewModePicker(choice.viewMode, chooseViewMode)
        }
        if (guidedTeam != null) {
            RetroTile(lineupLabel, onOpenLineup, fullWidth)
        }
        SeedField(choice.seedText, seedRejected, typeSeed)
        Button(onClick = onPlay, enabled = canPlay, modifier = Modifier.fillMaxWidth()) {
            Text(playLabel)
        }
    }
}

private data class ControlledSideOption(val side: MatchSide?, @StringRes val labelResource: Int)

private val controlledSideOptions = listOf(
    ControlledSideOption(null, R.string.controlled_side_none),
    ControlledSideOption(MatchSide.HOME, R.string.controlled_side_home),
    ControlledSideOption(MatchSide.AWAY, R.string.controlled_side_away),
)

@Composable
private fun ControlledSidePicker(selected: MatchSide?, onSelected: (MatchSide?) -> Unit) {
    val label = stringResource(R.string.controlled_side_label)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MatchTheme.colors.mutedText)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            controlledSideOptions.forEach { option ->
                ControlledSideOptionRow(option, option.side == selected, onSelected)
            }
        }
    }
}

@Composable
private fun ControlledSideOptionRow(
    option: ControlledSideOption,
    isSelected: Boolean,
    onSelected: (MatchSide?) -> Unit,
) {
    RadioOptionRow(option.labelResource, isSelected) { onSelected(option.side) }
}

private data class EngineOption(val engine: MatchEngineChoice, @StringRes val labelResource: Int)

private val engineOptions = listOf(
    EngineOption(MatchEngineChoice.AGENTS, R.string.engine_agents),
    EngineOption(MatchEngineChoice.CURRENT, R.string.engine_current),
)

@Composable
private fun EnginePicker(selected: MatchEngineChoice, onSelected: (MatchEngineChoice) -> Unit) {
    val label = stringResource(R.string.engine_label)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MatchTheme.colors.mutedText)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            engineOptions.forEach { option ->
                RadioOptionRow(option.labelResource, option.engine == selected) { onSelected(option.engine) }
            }
        }
    }
}

private data class ViewModeOption(val mode: MatchViewMode, @StringRes val labelResource: Int)

private val viewModeOptions = listOf(
    ViewModeOption(MatchViewMode.HIGHLIGHTS, R.string.view_mode_highlights),
    ViewModeOption(MatchViewMode.FULL_MATCH, R.string.view_mode_full_match),
    ViewModeOption(MatchViewMode.QUICK, R.string.view_mode_quick),
)

@Composable
private fun ViewModePicker(selected: MatchViewMode, onSelected: (MatchViewMode) -> Unit) {
    val label = stringResource(R.string.view_mode_label)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MatchTheme.colors.mutedText)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            viewModeOptions.forEach { option ->
                RadioOptionRow(option.labelResource, option.mode == selected) { onSelected(option.mode) }
            }
        }
    }
}

@Composable
private fun RadioOptionRow(@StringRes labelResource: Int, isSelected: Boolean, onSelect: () -> Unit) {
    val optionLabel = stringResource(labelResource)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect),
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Text(optionLabel, modifier = Modifier.padding(start = MatchTheme.dimensions.smallSpacing))
    }
}

@Composable
private fun SeedField(seedText: String, rejected: Boolean, onSeedText: (String) -> Unit) {
    val seedLabel = stringResource(R.string.seed_label)
    val invalidMessage = stringResource(R.string.seed_invalid)
    OutlinedTextField(
        value = seedText,
        onValueChange = onSeedText,
        label = { Text(seedLabel) },
        isError = rejected,
        supportingText = if (rejected) {
            { Text(invalidMessage) }
        } else {
            null
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TeamPicker(
    label: String,
    teams: List<BundledTeam>,
    selectedFileName: String,
    onSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = selectedTeamName(teams, selectedFileName)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MatchTheme.colors.mutedText)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(selectedName)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                teams.forEach { team ->
                    TeamMenuItem(team) {
                        expanded = false
                        onSelected(it)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamMenuItem(team: BundledTeam, onSelected: (String) -> Unit) {
    when (team) {
        is BundledTeam.Valid -> DropdownMenuItem(
            text = { Text(team.displayName) },
            onClick = { onSelected(team.fileName) },
        )
        is BundledTeam.Invalid -> DropdownMenuItem(
            text = { InvalidTeamText(team) },
            onClick = {},
            enabled = false,
        )
    }
}

@Composable
private fun InvalidTeamText(team: BundledTeam.Invalid) {
    Column {
        Text(team.displayName)
        Text(team.message, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.invalidTeamText)
    }
}

@Composable
private fun selectedTeamName(teams: List<BundledTeam>, fileName: String): String {
    val selected = teams.firstOrNull { it.fileName == fileName }
    return selected?.displayName ?: stringResource(R.string.no_team_available)
}
