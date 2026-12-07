package org.tasktelemetry.matchsimulator.android.league

private const val FILLED_STAR = "★"
private const val EMPTY_STAR = "☆"

internal fun starsOf(stars: Int, maxStars: Int): String {
    val filled = FILLED_STAR.repeat(stars)
    val empty = EMPTY_STAR.repeat(maxStars - stars)
    return filled + empty
}
