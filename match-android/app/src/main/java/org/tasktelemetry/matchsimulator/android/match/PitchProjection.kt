package org.tasktelemetry.matchsimulator.android.match

private const val MARGIN_BEHIND_GOAL_LINE_METERS = 3.5f
private const val VIEW_LENGTH_METERS = PITCH_LENGTH_METERS + 2 * MARGIN_BEHIND_GOAL_LINE_METERS

class PitchProjection(private val width: Float, private val height: Float) {

    private val pixelsPerMeterAlong = height / VIEW_LENGTH_METERS

    val goalLineInset: Float = lengthOf(MARGIN_BEHIND_GOAL_LINE_METERS)

    fun pixelX(across: Float): Float = (1f - across / PITCH_WIDTH_METERS) * width

    fun pixelY(along: Float): Float = height - goalLineInset - lengthOf(along)

    fun acrossAt(x: Float): Float = (1f - x / width) * PITCH_WIDTH_METERS

    fun alongAt(y: Float): Float = metersOf(height - goalLineInset - y)

    fun lengthOf(meters: Float): Float = meters * pixelsPerMeterAlong

    fun metersOf(pixels: Float): Float = pixels / pixelsPerMeterAlong

    companion object {

        const val ASPECT_RATIO = PITCH_WIDTH_METERS / VIEW_LENGTH_METERS
    }
}
