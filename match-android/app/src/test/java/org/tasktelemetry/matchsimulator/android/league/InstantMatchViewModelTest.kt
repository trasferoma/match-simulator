package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.InstantResult
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchRatingsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Preparing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundFailed
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.MatchResult
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val WAIT_SECONDS = 20L
private const val SEED = 12345L

private val sharedLeagueFactory: LeagueFactory by lazy { LeagueFactory.standard() }

private fun freshSeasonOfTheBundledLeague(): Season {
    val bundledLeague = sharedLeagueFactory.bundled()
    val userTeam = bundledLeague.groups().first().teamNames().first()
    val leagueWithUser = bundledLeague.withUserTeam(userTeam)
    val season = Season.started(leagueWithUser)
    val userSquad = bundledLeague.teamNamed(userTeam).squad()
    val confirmedLineup = NaturalLineups.draftFor(userSquad)
    season.confirmUserLineup(confirmedLineup, emptyList())
    return season
}

private fun closeRoundWithoutGoals(season: Season) {
    val round = season.nextRound()
    val fixtures = season.league().groups().flatMap { group -> group.calendar().fixturesOf(round) }
    val results = fixtures.map { fixture -> MatchResult(round, fixture.home(), fixture.away(), 0, 0) }
    season.closeRound(results)
}

private fun seasonWaitingForTheCupTurnOf(userTeam: String): Season {
    val bundledLeague = sharedLeagueFactory.bundled()
    val season = Season.started(bundledLeague.withUserTeam(userTeam))
    val userSquad = bundledLeague.teamNamed(userTeam).squad()
    season.confirmUserLineup(NaturalLineups.draftFor(userSquad), emptyList())
    while (season.pendingCupTurn().isEmpty) {
        closeRoundWithoutGoals(season)
    }
    return season
}

private fun userPlaysTheWaitingCupTurn(season: Season): Boolean {
    val planned = UserMatchPlanner.standard().nextUserMatch(season)
    return planned.map { match -> match.competition() == MatchCompetition.CUP }.orElse(false)
}

private fun seasonWithTheUserInTheWaitingCupTurn(): Season {
    val teamNames = sharedLeagueFactory.bundled().groups().flatMap { group -> group.teamNames() }
    return teamNames.asSequence()
        .map { teamName -> seasonWaitingForTheCupTurnOf(teamName) }
        .first { season -> userPlaysTheWaitingCupTurn(season) }
}

@Timeout(120)
class InstantMatchViewModelTest {

    private val executor = Executors.newSingleThreadExecutor()
    private val worker = executor.asCoroutineDispatcher()
    private val statesAtSaving = CopyOnWriteArrayList<LeagueScreenState>()
    private val standardProgression = SeasonProgression.standard()
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun theInstantModeShowsTheResultOfTheRoundAndClosesIt() {
        openNextMatchWith(standardProgression)
        model.chooseViewMode(MatchViewMode.INSTANT)

        model.play()
        settle()

        val result = stateAs<InstantResult>()
        assertThat(result.result.title()).isEqualTo("Giornata 1")
        assertThat(repository.savedSeason().closedRoundCount()).isEqualTo(1)
    }

    @Test
    fun thePreparationIsPublishedWhileTheMatchIsPlayedAndTheSeasonIsSavedOnce() {
        openNextMatchWith(standardProgression)
        model.chooseViewMode(MatchViewMode.INSTANT)

        model.play()
        settle()

        assertThat(statesAtSaving).containsExactly(Preparing(Preparation.INSTANT_MATCH))
        assertThat(repository.savedCount).isEqualTo(1)
    }

    @Test
    fun leavingTheInstantResultReturnsToTheHomeOfTheFollowingRound() {
        openNextMatchWith(standardProgression)
        model.chooseViewMode(MatchViewMode.INSTANT)
        model.play()
        settle()

        model.leaveInstantResult()
        settle()

        assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 2")
    }

