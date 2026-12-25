package org.tasktelemetry.matchsimulator.android.selection

data class EnginePolicy(val imposed: MatchEngineChoice?) {

    val offersTheChoice: Boolean get() = imposed == null

    val leagueEngine: MatchEngineChoice get() = imposed ?: MatchEngineChoice.CURRENT

    fun appliedTo(choice: TeamChoice): TeamChoice {
        val engine = imposed ?: choice.engine
        return choice.withEngine(engine)
    }

    companion object {

        val APP = EnginePolicy(imposed = MatchEngineChoice.AGENTS)
    }
}
