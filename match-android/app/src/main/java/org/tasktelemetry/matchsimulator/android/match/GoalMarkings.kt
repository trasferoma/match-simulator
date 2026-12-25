package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import org.tasktelemetry.matchsimulator.android.theme.MatchColors
import org.tasktelemetry.matchsimulator.android.theme.MatchDimensions

private const val GOAL_WIDTH_METERS = 7.32f
private const val GOAL_DEPTH_METERS = 2f
private const val NET_COLUMNS = 6
private const val NET_ROWS = 2

private class GoalBrush(val colors: MatchColors, val frame: Stroke, val netWidth: Float)

private class GoalMouth(val leftPostX: Float, val rightPostX: Float)

fun DrawScope.drawGoals(projection: PitchProjection, colors: MatchColors, dimensions: MatchDimensions) {
    val brush = goalBrushOf(colors, dimensions)
    val mouth = goalMouthOf(projection)
    drawTopGoal(brush, mouth, projection)
    drawBottomGoal(brush, mouth, projection)
}

private fun DrawScope.goalBrushOf(colors: MatchColors, dimensions: MatchDimensions): GoalBrush {
    val frameWidth = dimensions.topViewGoalFrameWidth.toPx()
    val frame = Stroke(frameWidth)
    val netWidth = dimensions.fieldLineWidth.toPx()
    return GoalBrush(colors, frame, netWidth)
}

private fun goalMouthOf(projection: PitchProjection): GoalMouth {
    val leftPostX = projection.pixelX((PITCH_WIDTH_METERS + GOAL_WIDTH_METERS) / 2)
    val rightPostX = projection.pixelX((PITCH_WIDTH_METERS - GOAL_WIDTH_METERS) / 2)
    return GoalMouth(leftPostX, rightPostX)
}

private fun DrawScope.drawTopGoal(brush: GoalBrush, mouth: GoalMouth, projection: PitchProjection) {
    val depth = projection.lengthOf(GOAL_DEPTH_METERS)
    val goalLine = projection.pixelY(PITCH_LENGTH_METERS)
    drawGoal(brush, mouth, goalLine - depth, depth)
    drawPosts(brush, mouth, goalLine)
}

private fun DrawScope.drawBottomGoal(brush: GoalBrush, mouth: GoalMouth, projection: PitchProjection) {
    val depth = projection.lengthOf(GOAL_DEPTH_METERS)
    val goalLine = projection.pixelY(0f)
    drawGoal(brush, mouth, goalLine, depth)
    drawPosts(brush, mouth, goalLine)
}

private fun DrawScope.drawGoal(brush: GoalBrush, mouth: GoalMouth, top: Float, depth: Float) {
    val corner = Offset(mouth.leftPostX, top)
    val box = Size(mouth.rightPostX - mouth.leftPostX, depth)
    drawNet(brush, corner, box)
    drawRect(brush.colors.goalPost, corner, box, style = brush.frame)
}

private fun DrawScope.drawNet(brush: GoalBrush, corner: Offset, box: Size) {
    val columnWidth = box.width / NET_COLUMNS
    val rowHeight = box.height / NET_ROWS
    for (column in 1 until NET_COLUMNS) {
        val x = corner.x + column * columnWidth
        val start = Offset(x, corner.y)
        val end = Offset(x, corner.y + box.height)
        drawLine(brush.colors.goalNet, start, end, brush.netWidth)
    }
    for (row in 1 until NET_ROWS) {
        val y = corner.y + row * rowHeight
        val start = Offset(corner.x, y)
        val end = Offset(corner.x + box.width, y)
        drawLine(brush.colors.goalNet, start, end, brush.netWidth)
    }
}

private fun DrawScope.drawPosts(brush: GoalBrush, mouth: GoalMouth, goalLine: Float) {
    val leftFoot = Offset(mouth.leftPostX, goalLine)
    val rightFoot = Offset(mouth.rightPostX, goalLine)
    drawPost(brush, leftFoot)
    drawPost(brush, rightFoot)
}

private fun DrawScope.drawPost(brush: GoalBrush, center: Offset) {
    val side = brush.frame.width * 2
    val corner = Offset(center.x - side / 2, center.y - side / 2)
    val square = Size(side, side)
    drawRect(brush.colors.goalPost, corner, square)
}
