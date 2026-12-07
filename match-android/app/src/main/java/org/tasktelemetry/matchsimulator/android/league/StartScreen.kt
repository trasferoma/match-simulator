package org.tasktelemetry.matchsimulator.android.league

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.android.theme.TileRow
import org.tasktelemetry.matchsimulator.android.theme.TitleBar
import org.tasktelemetry.matchsimulator.android.theme.tileCell

@Composable
fun StartScreen(state: LeagueScreenState.Start, controls: LeagueControls, onFriendly: () -> Unit) {
    val title = stringResource(R.string.app_name)
    val continueLabel = stringResource(R.string.league_continue)
    val newLabel = stringResource(R.string.league_new)
    val newGeneratedLabel = stringResource(R.string.league_new_generated)
    val friendlyLabel = stringResource(R.string.league_friendly)
    if (state.pendingOverwrite != null) {
        OverwriteDialog(controls)
    }
    ScreenColumn {
        TitleBar(title, null)
        TileRow {
            val cell = tileCell()
            RetroTile(continueLabel, controls::continueSaved, cell, enabled = state.saveAvailable)
            RetroTile(newLabel, { controls.start(LeagueStart.BUNDLED) }, cell)
        }
        TileRow {
            val cell = tileCell()
            RetroTile(newGeneratedLabel, { controls.start(LeagueStart.GENERATED) }, cell)
            RetroTile(friendlyLabel, onFriendly, cell)
        }
    }
}

@Composable
private fun OverwriteDialog(controls: LeagueControls) {
    val message = stringResource(R.string.league_overwrite_message)
    val confirmLabel = stringResource(R.string.league_overwrite_confirm)
    val cancelLabel = stringResource(R.string.league_cancel)
    AlertDialog(
        onDismissRequest = controls::cancelOverwrite,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = controls::confirmOverwrite) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = controls::cancelOverwrite) { Text(cancelLabel) } },
    )
}
