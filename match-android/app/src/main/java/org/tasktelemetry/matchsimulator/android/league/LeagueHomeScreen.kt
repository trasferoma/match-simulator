package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.InfoBar
import org.tasktelemetry.matchsimulator.android.theme.RetroDialog
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScrollableScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TileRow
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.android.theme.cupBevel
import org.tasktelemetry.matchsimulator.android.theme.tileCell

@Composable
fun LeagueHomeScreen(state: LeagueScreenState.Home, controls: LeagueControls) {
    val view = state.home
    val seasonOver = view.seasonOver()
    val nextMatchIsCup = view.nextMatchIsCup()
    val nextMatchLabelResource = if (nextMatchIsCup) R.string.league_next_cup_match else R.string.league_next_match
    val nextMatchLabel = stringResource(nextMatchLabelResource)
    val cupBevel = cupBevel()
    val nextMatchBevel = if (nextMatchIsCup) cupBevel else null
    val seasonEndLabel = stringResource(R.string.league_season_end)
    val standingsLabel = stringResource(R.string.league_standings)
    val managementLabel = stringResource(R.string.league_management)
    val financesLabel = stringResource(R.string.league_finances)
    val marketLabel = stringResource(R.string.league_market)
    val historyLabel = stringResource(R.string.league_history)
    val scorersLabel = stringResource(R.string.league_scorers)
    val goalkeepersLabel = stringResource(R.string.league_goalkeepers)
    val cupLabel = stringResource(R.string.league_cup)
    val recordsLabel = stringResource(R.string.league_records)
    val coachLabel = stringResource(R.string.league_coach)
    val squadLabel = stringResource(R.string.league_squad)
    val exitLabel = stringResource(R.string.league_exit)
    val saveFailure = state.saveFailure
    val fullWidth = Modifier.fillMaxWidth()
    val failureCause = saveFailure.orEmpty()
    if (state.exitWithoutSaveRequested) {
        ExitWithoutSaveDialog(failureCause, controls)
    }
    val seasonEndWarning = state.seasonEndWarning
    if (seasonEndWarning != null) {
        SeasonEndWarningDialog(seasonEndWarning, controls)
    }
    ScrollableScreenColumn {
        TitleBar(view.teamName(), view.roundHeading())
        if (seasonOver) {
            RetroTile(seasonEndLabel, controls::openSeasonSummary, fullWidth)
        } else {
            RetroTile(nextMatchLabel, controls::openNextMatch, fullWidth, bevel = nextMatchBevel)
        }
        TileRow {
            val cell = tileCell()
            RetroTile(standingsLabel, controls::openStandings, cell)
            RetroTile(squadLabel, controls::openSquad, cell)
        }
        TileRow {
            val cell = tileCell()
            RetroTile(managementLabel, controls::openManagement, cell)
            RetroTile(financesLabel, controls::openFinances, cell)
        }
        TileRow {
            val cell = tileCell()
            RetroTile(scorersLabel, controls::openScorers, cell)
            RetroTile(goalkeepersLabel, controls::openGoalkeepers, cell)
        }
        TileRow {
            val cell = tileCell()
            RetroTile(historyLabel, controls::openHistory, cell)
            RetroTile(coachLabel, controls::openCoach, cell)
        }
        if (view.hasCup()) {
            TileRow {
                val cell = tileCell()
                RetroTile(marketLabel, controls::openMarket, cell)
                RetroTile(cupLabel, controls::openCup, cell)
            }
        } else {
            RetroTile(marketLabel, controls::openMarket, fullWidth)
        }
        RetroTile(recordsLabel, controls::openRecords, fullWidth)
        RetroTile(exitLabel, controls::back, fullWidth)
        InfoBar(view.objectiveLine())
        InfoBar(view.nextMatchLine(), bevel = nextMatchBevel)
        if (saveFailure != null) {
            SaveFailureNotice(saveFailure)
        }
    }
}

@Composable
private fun SaveFailureNotice(cause: String) {
    val notice = stringResource(R.string.league_save_failed, cause)
    Text(notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ExitWithoutSaveDialog(cause: String, controls: LeagueControls) {
    val message = stringResource(R.string.league_exit_without_save_message, cause)
    val exitAnywayLabel = stringResource(R.string.league_exit_anyway)
    val stayLabel = stringResource(R.string.league_stay)
    RetroDialog(null, message, exitAnywayLabel, controls::confirmExitWithoutSave, stayLabel, controls::cancelExit)
}

@Composable
private fun SeasonEndWarningDialog(warning: String, controls: LeagueControls) {
    val endSeasonLabel = stringResource(R.string.league_end_season_anyway)
    val goBackLabel = stringResource(R.string.league_go_back)
    RetroDialog(null, warning, endSeasonLabel, controls::confirmSeasonEnd, goBackLabel, controls::cancelSeasonEnd)
}
