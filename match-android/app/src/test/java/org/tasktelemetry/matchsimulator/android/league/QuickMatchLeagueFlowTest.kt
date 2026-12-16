package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchRatingsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.match.MatchResult
import org.tasktelemetry.matchsimulator.android.match.MatchScreenState
import org.tasktelemetry.matchsimulator.android.match.MatchViewModel
import org.tasktelemetry.matchsimulator.android.match.continueAtEveryStop
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.MatchResult as ClosedMatchResult
import org.tasktelemetry.matchsimulator.league.model.PlayerId
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.summary.MatchRatings

@OptIn(ExperimentalCoroutinesApi::class)
@Timeout(300)
class QuickMatchLeagueFlowTest {

    private val main = StandardTestDispatcher()
    private val executor = Executors.newSingleThreadExecutor { task -> daemonWorkerFor(task) }
    private val worker = executor.asCoroutineDispatcher()

    @BeforeEach
    fun installTheVirtualMainThread() {
        Dispatchers.setMain(main)
    }

    @AfterEach
    fun restoreTheMainThreadAndStopTheWorker() {
        Dispatchers.resetMain()
        executor.shutdownNow()
    }

    @Test
    fun thePlayButtonInTheQuickModeClosesAndSavesTheRoundOfTheLeagueWithTheRatingsOfTheMatch() =
        runTest(main, timeout = flowTimeout) {
            val beforeTheRound = seasonBeforeTheFirstRound()

            val played = playTheNextUserMatch(beforeTheRound, MatchViewMode.QUICK)

            val saved = played.session.repository.savedSeason()
            val match = played.playing.match
            val summary = played.finished.result.summary
            val userResult = userResultIn(saved, match)
            val ratingIds = idsOf(saved, summary.ratings())
            val officialScore = summary.officialScore()
            assertThat(played.playing.viewMode).isEqualTo(MatchViewMode.QUICK)
            assertThat(played.stops).isNotEmpty()
            assertThat(match.competition()).isEqualTo(MatchCompetition.LEAGUE)
            assertThat(played.session.playing().roundClosing).isEqualTo(RoundClosing.DONE)
            assertThat(saved.closedRoundCount()).isEqualTo(1)
            assertThat(userResult.homeGoals()).isEqualTo(officialScore.home())
            assertThat(userResult.awayGoals()).isEqualTo(officialScore.away())
            assertThat(ratingIds).isNotEmpty()
            assertThat(saved.ratings().entries().keys).containsAll(ratingIds)
        }

    @Test
    fun theRoundOfTheQuickMatchIsSavedLikeTheOneOfTheFullMatchPlayedWithoutInterventions() =
        runTest(main, timeout = flowTimeout) {
            val beforeTheRound = seasonBeforeTheFirstRound()

            val quick = playTheNextUserMatch(beforeTheRound, MatchViewMode.QUICK)
            val full = playTheNextUserMatch(beforeTheRound, MatchViewMode.FULL_MATCH)

            val quickSeason = quick.session.repository.savedSeason()
            val fullSeason = full.session.repository.savedSeason()
            assertThat(quick.stops).isNotEmpty()
            assertThat(quick.finished.result.summary).isEqualTo(full.finished.result.summary)
            assertThat(quickSeason.ratings()).isEqualTo(fullSeason.ratings())
            assertThat(quickSeason.closedResults()).isEqualTo(fullSeason.closedResults())
        }

    @Test
    fun theRatingsSheetAfterTheQuickMatchShowsTheRatingsOfItsSummary() = runTest(main, timeout = flowTimeout) {
        val beforeTheRound = seasonBeforeTheFirstRound()
        val played = playTheNextUserMatch(beforeTheRound, MatchViewMode.QUICK)

        played.session.league.showRatings()
        played.session.settle()

        val sheet = played.session.state() as MatchRatingsSheet
        assertThat(sheet.ratings).isEqualTo(played.finished.result.summary.ratings())
        assertThat(sheet.homeName).isEqualTo(played.playing.match.home().name())
        assertThat(sheet.awayName).isEqualTo(played.playing.match.away().name())
    }

