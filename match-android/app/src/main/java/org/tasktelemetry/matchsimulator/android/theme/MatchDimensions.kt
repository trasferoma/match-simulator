package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val tileCornerRadius: Dp,
    val tileMinHeight: Dp,
    val tileBevel: Dp,
    val tileTextShadowOffset: Dp,
    val tileTextSize: TextUnit,
    val titleBarHeight: Dp,
    val titleLeadingWeight: Float,
    val titleTrailingWeight: Float,
    val standingsPositionWidth: Dp,
    val standingsNumberWidth: Dp,
    val standingsGoalsWidth: Dp,
    val standingsPointsWidth: Dp,
    val cupSlotWidth: Dp,
    val cupSlotHeight: Dp,
    val cupConnectorWidth: Dp,
    val cupLineWidth: Dp,
    val squadRoleWidth: Dp,
    val squadStarsWidth: Dp,
    val skillLabelWidth: Dp,
    val skillValueWidth: Dp,
    val skillBarHeight: Dp,
    val generationCellHeight: Dp,
    val generationLabelWeight: Float,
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
            tileCornerRadius = 0.dp,
            tileMinHeight = 88.dp,
            tileBevel = 3.dp,
            tileTextShadowOffset = 2.dp,
            tileTextSize = 20.sp,
            titleBarHeight = 48.dp,
            titleLeadingWeight = 2f,
            titleTrailingWeight = 1f,
            standingsPositionWidth = 24.dp,
            standingsNumberWidth = 24.dp,
            standingsGoalsWidth = 48.dp,
            standingsPointsWidth = 32.dp,
            cupSlotWidth = 150.dp,
            cupSlotHeight = 88.dp,
            cupConnectorWidth = 20.dp,
            cupLineWidth = 2.dp,
            squadRoleWidth = 104.dp,
            squadStarsWidth = 88.dp,
            skillLabelWidth = 120.dp,
            skillValueWidth = 36.dp,
            skillBarHeight = 10.dp,
            generationCellHeight = 40.dp,
            generationLabelWeight = 1.4f,
        )
    }
}
