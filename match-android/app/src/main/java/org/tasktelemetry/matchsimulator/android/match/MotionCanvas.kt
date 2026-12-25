package org.tasktelemetry.matchsimulator.android.match

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import org.tasktelemetry.matchsimulator.android.theme.MatchColors
import org.tasktelemetry.matchsimulator.android.theme.MatchDimensions
import org.tasktelemetry.matchsimulator.android.theme.MatchTheme
import org.tasktelemetry.matchsimulator.engine.MatchSide

private const val MAX_FRAME_GAP_NANOS = 100_000_000L
private const val BALL_LIFT_PER_METER_OF_HEIGHT = 0.5f

@Composable
fun MotionCanvas(motion: MotionPlayer, modifier: Modifier = Modifier) {
    LaunchedEffect(motion) { driveTheClock(motion) }
    val colors = MatchTheme.colors
    val dimensions = MatchTheme.dimensions
    val brush = rememberPitchBrush(colors, dimensions)
    val label = rememberFollowedLabel(motion.followed.current)
    val touchRadius = with(LocalDensity.current) { dimensions.topViewTouchRadius.toPx() }
    val pitchModifier = modifier
        .aspectRatio(PitchProjection.ASPECT_RATIO)
        .pointerInput(motion) {
            detectTapGestures { tapped ->
                val width = size.width.toFloat()
                val height = size.height.toFloat()
                val projection = PitchProjection(width, height)
                val along = projection.alongAt(tapped.y)
                val across = projection.acrossAt(tapped.x)
                val reach = projection.metersOf(touchRadius)
                motion.tap(along, across, reach)
            }
        }
    Box(modifier = pitchModifier) {
        PitchLayer(colors, dimensions)
        ActionLayer(motion, brush, label)
    }
}

@Composable
private fun PitchLayer(colors: MatchColors, dimensions: MatchDimensions) {
    val ownLayer = Modifier.fillMaxSize().graphicsLayer()
    Canvas(modifier = ownLayer) {
        drawPitchWithGoals(colors, dimensions)
    }
}

private fun DrawScope.drawPitchWithGoals(colors: MatchColors, dimensions: MatchDimensions) {
    val projection = PitchProjection(size.width, size.height)
    drawMargins(colors)
    drawPitchBetweenTheGoalLines(projection, colors, dimensions)
    drawGoals(projection, colors, dimensions)
}

private fun DrawScope.drawMargins(colors: MatchColors) {
    drawRect(colors.pitchAlternate)
}

private fun DrawScope.drawPitchBetweenTheGoalLines(
    projection: PitchProjection,
    colors: MatchColors,
    dimensions: MatchDimensions,
) {
    inset(vertical = projection.goalLineInset) {
        drawPitchMarkings(colors, dimensions)
    }
}

@Composable
private fun ActionLayer(motion: MotionPlayer, brush: PitchBrush, label: TextLayoutResult?) {
    val ownLayer = Modifier.fillMaxSize().graphicsLayer()
    val actionModifier = ownLayer.drawWithCache {
        val projection = PitchProjection(size.width, size.height)
        onDrawBehind {
            drawAction(motion, projection, brush, label)
        }
    }
    Spacer(modifier = actionModifier)
}

private fun DrawScope.drawAction(
    motion: MotionPlayer,
    projection: PitchProjection,
    brush: PitchBrush,
    label: TextLayoutResult?,
) {
    val picture = motion.picture
    if (picture.revision == 0) {
        return
    }
    drawPlayers(picture, projection, brush)
    drawFollowedRing(picture, motion.followed.current, projection, brush)
    drawBall(picture, projection, brush)
    drawFollowedName(picture, motion.followed.current, label, projection, brush)
}

private suspend fun driveTheClock(motion: MotionPlayer) {
    var previousNanos = withFrameNanos { it }
    val tick: (Long) -> Unit = { nowNanos ->
        val elapsedNanos = (nowNanos - previousNanos).coerceAtMost(MAX_FRAME_GAP_NANOS)
        previousNanos = nowNanos
        motion.advance(elapsedNanos)
    }
    while (true) {
        withFrameNanos(tick)
    }
}

private class PitchBrush(
    val colors: MatchColors,
    val playerSide: Float,
    val ballRadius: Float,
    val followedRadius: Float,
    val labelPadding: Float,
    val holderRing: Stroke,
    val followedRing: Stroke,
)

