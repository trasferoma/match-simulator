package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League

class NewLeagueFactory(
    private val factory: LeagueFactory,
    private val generateSeed: () -> Long,
) {

    fun create(start: LeagueStart): League =
        when (start) {
            LeagueStart.BUNDLED -> factory.bundled()
            LeagueStart.GENERATED -> createWithNewSeed()
        }

    private fun createWithNewSeed(): League {
        val seed = generateSeed()
        return factory.generated(seed)
    }
}
