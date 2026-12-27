package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League

class NewLeagueFactory(
    private val factory: LeagueFactory,
    private val generateSeed: () -> Long,
) {

    fun create(start: LeagueStart): League =
        when (start) {
            LeagueStart.BUNDLED -> bundledWithNewSeed()
            LeagueStart.GENERATED -> createWithNewSeed()
        }

    private fun bundledWithNewSeed(): League {
        val bundled = factory.bundled()
        val seed = generateSeed()
        return bundled.withSeed(seed)
    }

    private fun createWithNewSeed(): League {
        val seed = generateSeed()
        return factory.generated(seed)
    }
}
