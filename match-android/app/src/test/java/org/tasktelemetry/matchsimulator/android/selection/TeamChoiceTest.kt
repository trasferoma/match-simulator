package org.tasktelemetry.matchsimulator.android.selection

import androidx.compose.runtime.saveable.SaverScope
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide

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
        val choice = TeamChoice.initial(teams).withEngine(MatchEngineChoice.CURRENT)

        val request = choice.requestFor(teams, 42L)

        assertThat(request).isEqualTo(MatchRequest(valid.squad, valid.squad, 42L))
    }

    @Test
    fun theRequestFollowsTheChosenSidesAndTheSeed() {
        val choice = TeamChoice.initial(teams).withAway(other.fileName).withSeedText("5").withEngine(MatchEngineChoice.CURRENT)

        val request = choice.requestFor(teams, 5L)

        assertThat(request).isEqualTo(MatchRequest(valid.squad, other.squad, 5L))
        assertThat(request!!.away).isInstanceOf(Squad::class.java)
    }

    @Test
    fun noTeamIsControlledByDefault() {
        val choice = TeamChoice.initial(teams)

        assertThat(choice.controlledSide).isNull()
        assertThat(choice.requestFor(teams, 1L)!!.controlledSide).isNull()
    }

    @Test
    fun theRequestCarriesTheControlledSide() {
        val choice = TeamChoice.initial(teams).withControlledSide(MatchSide.AWAY).withEngine(MatchEngineChoice.CURRENT)

        val request = choice.requestFor(teams, 5L)

        assertThat(request).isEqualTo(MatchRequest(valid.squad, valid.squad, 5L, MatchSide.AWAY))
    }

    @Test
    fun theControlledSideSurvivesChangingTeamsAndSeed() {
        val choice = TeamChoice.initial(teams).withControlledSide(MatchSide.HOME)

        val changed = choice.withAway(other.fileName).withSeedText("9")

        assertThat(changed.controlledSide).isEqualTo(MatchSide.HOME)
    }

    @Test
    fun theControlledSideIsSavedAndRestored() {
        val allowEverything = SaverScope { true }
        listOf(null, MatchSide.HOME, MatchSide.AWAY).forEach { side ->
            val choice = TeamChoice.initial(teams).withControlledSide(side)

            val saved = with(TeamChoice.Saver) { allowEverything.save(choice) }

            assertThat(saved?.let(TeamChoice.Saver::restore)).isEqualTo(choice)
        }
    }

    @Test
    fun theHighlightsViewIsTheDefaultAndTheRequestCarriesIt() {
        val choice = TeamChoice.initial(teams).withEngine(MatchEngineChoice.CURRENT)

        assertThat(choice.viewMode).isEqualTo(MatchViewMode.HIGHLIGHTS)
        assertThat(choice.requestFor(teams, 1L)!!.viewMode).isEqualTo(MatchViewMode.HIGHLIGHTS)
    }

    @Test
    fun theRequestCarriesTheChosenViewMode() {
        val choice = TeamChoice.initial(teams).withViewMode(MatchViewMode.FULL_MATCH).withEngine(MatchEngineChoice.CURRENT)

        val request = choice.requestFor(teams, 5L)

        assertThat(request).isEqualTo(MatchRequest(valid.squad, valid.squad, 5L, null, MatchViewMode.FULL_MATCH))
    }

    @Test
    fun theViewModeSurvivesChangingTeamsSeedAndControlledSide() {
        val choice = TeamChoice.initial(teams).withViewMode(MatchViewMode.FULL_MATCH)

        val changed = choice.withAway(other.fileName).withSeedText("9").withControlledSide(MatchSide.HOME)

        assertThat(changed.viewMode).isEqualTo(MatchViewMode.FULL_MATCH)
    }

    @Test
    fun theViewModeIsSavedAndRestoredTogetherWithTheOtherValues() {
        val allowEverything = SaverScope { true }
        MatchViewMode.entries.forEach { mode ->
            val choice = TeamChoice.initial(teams).withControlledSide(MatchSide.AWAY).withViewMode(mode)

            val saved = with(TeamChoice.Saver) { allowEverything.save(choice) }

            assertThat(saved as List<*>).hasSize(6)
            assertThat(saved?.let(TeamChoice.Saver::restore)).isEqualTo(choice)
        }
    }

    @Test
    fun theQuickViewWithoutAGuidedTeamCannotPlay() {
        val choice = TeamChoice.initial(teams).withViewMode(MatchViewMode.QUICK).withEngine(MatchEngineChoice.CURRENT)

        assertThat(choice.controlledSide).isNull()
        assertThat(choice.canPlayWith(teams)).isFalse()
    }

    @Test
    fun theQuickViewWithAGuidedTeamCanPlay() {
        MatchSide.entries.forEach { side ->
            val choice = TeamChoice.initial(teams).withViewMode(MatchViewMode.QUICK).withControlledSide(side).withEngine(MatchEngineChoice.CURRENT)

            assertThat(choice.canPlayWith(teams)).isTrue()
        }
    }

    @Test
    fun theOtherViewsCanPlayWithoutAGuidedTeam() {
        listOf(MatchViewMode.HIGHLIGHTS, MatchViewMode.FULL_MATCH).forEach { mode ->
            val choice = TeamChoice.initial(teams).withViewMode(mode).withEngine(MatchEngineChoice.CURRENT)

            assertThat(choice.canPlayWith(teams)).isTrue()
        }
    }

    @Test
    fun theQuickViewStillNeedsValidTeamsEvenWithAGuidedTeam() {
        val choice = TeamChoice(valid.fileName, invalid.fileName, "", MatchSide.HOME, MatchViewMode.QUICK).withEngine(MatchEngineChoice.CURRENT)

        assertThat(choice.canPlayWith(teams)).isFalse()
    }

    @Test
    fun withoutAControlledSideThereIsNoGuidedTeam() {
        val choice = TeamChoice.initial(teams)

        assertThat(choice.guidedTeam(teams)).isNull()
    }

    @Test
    fun theGuidedTeamIsTheSquadOnTheControlledSide() {
        val choice = TeamChoice.initial(teams).withAway(other.fileName)

        assertThat(choice.withControlledSide(MatchSide.HOME).guidedTeam(teams))
            .isEqualTo(GuidedTeam(valid.squad, MatchSide.HOME))
        assertThat(choice.withControlledSide(MatchSide.AWAY).guidedTeam(teams))
            .isEqualTo(GuidedTeam(other.squad, MatchSide.AWAY))
    }

    @Test
    fun anInvalidTeamOnTheControlledSideIsNotGuided() {
        val choice = TeamChoice(valid.fileName, invalid.fileName, "", MatchSide.AWAY)

        assertThat(choice.guidedTeam(teams)).isNull()
    }

    @Test
    fun theRequestCarriesTheGivenSelections() {
        val choice = TeamChoice.initial(teams).withControlledSide(MatchSide.HOME)
        val unavailable = valid.squad.players().take(1)
        val chosen = MatchSelections(SideSelection.of(unavailable), SideSelection.free())

        val request = choice.requestFor(teams, 5L, chosen)

        assertThat(request!!.selections).isEqualTo(chosen)
    }

    @Test
    fun theInitialChoiceStartsFromTheRememberedViewMode() {
        val choice = TeamChoice.initial(teams, MatchViewMode.FULL_MATCH)

        assertThat(choice.viewMode).isEqualTo(MatchViewMode.FULL_MATCH)
        assertThat(choice.controlledSide).isNull()
    }

    @Test
    fun aRememberedQuickViewModeWithoutAGuidedTeamStillCannotPlay() {
        val choice = TeamChoice.initial(teams, MatchViewMode.QUICK).withEngine(MatchEngineChoice.CURRENT)

        assertThat(choice.canPlayWith(teams)).isFalse()
    }

    @Test
    fun theFriendlyAndTheLeagueShareTheSameRememberedViewMode() {
        val preference = InMemoryViewModePreference()
        preference.write(MatchViewMode.QUICK)

        val choice = TeamChoice.initial(teams, preference.read())

        assertThat(choice.viewMode).isEqualTo(preference.read())
    }

    @Test
    fun theNewEngineIsChosenAtTheStartAndShowsTheWholeMatchKeepingTheViewForTheCurrentOne() {
        val choice = TeamChoice.initial(teams).withViewMode(MatchViewMode.HIGHLIGHTS)

        val request = choice.requestFor(teams, 1L)!!

        assertThat(request.engine).isEqualTo(MatchEngineChoice.AGENTS)
        assertThat(request.viewMode).isEqualTo(MatchViewMode.FULL_MATCH)
        assertThat(request.format).isEqualTo(MatchFormat.REGULAR)
        assertThat(choice.viewMode).isEqualTo(MatchViewMode.HIGHLIGHTS)
    }

    @Test
    fun aRememberedQuickViewDoesNotStopTheNewEngineFromPlayingWithoutAGuidedTeam() {
        val choice = TeamChoice.initial(teams, MatchViewMode.QUICK)

        assertThat(choice.canPlayWith(teams)).isTrue()
    }

    @Test
    fun theChosenEngineIsSavedAndRestored() {
        val allowEverything = SaverScope { true }
        MatchEngineChoice.entries.forEach { engine ->
            val choice = TeamChoice.initial(teams).withEngine(engine)

            val saved = with(TeamChoice.Saver) { allowEverything.save(choice) }

            assertThat(saved?.let(TeamChoice.Saver::restore)).isEqualTo(choice)
        }
    }
}