    @Test
    fun thePlayButtonInTheQuickModeClosesAndSavesTheCupTurnOfTheUser() = runTest(main, timeout = flowTimeout) {
        val beforeTheTurn = seasonsWithTheUserInTheWaitingCupTurn().first()

        val played = playTheNextUserMatch(beforeTheTurn, MatchViewMode.QUICK)

        assertTheCupTurnIsClosed(played)
    }

    @Test
    fun aCupMatchOfTheQuickModeDecidedByTheShootoutPassesItsResultToTheCupAndDoesNotStopOnThePenalties() =
        runTest(main, timeout = flowTimeout) {
            val played = playACupMatchDecidedByTheShootout()

            val knockout = played.finished.result.summary.knockoutResult().orElseThrow()
            val periods = played.stops.map { stop -> stop.pitch.time().period() }
            assertThat(knockout.hasShootout()).isTrue()
            assertThat(periods).doesNotContain(MatchPeriod.SHOOTOUT)
            assertTheCupTurnIsClosed(played)
        }

    private fun assertTheCupTurnIsClosed(played: UserMatchPlayed) {
        val saved = played.session.repository.savedSeason()
        val match = played.playing.match
        val knockout = played.finished.result.summary.knockoutResult().orElseThrow()
        val userTeam = userSquadNameOf(match)
        val userGoesThrough = knockout.winner() == match.userSide()
        assertThat(played.stops).isNotEmpty()
        assertThat(match.competition()).isEqualTo(MatchCompetition.CUP)
        assertThat(match.format()).isEqualTo(MatchFormat.KNOCKOUT)
        assertThat(played.session.playing().roundClosing).isEqualTo(RoundClosing.DONE)
        assertThat(saved.pendingCupTurn()).isEmpty()
        assertThat(saved.cup().closedTurns()).hasSize(1)
        assertThat(saved.cupSurvivors().contains(userTeam)).isEqualTo(userGoesThrough)
    }

    private suspend fun playACupMatchDecidedByTheShootout(): UserMatchPlayed {
        for (beforeTheTurn in seasonsWithTheUserInTheWaitingCupTurn()) {
            val played = playTheNextUserMatch(beforeTheTurn, MatchViewMode.QUICK)
            val knockout = played.finished.result.summary.knockoutResult().orElseThrow()
            if (knockout.hasShootout()) {
                return played
            }
        }
        throw AssertionError("no cup match of the user was decided by the shootout")
    }

    private suspend fun playTheNextUserMatch(saved: Season, mode: MatchViewMode): UserMatchPlayed {
        val session = LeagueSession(saved)
        val playing = session.startTheNextMatchIn(mode)
        val delivered = CompletableDeferred<MatchResult>()
        val onMatchOver: (MatchResult) -> Unit = { result ->
            session.league.finishMatch(playing.matchKey, result.summary)
            delivered.complete(result)
        }
        val match = playing.match
        val selections = MatchSelections(match.homeSelection(), match.awaySelection())
        val viewModel = MatchViewModel.standard(match.format())
        viewModel.start(
            match.home(),
            match.away(),
            match.seed(),
            match.userSide(),
            mode,
            onMatchOver,
            session.league.dugoutStars,
            selections,
        )
        val played = viewModel.continueAtEveryStop()
        delivered.await()
        session.settle()
        return UserMatchPlayed(session, playing, played.stops, played.finished)
    }

    private fun seasonsWithTheUserInTheWaitingCupTurn(): Sequence<Season> {
        val teamNames = bundledLeague.groups().flatMap { group -> group.teamNames() }
        return teamNames.asSequence()
            .map { teamName -> seasonWaitingForTheCupTurnOf(teamName) }
            .filter { season -> userPlaysTheWaitingCupTurn(season) }
    }

