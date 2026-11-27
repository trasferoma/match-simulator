package org.tasktelemetry.matchsimulator.android.selection

sealed interface SeedChoice {

    data class Accepted(val seed: Long) : SeedChoice

    data object Rejected : SeedChoice
}
