package org.tasktelemetry.matchsimulator.android.league

import kotlin.random.Random

data class CounterPlan(val finalValue: Int, val durationMillis: Int)

class GenerationCountersPlan private constructor(val rows: List<List<CounterPlan>>) {

    val longestDurationMillis: Int = rows.flatten().maxOf { counter -> counter.durationMillis }

    companion object {

        const val SERIES = 3
        const val COLUMNS = 4
        const val MIN_FINAL_VALUE = 45
        const val MAX_FINAL_VALUE = 99
        const val MIN_DURATION_MILLIS = 1_200
        const val MAX_DURATION_MILLIS = 2_500

        private const val DECORATIVE_SEED = 1994L

        fun decorative(rows: Int = SERIES, columns: Int = COLUMNS, seed: Long = DECORATIVE_SEED): GenerationCountersPlan {
            val random = Random(seed)
            val plannedRows = List(rows) { List(columns) { counterOf(random) } }
            return GenerationCountersPlan(plannedRows)
        }

        private fun counterOf(random: Random): CounterPlan {
            val finalValue = random.nextInt(MIN_FINAL_VALUE, MAX_FINAL_VALUE + 1)
            val durationMillis = random.nextInt(MIN_DURATION_MILLIS, MAX_DURATION_MILLIS + 1)
            return CounterPlan(finalValue, durationMillis)
        }
    }
}
