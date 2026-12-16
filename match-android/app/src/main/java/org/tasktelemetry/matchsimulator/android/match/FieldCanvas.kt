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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import org.tasktelemetry.matchsimulator.android.theme.MatchColors
import org.tasktelemetry.matchsimulator.android.theme.MatchDimensions
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.narration.field.FieldPlayer
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint
import org.tasktelemetry.matchsimulator.narration.field.PitchScene
import kotlin.math.acos

private const val PITCH_LENGTH_METERS = 105f
private const val PITCH_WIDTH_METERS = 68f
private const val PENALTY_AREA_DEPTH_METERS = 16.5f
private const val PENALTY_AREA_WIDTH_METERS = 40.32f
private const val GOAL_AREA_DEPTH_METERS = 5.5f
private const val GOAL_AREA_WIDTH_METERS = 18.32f
private const val CENTER_CIRCLE_RADIUS_METERS = 9.15f
private const val PENALTY_SPOT_DISTANCE_METERS = 11f
private const val PENALTY_ARC_RADIUS_METERS = 9.15f
private const val ARC_POINTING_DOWN_DEGREES = 90f
private const val ARC_POINTING_UP_DEGREES = 270f
private const val STRIPE_COUNT = 10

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

private class Markings(val color: Color, val stroke: Stroke, val metersX: Float, val metersY: Float)

private fun DrawScope.drawPitchMarkings(colors: MatchColors, dimensions: MatchDimensions) {
    val markings = markingsOf(colors, dimensions)
    drawStripes(colors)
    drawOutline(markings)
    drawHalfwayLine(markings)
    drawCenterCircle(markings)
    drawAreasAtGoal(markings, atTop = true)
    drawAreasAtGoal(markings, atTop = false)
    drawPenaltyMarksAtGoal(markings, atTop = true)
    drawPenaltyMarksAtGoal(markings, atTop = false)
}

private fun DrawScope.markingsOf(colors: MatchColors, dimensions: MatchDimensions): Markings {
    val lineWidth = dimensions.fieldLineWidth.toPx()
    val stroke = Stroke(lineWidth)
    val metersX = size.width / PITCH_WIDTH_METERS
    val metersY = size.height / PITCH_LENGTH_METERS
    return Markings(colors.pitchLine, stroke, metersX, metersY)
}

private fun DrawScope.drawOutline(markings: Markings) {
    drawRect(markings.color, Offset.Zero, size, style = markings.stroke)
}

private fun DrawScope.drawCenterCircle(markings: Markings) {
    val radius = CENTER_CIRCLE_RADIUS_METERS * markings.metersY
    drawCircle(markings.color, radius, center, style = markings.stroke)
}

private fun DrawScope.drawStripes(colors: MatchColors) {
    val stripeHeight = size.height / STRIPE_COUNT
    repeat(STRIPE_COUNT) { stripe ->
        val color = if (stripe % 2 == 0) colors.pitch else colors.pitchAlternate
        drawRect(color, Offset(0f, stripe * stripeHeight), Size(size.width, stripeHeight))
    }
}

private fun DrawScope.drawHalfwayLine(markings: Markings) {
    val start = Offset(0f, size.height / 2)
    val end = Offset(size.width, size.height / 2)
    drawLine(markings.color, start, end, markings.stroke.width)
}

private fun DrawScope.drawAreasAtGoal(markings: Markings, atTop: Boolean) {
    drawAreaAtGoal(markings, PENALTY_AREA_WIDTH_METERS, PENALTY_AREA_DEPTH_METERS, atTop)
    drawAreaAtGoal(markings, GOAL_AREA_WIDTH_METERS, GOAL_AREA_DEPTH_METERS, atTop)
}

private fun DrawScope.drawAreaAtGoal(markings: Markings, widthMeters: Float, depthMeters: Float, atTop: Boolean) {
    val area = Size(widthMeters * markings.metersX, depthMeters * markings.metersY)
    val left = (size.width - area.width) / 2
    val top = if (atTop) 0f else size.height - area.height
    drawRect(markings.color, Offset(left, top), area, style = markings.stroke)
}

private fun DrawScope.drawPenaltyMarksAtGoal(markings: Markings, atTop: Boolean) {
    val spot = penaltySpotOf(markings, atTop)
    drawCircle(markings.color, markings.stroke.width, spot)
    drawPenaltyArc(markings, spot, atTop)
}

private fun DrawScope.penaltySpotOf(markings: Markings, atTop: Boolean): Offset {
    val distanceFromGoalLine = PENALTY_SPOT_DISTANCE_METERS * markings.metersY
    val spotY = if (atTop) distanceFromGoalLine else size.height - distanceFromGoalLine
    return Offset(size.width / 2, spotY)
}

private fun DrawScope.drawPenaltyArc(markings: Markings, spot: Offset, atTop: Boolean) {
    val radius = PENALTY_ARC_RADIUS_METERS * markings.metersY
    val halfSweep = penaltyArcHalfSweepDegrees()
    val middleOfTheArc = if (atTop) ARC_POINTING_DOWN_DEGREES else ARC_POINTING_UP_DEGREES
    val topLeft = Offset(spot.x - radius, spot.y - radius)
    val box = Size(radius * 2, radius * 2)
    drawArc(markings.color, middleOfTheArc - halfSweep, halfSweep * 2, false, topLeft, box, style = markings.stroke)
}

private fun penaltyArcHalfSweepDegrees(): Float {
    val spotToAreaEdgeMeters = PENALTY_AREA_DEPTH_METERS - PENALTY_SPOT_DISTANCE_METERS
    val cosine = spotToAreaEdgeMeters / PENALTY_ARC_RADIUS_METERS
    return Math.toDegrees(acos(cosine.toDouble())).toFloat()
}
