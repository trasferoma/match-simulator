package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class MatchColors(
    val pitch: Color,
    val pitchAlternate: Color,
    val pitchLine: Color,
    val ball: Color,
    val onBall: Color,
    val goalPost: Color,
    val fieldHome: Color,
    val fieldAway: Color,
    val fieldBall: Color,
    val fieldHolderRing: Color,
    val lastLineBackground: Color,
    val mutedText: Color,
    val invalidTeamText: Color,
    val suspensionBackground: Color,
    val selectedRowBackground: Color,
    val refusedReplyBackground: Color,
    val screenBackground: Color,
    val tile: Color,
    val tileHighlight: Color,
    val tileShade: Color,
    val tileText: Color,
    val tileTextShadow: Color,
    val tileDisabled: Color,
    val tileDisabledText: Color,
    val bodyText: Color,
    val errorText: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val overlayBackground: Color,
) {

    companion object {

        val retro = MatchColors(
            pitch = Color(0xFF2F7D4A),
            pitchAlternate = Color(0xFF276A3E),
            pitchLine = Color(0x59FFFFFF),
            ball = Color(0xFFC8F169),
            onBall = Color(0xFF1D2320),
            goalPost = Color(0xD9FFFFFF),
            fieldHome = Color(0xFF2B6CC4),
            fieldAway = Color(0xFFD14B3F),
            fieldBall = Color(0xFFFFFFFF),
            fieldHolderRing = Color(0xFFFFE066),
            lastLineBackground = Color(0xFF1E2A1E),
            mutedText = Color(0xFFA8A8B8),
            invalidTeamText = Color(0xFFFF8A80),
            suspensionBackground = Color(0xFF3A1E1E),
            selectedRowBackground = Color(0xFF2A2A3A),
            refusedReplyBackground = Color(0xFF3A1E1E),
            screenBackground = Color(0xFF000000),
            tile = Color(0xFF1C1CD8),
            tileHighlight = Color(0xFF4B4BFF),
            tileShade = Color(0xFF0A0A8C),
            tileText = Color(0xFFF5C542),
            tileTextShadow = Color(0xFF000000),
            tileDisabled = Color(0xFF2B2B66),
            tileDisabledText = Color(0xFF9A9AB8),
            bodyText = Color(0xFFF2F2F2),
            errorText = Color(0xFFFF6B5B),
            secondary = Color(0xFF8FA8FF),
            onSecondary = Color(0xFF000000),
            secondaryContainer = Color(0xFF1C1C5A),
            overlayBackground = Color(0xFF14143C),
        )
    }
}
