package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTile
import org.tasktelemetry.matchsimulator.android.theme.TileRow
import org.tasktelemetry.matchsimulator.android.theme.tileCell

@Composable
fun QuickStopPanel(title: String, controls: QuickControls) {
    val dugoutLabel = stringResource(R.string.dugout_request)
    val continueLabel = stringResource(R.string.quick_continue)
    Column(verticalArrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        TileRow {
            val cell = tileCell()
            RetroTile(dugoutLabel, controls::openDugoutFromStop, cell)
            RetroTile(continueLabel, controls::continueMatch, cell)
        }
    }
}
