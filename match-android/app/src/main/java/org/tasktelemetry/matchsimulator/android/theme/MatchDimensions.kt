package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class MatchDimensions(
    val screenPadding: Dp,
    val spacing: Dp,
    val smallSpacing: Dp,
    val cornerRadius: Dp,
    val pitchHeight: Dp,
    val ballSize: Dp,
    val zoneLineWidth: Dp,
    val goalPostWidth: Dp,
    val goalPostHeight: Dp,
    val lastLineBarWidth: Dp,
    val fieldPlayerSize: Dp,
    val fieldBallSize: Dp,
    val fieldHolderRingWidth: Dp,
    val fieldLineWidth: Dp,
) {

    companion object {

        val standard = MatchDimensions(
            screenPadding = 18.dp,
            spacing = 12.dp,
            smallSpacing = 6.dp,
            cornerRadius = 10.dp,
            pitchHeight = 64.dp,
            ballSize = 36.dp,
            zoneLineWidth = 1.dp,
            goalPostWidth = 6.dp,
            goalPostHeight = 28.dp,
            lastLineBarWidth = 3.dp,
            fieldPlayerSize = 14.dp,
            fieldBallSize = 8.dp,
            fieldHolderRingWidth = 2.dp,
            fieldLineWidth = 1.dp,
        )
    }
}
