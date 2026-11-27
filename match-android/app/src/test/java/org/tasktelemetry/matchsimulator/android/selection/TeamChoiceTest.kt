package org.tasktelemetry.matchsimulator.android.selection

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.coach.squad.Squad

class TeamChoiceTest {

    private val valid = BundledTeam.Valid(ExampleTeams.HOME_FILE, ExampleTeams.home())
    private val other = BundledTeam.Valid(ExampleTeams.AWAY_FILE, ExampleTeams.away())
    private val invalid = BundledTeam.Invalid("broken.json", "not a team file")
    private val teams: List<BundledTeam> = listOf(invalid, valid, other)

    @Test
    fun theInitialChoiceIsTheFirstValidTeamOnBothSidesWithAnEmptySeed() {
        val choice = TeamChoice.initial(teams)

        assertThat(choice).isEqualTo(TeamChoice(valid.fileName, valid.fileName, ""))
    }

    @Test
    fun withoutValidTeamsTheInitialChoiceCannotPlay() {
        val choice = TeamChoice.initial(listOf(invalid))

        assertThat(choice.canPlayWith(listOf(invalid))).isFalse()
    }

    @Test
    fun anInvalidTeamCannotBePlayed() {
        val choice = TeamChoice(valid.fileName, invalid.fileName, "")

        assertThat(choice.canPlayWith(teams)).isFalse()
        assertThat(choice.requestFor(teams, 1L)).isNull()
    }

    @Test
    fun theSameTeamCanPlayOnBothSides() {
        val choice = TeamChoice.initial(teams)

        val request = choice.requestFor(teams, 42L)

        assertThat(request).isEqualTo(MatchRequest(valid, valid, 42L))
    }

    @Test
    fun theRequestFollowsTheChosenSidesAndTheSeed() {
        val choice = TeamChoice.initial(teams).withAway(other.fileName).withSeedText("5")

        val request = choice.requestFor(teams, 5L)

        assertThat(request).isEqualTo(MatchRequest(valid, other, 5L))
        assertThat(request!!.away.squad).isInstanceOf(Squad::class.java)
    }
}
