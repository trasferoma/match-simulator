package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.engine.MatchEngine
import org.tasktelemetry.matchsimulator.engine.SimulationEngine
import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig

enum class MatchEngineChoice {
    CURRENT,
    AGENTS,
    ;

    fun createEngine(): SimulationEngine {
        val rules = EngineConfig.defaults()
        return when (this) {
            CURRENT -> MatchEngine(rules)
            AGENTS -> agentEngine(rules)
        }
    }

    fun showsTheTopViewIn(viewMode: MatchViewMode): Boolean = this == AGENTS && viewMode != MatchViewMode.QUICK

    fun shownViewMode(preferred: MatchViewMode): MatchViewMode =
        if (showsTheTopViewIn(preferred)) MatchViewMode.FULL_MATCH else preferred

    private fun agentEngine(rules: EngineConfig): AgentMatchEngine {
        val config = AgentEngineConfig.defaults()
        return AgentMatchEngine(rules, config)
    }
}