    private fun seasonBeforeTheFirstRound(): Season {
        val userTeam = bundledLeague.groups().first().teamNames().first()
        return startedSeasonOf(userTeam)
    }

    private fun seasonWaitingForTheCupTurnOf(userTeam: String): Season {
        val season = startedSeasonOf(userTeam)
        while (season.pendingCupTurn().isEmpty) {
            closeTheNextRoundWithoutGoals(season)
        }
        return season
    }

    private fun startedSeasonOf(userTeam: String): Season {
        val leagueWithUser = bundledLeague.withUserTeam(userTeam)
        val season = Season.started(leagueWithUser)
        val userSquad = bundledLeague.teamNamed(userTeam).squad()
        val rememberedLineup = NaturalLineups.draftFor(userSquad)
        season.confirmUserLineup(rememberedLineup, emptyList())
        return season
    }

    private fun closeTheNextRoundWithoutGoals(season: Season) {
        val round = season.nextRound()
        val fixtures = season.league().groups().flatMap { group -> group.calendar().fixturesOf(round) }
        val results = fixtures.map { fixture -> ClosedMatchResult(round, fixture.home(), fixture.away(), 0, 0) }
        season.closeRound(results)
    }

    private fun userPlaysTheWaitingCupTurn(season: Season): Boolean {
        val planned = UserMatchPlanner.standard().nextUserMatch(season)
        return planned.map { match -> match.competition() == MatchCompetition.CUP }.orElse(false)
    }

    private fun userResultIn(saved: Season, match: UserMatch): ClosedMatchResult =
        saved.closedResults().flatten().single { result ->
            result.home() == match.home().name() && result.away() == match.away().name()
        }

    private fun userSquadNameOf(match: UserMatch): String {
        val userSquad = if (match.userSide() == MatchSide.HOME) match.home() else match.away()
        return userSquad.name()
    }

    private fun idsOf(season: Season, ratings: MatchRatings): List<PlayerId> {
        val allRatings = ratings.home() + ratings.away()
        return allRatings.map { rating -> season.league().idOf(rating.teamName(), rating.playerName()) }
    }

    private fun daemonWorkerFor(task: Runnable): Thread {
        val thread = Thread(task, WORKER_NAME)
        thread.isDaemon = true
        return thread
    }

    private fun leagueViewModelOn(repository: InMemorySeasonRepository): LeagueViewModel {
        val newLeagues = NewLeagueFactory(leagueFactory) { LEAGUE_SEED }
        val progression = SeasonProgression.standard()
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        return LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
    }

    private inner class LeagueSession(saved: Season) {

        val repository = InMemorySeasonRepository(saved)
        val league: LeagueViewModel = leagueViewModelOn(repository)

        init {
            league.continueSaved()
            settle()
        }

        fun startTheNextMatchIn(mode: MatchViewMode): Playing {
            league.openNextMatch()
            league.chooseViewMode(mode)
            league.play()
            settle()
            return playing()
        }

        fun playing(): Playing {
            val current = state()
            assertThat(current).isInstanceOf(Playing::class.java)
            return current as Playing
        }

        fun state(): LeagueScreenState = league.state.value

        fun settle() {
            executor.submit(Runnable {}).get(SETTLE_SECONDS, TimeUnit.SECONDS)
        }
    }

    private inner class UserMatchPlayed(
        val session: LeagueSession,
        val playing: Playing,
        val stops: List<MatchScreenState.AtStop>,
        val finished: MatchScreenState.Finished,
    )

    private companion object {
        const val SETTLE_SECONDS = 10L
        const val WORKER_NAME = "quick-league-flow-test-worker"
        const val LEAGUE_SEED = 12345L
        val flowTimeout = 300.seconds
        val leagueFactory: LeagueFactory by lazy { LeagueFactory.standard() }
        val bundledLeague: League by lazy { leagueFactory.bundled() }
    }
}
