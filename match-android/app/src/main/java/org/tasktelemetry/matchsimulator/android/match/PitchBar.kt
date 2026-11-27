package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.narration.BallMark
import org.tasktelemetry.matchsimulator.narration.PitchView

@Composable
fun PitchBar(pitch: PitchView, moveMillis: Int) {
    val dimensions = MatchTheme.dimensions
    val shape = RoundedCornerShape(dimensions.cornerRadius)
    val moveAnimation = tween<Dp>(durationMillis = moveMillis, easing = LinearEasing)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensions.pitchHeight)
            .clip(shape),
    ) {
        val zoneWidth = maxWidth / PitchView.COLUMN_COUNT
        val ballStart by animateDpAsState(
            targetValue = zoneWidth * pitch.column() + (zoneWidth - dimensions.ballSize) / 2,
            animationSpec = moveAnimation,
            label = "ballPosition",
        )
        Zones()
        GoalPost(Alignment.CenterStart)
        GoalPost(Alignment.CenterEnd)
        val ballModifier = Modifier.align(Alignment.CenterStart).offset(x = ballStart)
        Ball(pitch.ball(), ballModifier)
    }
}

@Composable
private fun Zones() {
    val colors = MatchTheme.colors
    Row(modifier = Modifier.fillMaxSize()) {
        repeat(PitchView.COLUMN_COUNT) { zone ->
            val background = if (zone % 2 == 0) colors.pitch else colors.pitchAlternate
            Box(modifier = Modifier.weight(1f).fillMaxHeight().background(background)) {
                if (zone > 0) {
                    ZoneLine()
                }
            }
        }
    }
}

@Composable
private fun ZoneLine() {
    Box(
        modifier = Modifier
            .width(MatchTheme.dimensions.zoneLineWidth)
            .fillMaxHeight()
            .background(MatchTheme.colors.pitchLine),
    )
}

@Composable
private fun BoxScope.GoalPost(alignment: Alignment) {
    val dimensions = MatchTheme.dimensions
    Box(
        modifier = Modifier
            .align(alignment)
            .width(dimensions.goalPostWidth)
            .height(dimensions.goalPostHeight)
            .background(MatchTheme.colors.goalPost),
    )
}

@Composable
private fun Ball(mark: BallMark, modifier: Modifier) {
    val colors = MatchTheme.colors
    val symbol = stringResource(ballSymbolOf(mark))
    Box(
        modifier = modifier.size(MatchTheme.dimensions.ballSize).background(colors.ball, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            color = colors.onBall,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

private fun ballSymbolOf(mark: BallMark): Int = when (mark) {
    BallMark.MOVING_RIGHT -> R.string.ball_moving_right
    BallMark.MOVING_LEFT -> R.string.ball_moving_left
    BallMark.STOPPED -> R.string.ball_stopped
}
