package org.tasktelemetry.matchsimulator.android.match

private const val HEAD_HEIGHT_METERS = 1.8f
private const val FULL_SCALE_HEIGHT_METERS = 4.2f
private const val LARGEST_SCALE = 1.8f

object BallScale {

    fun of(heightMeters: Float): Float {
        val aboveTheHeads = heightMeters - HEAD_HEIGHT_METERS
        val growingRange = FULL_SCALE_HEIGHT_METERS - HEAD_HEIGHT_METERS
        val share = (aboveTheHeads / growingRange).coerceIn(0f, 1f)
        return 1f + share * (LARGEST_SCALE - 1f)
    }
}
