package org.tasktelemetry.matchsimulator.android.selection

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class EnginePolicyTest {

    private val choiceOfTheCurrentEngine = TeamChoice("home", "away", "").withEngine(MatchEngineChoice.CURRENT)

    @Test
    fun anImposedEngineIsPlayedEverywhereWithoutOfferingTheChoice() {
        val policy = EnginePolicy(MatchEngineChoice.AGENTS)

        val friendly = policy.appliedTo(choiceOfTheCurrentEngine)

        assertThat(friendly.engine).isEqualTo(MatchEngineChoice.AGENTS)
        assertThat(policy.leagueEngine).isEqualTo(MatchEngineChoice.AGENTS)
        assertThat(policy.offersTheChoice).isFalse()
    }

    @Test
    fun withoutAnImpositionTheFriendlyKeepsItsChoiceAndTheLeagueTheCurrentEngine() {
        val policy = EnginePolicy(null)

        val friendly = policy.appliedTo(choiceOfTheCurrentEngine.withEngine(MatchEngineChoice.AGENTS))

        assertThat(friendly.engine).isEqualTo(MatchEngineChoice.AGENTS)
        assertThat(policy.leagueEngine).isEqualTo(MatchEngineChoice.CURRENT)
        assertThat(policy.offersTheChoice).isTrue()
    }

    @Test
    fun theNewEngineTurnsTheScrollingViewsIntoTheWholeMatchAndKeepsTheQuickOne() {
        val preferred = listOf(MatchViewMode.HIGHLIGHTS, MatchViewMode.FULL_MATCH, MatchViewMode.QUICK)

        val shown = preferred.map { MatchEngineChoice.AGENTS.shownViewMode(it) }

        assertThat(shown).containsExactly(MatchViewMode.FULL_MATCH, MatchViewMode.FULL_MATCH, MatchViewMode.QUICK)
    }
}
