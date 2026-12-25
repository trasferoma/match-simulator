package org.tasktelemetry.matchsimulator.android.league

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.selection.EnginePolicy
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.android.theme.cupBevel

private data class ViewModeOption(val mode: MatchViewMode, @StringRes val labelResource: Int)

private val highlightsOption = ViewModeOption(MatchViewMode.HIGHLIGHTS, R.string.view_mode_highlights)

private val fullMatchOption = ViewModeOption(MatchViewMode.FULL_MATCH, R.string.view_mode_full_match)

private val quickOption = ViewModeOption(MatchViewMode.QUICK, R.string.view_mode_quick)

private val leagueEngine = EnginePolicy.APP.leagueEngine

private val viewModeOptions = listOf(highlightsOption, fullMatchOption, quickOption)
    .filter { leagueEngine.shownViewMode(it.mode) == it.mode }

@Composable
fun NextMatchScreen(state: LeagueScreenState.NextMatch, controls: LeagueControls) {
    val view = state.home
    val playLabel = stringResource(R.string.play)
    val lineupLabel = stringResource(R.string.league_lineup)
    val opponentLabel = stringResource(R.string.league_opponent)
    val opponentName = view.opponentName()
    val fullWidth = Modifier.fillMaxWidth()
    val cupBevel = cupBevel()
    val nextMatchBevel = if (view.nextMatchIsCup()) cupBevel else null
    ScreenColumn {
        val filler = Modifier.weight(1f)
        TitleBar(view.teamName(), view.roundHeading())
        InfoBar(view.nextMatchLine(), bevel = nextMatchBevel)
        if (view.standingsLine().isNotBlank()) {
            InfoBar(view.standingsLine())
        }
        InfoBar(view.lineupLine())
        RetroTile(lineupLabel, controls::openLineup, fullWidth)
        RetroTile(
            opponentLabel,
            { controls.openTeamDetail(opponentName) },
            fullWidth,
            enabled = opponentName.isNotEmpty(),
        )
        ViewModePicker(state.viewMode, controls)
        Spacer(filler)
        RetroTile(playLabel, controls::play, fullWidth, enabled = view.lineupReady())
    }
}

@Composable
private fun ViewModePicker(selected: MatchViewMode, controls: LeagueControls) {
    val label = stringResource(R.string.view_mode_label)
    val shownMode = leagueEngine.shownViewMode(selected)
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Column(verticalArrangement = arrangement) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MatchTheme.colors.mutedText)
        viewModeOptions.forEach { option ->
            ViewModeOptionRow(option, option.mode == shownMode) { controls.chooseViewMode(option.mode) }
        }
    }
}

@Composable
private fun ViewModeOptionRow(option: ViewModeOption, isSelected: Boolean, onSelect: () -> Unit) {
    val optionLabel = stringResource(option.labelResource)
    val rowModifier = Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
    val labelModifier = Modifier.padding(start = MatchTheme.dimensions.smallSpacing)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = rowModifier) {
        RadioButton(selected = isSelected, onClick = null)
        Text(optionLabel, modifier = labelModifier)
    }
}
