package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import org.tasktelemetry.matchsimulator.android.theme.MatchColors
import org.tasktelemetry.matchsimulator.android.theme.MatchDimensions
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.narration.field.FieldPlayer
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint
import org.tasktelemetry.matchsimulator.narration.field.PitchScene

@Composable
fun FieldCanvas(frame: FieldFrame, modifier: Modifier = Modifier) {
    var from by remember { mutableStateOf(frame.scene) }
    var to by remember { mutableStateOf(frame.scene) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(frame) {
        from = to
        to = frame.scene
        moveTowardsTheNewScene(progress, frame.moveMillis)
    }
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val aspectRatio = PITCH_WIDTH_METERS / PITCH_LENGTH_METERS
    val canvasModifier = modifier.aspectRatio(aspectRatio)
    Canvas(modifier = canvasModifier) {
        val sketch = FieldSketch(from, to, progress.value)
        drawPitchMarkings(colors, dimensions)
        drawPlayers(sketch, colors, dimensions)
        drawBall(sketch, colors, dimensions)
    }
}

private suspend fun moveTowardsTheNewScene(progress: Animatable<Float, *>, moveMillis: Long) {
    if (moveMillis == 0L) {
        progress.snapTo(1f)
        return
    }
    val animation = tween<Float>(durationMillis = moveMillis.toInt(), easing = LinearEasing)
    progress.snapTo(0f)
    progress.animateTo(1f, animation)
}

private class FieldSketch(private val from: PitchScene, private val to: PitchScene, private val progress: Float) {

    val spots = to.players()

    private val ballHasArrived = progress >= 1f

    val holder: FieldPlayer? = (if (ballHasArrived) to else from).holder().orElse(null)

    fun positionOf(player: FieldPlayer): PitchPoint {
        val target = to.positionOf(player).orElseThrow()
        val start = from.positionOf(player).orElse(target)
        return between(start, target)
    }

    fun ballPosition(): PitchPoint = between(from.ball(), to.ball())

    private fun between(start: PitchPoint, end: PitchPoint): PitchPoint {
        val x = start.x() + (end.x() - start.x()) * progress
        val y = start.y() + (end.y() - start.y()) * progress
        val acrossTheField = x.coerceIn(0.0, 1.0)
        val alongTheField = y.coerceIn(0.0, 1.0)
        return PitchPoint(acrossTheField, alongTheField)
    }
}

private fun DrawScope.pixelsOf(point: PitchPoint): Offset {
    val pixelX = (point.x() * size.width).toFloat()
    val pixelY = ((1.0 - point.y()) * size.height).toFloat()
    return Offset(pixelX, pixelY)
}

private fun DrawScope.drawPlayers(sketch: FieldSketch, colors: MatchColors, dimensions: MatchDimensions) {
    val side = dimensions.fieldPlayerSize.toPx()
    val square = Size(side, side)
    val ringWidth = dimensions.fieldHolderRingWidth.toPx()
    val ring = Stroke(ringWidth)
    for (spot in sketch.spots) {
        val player = spot.player()
        val position = sketch.positionOf(player)
        val center = pixelsOf(position)
        val corner = Offset(center.x - side / 2, center.y - side / 2)
        val teamColor = if (player.side() == MatchSide.HOME) colors.fieldHome else colors.fieldAway
        drawRect(teamColor, corner, square)
        if (player == sketch.holder) {
            drawRect(colors.fieldHolderRing, corner, square, style = ring)
        }
    }
}

private fun DrawScope.drawBall(sketch: FieldSketch, colors: MatchColors, dimensions: MatchDimensions) {
    val ballPosition = sketch.ballPosition()
    val center = pixelsOf(ballPosition)
    val radius = dimensions.fieldBallSize.toPx() / 2
    drawCircle(colors.fieldBall, radius, center)
}