@Composable
private fun rememberPitchBrush(colors: MatchColors, dimensions: MatchDimensions): PitchBrush {
    val density = LocalDensity.current
    return remember(colors, dimensions, density) {
        with(density) {
            val playerSide = dimensions.topViewPlayerSize.toPx()
            val ballRadius = dimensions.fieldBallSize.toPx() / 2
            val followedRadius = dimensions.topViewFollowedRadius.toPx()
            val labelPadding = dimensions.smallSpacing.toPx()
            val holderWidth = dimensions.fieldHolderRingWidth.toPx()
            val followedWidth = dimensions.topViewFollowedRingWidth.toPx()
            val holderRing = Stroke(holderWidth)
            val followedRing = Stroke(followedWidth)
            PitchBrush(colors, playerSide, ballRadius, followedRadius, labelPadding, holderRing, followedRing)
        }
    }
}

@Composable
private fun rememberFollowedLabel(followed: PlayerTag?): TextLayoutResult? {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = MatchTheme.colors.bodyText)
    return remember(followed, style) {
        val name = followed?.player?.name() ?: return@remember null
        measurer.measure(name, style)
    }
}

private fun DrawScope.drawPlayers(picture: PitchPicture, projection: PitchProjection, brush: PitchBrush) {
    val side = brush.playerSide
    val square = Size(side, side)
    for (slot in 0 until picture.playerCount) {
        val centerX = projection.pixelX(picture.acrossAt(slot))
        val centerY = projection.pixelY(picture.alongAt(slot))
        val corner = Offset(centerX - side / 2, centerY - side / 2)
        val isHome = picture.sideAt(slot) == MatchSide.HOME
        val teamColor = if (isHome) brush.colors.fieldHome else brush.colors.fieldAway
        drawRect(teamColor, corner, square)
        if (slot == picture.carrierSlot) {
            drawRect(brush.colors.fieldHolderRing, corner, square, style = brush.holderRing)
        }
    }
}

private fun DrawScope.drawFollowedRing(
    picture: PitchPicture,
    followed: PlayerTag?,
    projection: PitchProjection,
    brush: PitchBrush,
) {
    val slot = slotOfFollowed(picture, followed)
    if (slot == NO_SLOT) {
        return
    }
    val centerX = projection.pixelX(picture.acrossAt(slot))
    val centerY = projection.pixelY(picture.alongAt(slot))
    val center = Offset(centerX, centerY)
    drawCircle(brush.colors.followedRing, brush.followedRadius, center, style = brush.followedRing)
}

private fun DrawScope.drawBall(picture: PitchPicture, projection: PitchProjection, brush: PitchBrush) {
    val groundX = projection.pixelX(picture.ballAcross)
    val groundY = projection.pixelY(picture.ballAlong)
    val ground = Offset(groundX, groundY)
    drawCircle(brush.colors.ballShadow, brush.ballRadius, ground)
    val lift = projection.lengthOf(picture.ballHeight * BALL_LIFT_PER_METER_OF_HEIGHT)
    val lifted = Offset(groundX, groundY - lift)
    val radius = brush.ballRadius * BallScale.of(picture.ballHeight)
    drawCircle(brush.colors.fieldBall, radius, lifted)
}

private fun DrawScope.drawFollowedName(
    picture: PitchPicture,
    followed: PlayerTag?,
    label: TextLayoutResult?,
    projection: PitchProjection,
    brush: PitchBrush,
) {
    val slot = slotOfFollowed(picture, followed)
    if (slot == NO_SLOT || label == null) {
        return
    }
    val width = label.size.width + brush.labelPadding * 2
    val height = label.size.height.toFloat()
    val centerX = projection.pixelX(picture.acrossAt(slot))
    val centerY = projection.pixelY(picture.alongAt(slot))
    val rightmost = (size.width - width).coerceAtLeast(0f)
    val left = (centerX - width / 2).coerceIn(0f, rightmost)
    val above = centerY - brush.followedRadius - height
    val top = if (above >= 0f) above else centerY + brush.followedRadius
    val boxCorner = Offset(left, top)
    val box = Size(width, height)
    val rounding = CornerRadius(brush.labelPadding, brush.labelPadding)
    drawRoundRect(brush.colors.overlayBackground, boxCorner, box, rounding)
    val textCorner = Offset(left + brush.labelPadding, top)
    drawText(label, topLeft = textCorner)
}

private fun slotOfFollowed(picture: PitchPicture, followed: PlayerTag?): Int {
    if (followed == null) {
        return NO_SLOT
    }
    return picture.slotOf(followed.player, followed.side)
}
