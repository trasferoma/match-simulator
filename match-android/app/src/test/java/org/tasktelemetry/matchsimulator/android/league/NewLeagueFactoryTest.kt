package org.tasktelemetry.matchsimulator.android.league

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League

class NewLeagueFactoryTest {

    private val leagueFactory = LeagueFactory.standard()
    private val askedSeeds = mutableListOf<Long>()
    private val seedsToGive = ArrayDeque(listOf(SEED, OTHER_SEED))
    private val newLeagues = NewLeagueFactory(leagueFactory) { giveNextSeed() }

    @Test
    fun theBundledLeagueHasTheTeamsOfTheFactoryAndTheSeedOfTheGenerator() {
        val league = newLeagues.create(LeagueStart.BUNDLED)

        assertThat(league.seed()).isEqualTo(SEED)
        assertThat(teamNamesOf(league)).isEqualTo(teamNamesOf(leagueFactory.bundled()))
    }

    @Test
    fun everyBundledLeagueAsksANewSeedAndKeepsTheSameTeams() {
        val first = newLeagues.create(LeagueStart.BUNDLED)
        val second = newLeagues.create(LeagueStart.BUNDLED)

        assertThat(first.seed()).isEqualTo(SEED)
        assertThat(second.seed()).isEqualTo(OTHER_SEED)
        assertThat(teamNamesOf(second)).isEqualTo(teamNamesOf(first))
    }

    @Test
    fun aGeneratedLeagueUsesTheSeedOfTheGenerator() {
        val league = newLeagues.create(LeagueStart.GENERATED)

        assertThat(league.seed()).isEqualTo(SEED)
        assertThat(teamNamesOf(league)).isEqualTo(teamNamesOf(leagueFactory.generated(SEED)))
        assertThat(askedSeeds).containsExactly(SEED)
    }

    @Test
    fun everyGeneratedLeagueAsksANewSeed() {
        val first = newLeagues.create(LeagueStart.GENERATED)
        val second = newLeagues.create(LeagueStart.GENERATED)

        assertThat(askedSeeds).containsExactly(SEED, OTHER_SEED)
        assertThat(first.seed()).isEqualTo(SEED)
        assertThat(second.seed()).isEqualTo(OTHER_SEED)
        assertThat(teamNamesOf(second)).isNotEqualTo(teamNamesOf(first))
    }

    @Test
    fun aLeagueFromTheFactoryHasNoUserTeam() {
        val league = newLeagues.create(LeagueStart.GENERATED)

        assertThat(league.userTeam()).isEmpty()
    }

    private fun giveNextSeed(): Long {
        val seed = seedsToGive.removeFirst()
        askedSeeds.add(seed)
        return seed
    }

    private fun teamNamesOf(league: League): List<String> =
        league.groups().flatMap { group -> group.teamNames() }

    private companion object {
        const val SEED = 777L
        const val OTHER_SEED = 888L
    }
}
