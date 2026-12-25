package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import org.tasktelemetry.matchsimulator.android.theme.MatchColors
import org.tasktelemetry.matchsimulator.android.theme.MatchDimensions
import kotlin.math.acos

const val PITCH_LENGTH_METERS = 105f
const val PITCH_WIDTH_METERS = 68f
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

private class Markings(val color: Color, val stroke: Stroke, val metersX: Float, val metersY: Float)

fun DrawScope.drawPitchMarkings(colors: MatchColors, dimensions: MatchDimensions) {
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