    @Test
    fun backFromTheInstantResultReturnsToTheHome() {
        openNextMatchWith(standardProgression)
        model.chooseViewMode(MatchViewMode.INSTANT)
        model.play()
        settle()

        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun theRatingsOfTheInstantResultOpenAndBackReturnsToTheResult() {
        openNextMatchWith(standardProgression)
        model.chooseViewMode(MatchViewMode.INSTANT)
        model.play()
        settle()
        val result = stateAs<InstantResult>()

        model.showRatings()
        settle()

        val sheet = stateAs<MatchRatingsSheet>()
        assertThat(sheet.homeName).isEqualTo(result.result.homeName())
        assertThat(sheet.awayName).isEqualTo(result.result.awayName())
        assertThat(sheet.returnTo).isEqualTo(result)

        model.back()
        settle()

        assertThat(state()).isEqualTo(result)
    }

    @Test
    fun theRatingsOfAFinishedMatchOpenAndBackReturnsToTheMatch() {
        openNextMatchWith(standardProgression)
        model.play()
        settle()
        val playing = stateAs<Playing>()
        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
        settle()
        val finished = state()

        model.showRatings()
        settle()

        val sheet = stateAs<MatchRatingsSheet>()
        assertThat(sheet.homeName).isEqualTo(playing.match.home().name())
        assertThat(sheet.awayName).isEqualTo(playing.match.away().name())

        model.back()
        settle()

        assertThat(state()).isEqualTo(finished)
    }

    @Test
    fun theRatingsDoNotOpenOutsideAFinishedMatch() {
        openNextMatchWith(standardProgression)
        val nextMatch = state()

        model.showRatings()
        settle()

        assertThat(state()).isEqualTo(nextMatch)
    }

    @Test
    fun leavingTheInstantResultOutsideItChangesNothing() {
        openNextMatchWith(standardProgression)
        val nextMatch = state()

        model.leaveInstantResult()
        settle()

        assertThat(state()).isEqualTo(nextMatch)
    }

    @Test
    fun aFailureWhilePlayingInstantlyShowsTheErrorAndBackReturnsToTheHome() {
        val failing = failingProgression("the round could not be simulated")
        openNextMatchWith(failing)
        model.chooseViewMode(MatchViewMode.INSTANT)

        model.play()
        settle()

        assertThat(state()).isEqualTo(RoundFailed("the round could not be simulated"))
        assertThat(repository.savedCount).isZero()

        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun theInstantModeClosesTheCupTurnOfTheUserAndShowsTheQualification() {
        openNextMatchWith(standardProgression, seasonWithTheUserInTheWaitingCupTurn())
        model.chooseViewMode(MatchViewMode.INSTANT)

        model.play()
        settle()

        val result = stateAs<InstantResult>()
        assertThat(result.result.qualificationLine()).isNotBlank()
        val saved = repository.savedSeason()
        assertThat(saved.pendingCupTurn()).isEmpty()
        assertThat(saved.cup().closedTurns()).hasSize(1)
        assertThat(repository.savedCount).isEqualTo(1)
    }

    private fun failingProgression(reason: String): SeasonProgression {
        val playRound = { _: Season -> throw IllegalStateException(reason) }
        return SeasonProgression(
            standardProgression.closeRound,
            standardProgression.closeCupTurn,
            standardProgression.startNextSeason,
            standardProgression.evolveNextSeason,
            playRound,
            standardProgression.playCupTurnInstantly,
        )
    }

    private fun openNextMatchWith(
        progression: SeasonProgression,
        season: Season = freshSeasonOfTheBundledLeague(),
    ) {
        repository = InMemorySeasonRepository(season) {
            statesAtSaving.add(model.state.value)
        }
        val newLeagues = NewLeagueFactory(sharedLeagueFactory) { SEED }
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.continueSaved()
        settle()
        model.openNextMatch()
        settle()
        assertThat(state()).isInstanceOf(NextMatch::class.java)
    }

    private fun state(): LeagueScreenState = model.state.value

    private inline fun <reified T : LeagueScreenState> stateAs(): T {
        val current = model.state.value
        assertThat(current).isInstanceOf(T::class.java)
        return current as T
    }

    private fun settle() {
        executor.submit(Runnable {}).get(WAIT_SECONDS, TimeUnit.SECONDS)
    }
}
