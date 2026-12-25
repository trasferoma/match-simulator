package org.tasktelemetry.matchsimulator.android.match

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.android.theme.RetroTab

@Composable
fun SpeedPicker(selected: PlaybackSpeed, onSelected: (PlaybackSpeed) -> Unit) {
    val arrangement = Arrangement.spacedBy(MatchTheme.dimensions.smallSpacing)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
        PlaybackSpeed.entries.forEach { speed ->
            val labelResource = labelOf(speed)
            val label = stringResource(labelResource)
            RetroTab(label, speed == selected, { onSelected(speed) }, modifier = Modifier.weight(1f))
        }
    }
}

@StringRes
private fun labelOf(speed: PlaybackSpeed): Int =
    when (speed) {
        PlaybackSpeed.X4 -> R.string.playback_speed_x4
        PlaybackSpeed.X8 -> R.string.playback_speed_x8
        PlaybackSpeed.X16 -> R.string.playback_speed_x16
    }
