package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.TileRow
import org.tasktelemetry.matchsimulator.android.theme.tileCell

@Composable
fun QuickStopPanel(title: String, benchSignalLabel: String?, controls: QuickControls) {
    val dugoutLabel = stringResource(R.string.dugout_request)
    val continueLabel = stringResource(R.string.quick_continue)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        TileRow {
            val cell = tileCell()
            DugoutTile(dugoutLabel, benchSignalLabel, controls::openDugoutFromStop, cell)
            RetroTile(continueLabel, controls::continueMatch, cell)
        }
    }
}

@Composable
private fun DugoutTile(label: String, signalLabel: String?, onClick: () -> Unit, cell: Modifier) {
    if (signalLabel == null) {
        RetroTile(label, onClick, cell)
        return
    }
    Column(modifier = cell, verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        val tileFill = Modifier.fillMaxWidth().weight(1f)
        RetroTile(label, onClick, tileFill)
        Text(signalLabel, style = MaterialTheme.typography.bodySmall, color = MatchTheme.colors.benchSignal)
    }
}
