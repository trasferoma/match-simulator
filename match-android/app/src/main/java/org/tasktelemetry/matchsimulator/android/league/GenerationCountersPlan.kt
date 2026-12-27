package org.tasktelemetry.matchsimulator.android.league

import kotlin.random.Random
import org.tasktelemetry.matchsimulator.league.past.PastProgress

class GenerationCountersPlan private constructor(val rows: List<List<Int>>) {

    companion object {

        private const val MIN_FINAL_VALUE = 45
        private const val MAX_FINAL_VALUE = 99
        private const val DECORATIVE_SEED = 1994L

        fun decorative(rows: Int, columns: Int): GenerationCountersPlan {
            val random = Random(DECORATIVE_SEED)
            val plannedRows = List(rows) { List(columns) { finalValueFrom(random) } }
            return GenerationCountersPlan(plannedRows)
        }

        private fun finalValueFrom(random: Random): Int = random.nextInt(MIN_FINAL_VALUE, MAX_FINAL_VALUE + 1)
    }
}

fun completedFraction(progress: PastProgress?): Float {
    if (progress == null) {
        return 0f
    }
    val currentSeasonFraction = progress.playedRounds().toFloat() / progress.roundCount()
    val completedSeasons = progress.seasonNumber() - 1 + currentSeasonFraction
    return completedSeasons / progress.seasonCount()
}

fun countedValue(finalValue: Int, fraction: Float): Int = (finalValue * fraction).toInt()
