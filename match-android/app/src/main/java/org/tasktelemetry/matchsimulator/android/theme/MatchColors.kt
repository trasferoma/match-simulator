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
) {

    companion object {

        val light = MatchColors(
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
            lastLineBackground = Color(0xFFF1F7E3),
            mutedText = Color(0xFF69736D),
            invalidTeamText = Color(0xFFA3261B),
            suspensionBackground = Color(0xFFFBEEE9),
            selectedRowBackground = Color(0xFFE6EBE3),
            refusedReplyBackground = Color(0xFFFBEEE9),
        )
    }
}
