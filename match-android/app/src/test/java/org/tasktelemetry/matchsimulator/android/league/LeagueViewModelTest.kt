package org.tasktelemetry.matchsimulator.android.league

import java.io.IOException
import java.util.Optional
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.params.provider.ValueSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.ParameterizedTest
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.CupBoard
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LeagueFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PastSeasons
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Lineup
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LoadFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchAnalysisSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchRatingsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Preparing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Start
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.android.match.MatchNavigationViewModel
import org.tasktelemetry.matchsimulator.android.match.analysedSummary
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.availability.Absence
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause
import org.tasktelemetry.matchsimulator.league.availability.Absences
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory
import org.tasktelemetry.matchsimulator.league.history.GroupTable
import org.tasktelemetry.matchsimulator.league.model.CupDecision
import org.tasktelemetry.matchsimulator.league.model.CupTie
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult
import org.tasktelemetry.matchsimulator.league.model.Fixture
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.MatchResult
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.past.PastProgressListener
import org.tasktelemetry.matchsimulator.league.presentation.CupViewMode
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter
import org.tasktelemetry.matchsimulator.summary.MatchIncident

private const val WAIT_SECONDS = 10L
private const val WAIT_MILLIS = 10_000L
private const val WORKER_NAME = "league-test-worker"
private const val DISK_FULL = "the disk is full"
private const val SEED = 12345L
private const val KEY_PREFIX = "league-"
private const val OUTSIDE_ROSTER_INDEX = 1000

private val sharedLeagueFactory: LeagueFactory by lazy { LeagueFactory.standard() }
private val bundledLeague: League by lazy { sharedLeagueFactory.bundled() }

private data class ClosingCall(
    val userResult: ExternalMatchResult,
    val stateAtEntry: LeagueScreenState,
    val thread: Thread,
)

private class RoundCloser(private val observeState: () -> LeagueScreenState) {

    val calls = CopyOnWriteArrayList<ClosingCall>()

    @Volatile
    var failure: Throwable? = null

    fun close(season: Season, userResult: ExternalMatchResult) {
        calls.add(ClosingCall(userResult, observeState(), Thread.currentThread()))
        failure?.let { programmed -> throw programmed }
        closeWithQuietRound(season, userResult)
    }
}

private class SeedSource(private val observeState: () -> LeagueScreenState) {

    val statesAtCall = CopyOnWriteArrayList<LeagueScreenState>()

    @Volatile
    var failure: Throwable? = null

    fun next(): Long {
        statesAtCall.add(observeState())
        failure?.let { programmed -> throw programmed }
        return SEED
    }
}

private const val SIXTH_SEASON = 6

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}

private fun closeWithQuietRound(season: Season, userResult: ExternalMatchResult) {
    val round = season.nextRound()
    val fixtures = season.league().groups().flatMap { group -> group.calendar().fixturesOf(round) }
    val results = fixtures.map { fixture -> quietResultOf(round, fixture, userResult) }
    season.closeRound(results)
}

private fun quietResultOf(round: Int, fixture: Fixture, userResult: ExternalMatchResult): MatchResult {
    val isUserFixture = fixture.home() == userResult.home() && fixture.away() == userResult.away()
    if (isUserFixture) {
        return MatchResult(round, fixture.home(), fixture.away(), userResult.homeGoals(), userResult.awayGoals())
    }
    return MatchResult(round, fixture.home(), fixture.away(), 0, 0)
}

private fun closeRoundWithoutGoals(season: Season) {
    val fixture = season.userFixtureOfNextRound().orElseThrow()
    val userResult = ExternalMatchResult(fixture.home(), fixture.away(), 0, 0)
    closeWithQuietRound(season, userResult)
}

private fun seasonWithUser(closedRounds: Int = 0): Season {
    val userTeam = bundledLeague.groups().first().teamNames().first()
    val season = Season(bundledLeague.withUserTeam(userTeam))
    val rememberedLineup = NaturalLineups.draftFor(bundledLeague.teamNamed(userTeam).squad())
    season.confirmUserLineup(rememberedLineup, emptyList())
    repeat(closedRounds) { closeRoundWithoutGoals(season) }
    return season
}

private fun seasonWaitingForTheCupTurnOf(userTeam: String): Season {
    val leagueWithUser = bundledLeague.withUserTeam(userTeam)
    val season = Season.started(leagueWithUser)
    val userSquad = bundledLeague.teamNamed(userTeam).squad()
    val rememberedLineup = NaturalLineups.draftFor(userSquad)
    season.confirmUserLineup(rememberedLineup, emptyList())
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
    val teamNames = bundledLeague.groups().flatMap { group -> group.teamNames() }
    return teamNames.asSequence()
        .map { teamName -> seasonWaitingForTheCupTurnOf(teamName) }
        .first { season -> userPlaysTheWaitingCupTurn(season) }
}

private const val ROUND_OF_SIXTEEN_FIELD = 16

private fun seasonWithClosedCupTurns(closedTurns: Int): Season {
    val season = seasonWaitingForTheFirstCupTurn()
    repeat(closedTurns - 1) {
        closePendingCupTurn(season)
        closeRoundsUntilACupTurnIsPending(season)
    }
    closePendingCupTurn(season)
    return season
}

private fun seasonInTheClosedRoundOfSixteen(): Season {
    val season = seasonWaitingForTheFirstCupTurn()
    closePendingCupTurn(season)
    while (!isRoundOfSixteen(season.cup().closedTurns().last())) {
        closeRoundsUntilACupTurnIsPending(season)
        closePendingCupTurn(season)
    }
    return season
}

private fun seasonWaitingForTheFirstCupTurn(): Season {
    val userTeam = bundledLeague.groups().first().teamNames().first()
    return seasonWaitingForTheCupTurnOf(userTeam)
}

private fun closeRoundsUntilACupTurnIsPending(season: Season) {
    while (season.pendingCupTurn().isEmpty) {
        closeRoundWithoutGoals(season)
    }
}

private fun closePendingCupTurn(season: Season) {
    val turn = season.pendingCupTurn().asInt
    val leagueSeed = season.league().seed()
    val survivors = season.cupSurvivors()
    val draw = CupDrawer.standard().draw(leagueSeed, turn, survivors)
    val ties = draw.ties().map { fixture -> tieWonByTheHomeTeam(fixture) }
    season.closeCupTurn(CupTurnResult(turn, ties, draw.byes()))
}

private fun tieWonByTheHomeTeam(fixture: Fixture): CupTie =
    CupTie(fixture.home(), fixture.away(), 1, 0, 0, 0, fixture.home(), CupDecision.FULL_TIME)

private fun isRoundOfSixteen(turn: CupTurnResult): Boolean =
    turn.survivorsAtStart() == ROUND_OF_SIXTEEN_FIELD && turn.byes().isEmpty()

private fun finishedSeason(): Season {
    val season = seasonWithUser()
    while (!season.isOver()) {
        closeRoundWithoutGoals(season)
    }
    return season
}

private fun sixthSeasonOf(league: League): Season {
    val first = FirstSeasonStarter.standard().start(league)
    val sixth = Season.started(first.league(), SIXTH_SEASON)
    sixth.recordEconomy(first.economy())
    sixth.recordMarket(first.market())
    sixth.recordExpectedPositions(first.expectedPositions())
    sixth.recordHistory(historyOfTheSeasonBefore(league))
    return sixth
}

private fun historyOfTheSeasonBefore(league: League): SeasonHistory {
    val tables = league.groups().map { group -> GroupTable(group.division(), group.index(), group.teamNames()) }
    val honours = SeasonHonours(tables, Optional.empty())
    val record = SeasonRecord(SIXTH_SEASON - 1, RatingLedger.EMPTY, Optional.empty(), SeasonPodiums.none(), honours)
    return SeasonHistory.of(listOf(record))
}

@Timeout(120)
class LeagueViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val statesAtSaving = CopyOnWriteArrayList<LeagueScreenState>()
    private val closer = RoundCloser { model.state.value }
    private val seeds = SeedSource { model.state.value }
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Nested
    @Timeout(120)
    inner class StartingTheLeague {

        @Test
        fun theStartScreenOffersNoContinueWithoutASave() {
            newModel()

            assertThat(state()).isEqualTo(Start(saveAvailable = false, pendingOverwrite = null))
        }

        @Test
        fun theStartScreenOffersContinueWithASave() {
            newModel(seasonWithUser())

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
        }

        @Test
        fun aNewLeagueWithoutASaveGeneratesTheBundledLeagueAndOffersEveryTeam() {
            newModel()

            startNewLeague(LeagueStart.BUNDLED)

            val choosing = stateAs<ChoosingTeam>()
            val expected = LeaguePresenter.italian().teamChoice(bundledLeague)
            assertThat(choosing.choice).isEqualTo(expected)
            assertThat(choosing.selectedTeam).isNull()
        }

        @ParameterizedTest
        @EnumSource(LeagueStart::class)
        fun theChoiceComesFromTheSixthSeasonPlayedOnTheNewLeague(kind: LeagueStart) {
            val pastLeagues = CopyOnWriteArrayList<League>()
            val pastSeasons = CopyOnWriteArrayList<Season>()
            newModel(playPast = { league, _ ->
                pastLeagues.add(league)
                sixthSeasonOf(league).also { season -> pastSeasons.add(season) }
            })

            startNewLeague(kind)

            val expected = LeaguePresenter.italian().teamChoice(pastSeasons.single().league())
            assertThat(stateAs<ChoosingTeam>().choice).isEqualTo(expected)
            assertThat(pastLeagues.single().seed()).isEqualTo(SEED)
            assertThat(pastLeagues.single().userTeam()).isEmpty()
        }

        @Test
        fun confirmingTheTeamStartsTheCareerOnTheSeasonAlreadyPlayed() {
            newModel(playPast = { league, _ -> sixthSeasonOf(league) })
            startNewLeague(LeagueStart.BUNDLED)
            val team = firstTeamOffered(stateAs<ChoosingTeam>())

            model.selectTeam(team)
            model.confirmTeam()
            settle()

            assertThat(stateAs<Home>().home.teamName()).isEqualTo(team)
            assertThat(repository.savedSeason().seasonNumber()).isEqualTo(SIXTH_SEASON)
            assertThat(repository.savedSeason().league().userTeamName()).isEqualTo(team)
        }

        @Test
        fun theNewLeagueShowsTheProgressOfThePastAndThenTheTeamChoice() {
            val statesDuringThePast = CopyOnWriteArrayList<LeagueScreenState>()
            newModel(playPast = { league, listener ->
                statesDuringThePast.add(model.state.value)
                val season = playQuietPast(league, listener)
                statesDuringThePast.add(model.state.value)
                season
            })

            startNewLeague(LeagueStart.BUNDLED)

            assertThat(statesDuringThePast)
                .containsExactly(Preparing(Preparation.GENERATING), PastSeasons(QUIET_PROGRESS))
            assertThat(state()).isInstanceOf(ChoosingTeam::class.java)
        }

        @ParameterizedTest
        @ValueSource(booleans = [false, true])
        fun backWhileTheNewLeagueIsPreparedIsDiscarded(progressAlreadyShown: Boolean) {
            val waiting = CountDownLatch(1)
            val release = CountDownLatch(1)
            newModel(playPast = { league, listener ->
                if (progressAlreadyShown) {
                    listener.advanced(QUIET_PROGRESS)
                }
                waiting.countDown()
                release.await(WAIT_SECONDS, TimeUnit.SECONDS)
                playQuietPast(league, listener)
            })
            model.start(LeagueStart.BUNDLED)
            assertThat(waiting.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue()

            model.back()
            release.countDown()
            settle()

            assertThat(state()).isInstanceOf(ChoosingTeam::class.java)
        }

        @Test
        fun aGeneratedLeagueUsesTheSeedOfTheGeneratorWhilePreparing() {
            newModel()

            startNewLeague(LeagueStart.GENERATED)

            val choosing = stateAs<ChoosingTeam>()
            val expected = LeaguePresenter.italian().teamChoice(sharedLeagueFactory.generated(SEED))
            assertThat(choosing.choice).isEqualTo(expected)
            assertThat(seeds.statesAtCall).containsExactly(Preparing(Preparation.GENERATING))
        }

        @Test
        fun withASaveANewLeagueAsksConfirmationAndGeneratesNothing() {
            newModel(seasonWithUser())

            model.start(LeagueStart.GENERATED)
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = LeagueStart.GENERATED))
            assertThat(seeds.statesAtCall).isEmpty()
        }

        @Test
        fun cancellingTheConfirmationReturnsToTheStartScreenAndTouchesNothing() {
            newModel(seasonWithUser())
            val before = repository.savedFileContent()
            model.start(LeagueStart.BUNDLED)

            model.cancelOverwrite()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
            assertThat(repository.savedFileContent()).isEqualTo(before)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun confirmingTheReplacementGeneratesTheLeagueButSavesNothingYet() {
            newModel(seasonWithUser())
            val before = repository.savedFileContent()
            model.start(LeagueStart.BUNDLED)

            model.confirmOverwrite()
            settle()

            assertThat(state()).isInstanceOf(ChoosingTeam::class.java)
            assertThat(repository.savedFileContent()).isEqualTo(before)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun confirmingWithoutAPendingReplacementDoesNothing() {
            newModel(seasonWithUser())

            model.confirmOverwrite()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
        }

        @Test
        fun startingAgainOutsideTheStartScreenDoesNothing() {
            newModel()
            startNewLeague(LeagueStart.BUNDLED)
            val choosing = state()

            model.start(LeagueStart.GENERATED)
            settle()

            assertThat(state()).isSameAs(choosing)
            assertThat(seeds.statesAtCall).hasSize(1)
        }

        @Test
        fun continueIsIgnoredWhenThereIsNoSave() {
            newModel()

            model.continueSaved()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = false, pendingOverwrite = null))
            assertThat(repository.threadsThatLoaded).isEmpty()
        }
    }

    @Nested
    @Timeout(120)
    inner class ChoosingTheTeam {

        @Test
        fun selectingAnOfferedTeamMarksIt() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val team = firstTeamOffered(choosing)

            assertThat(stateAs<ChoosingTeam>().selectedTeam).isEqualTo(team)
        }

        @Test
        fun selectingANameThatIsNotOfferedChangesNothing() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val team = firstTeamOffered(choosing)

            model.selectTeam("Squadra Inesistente")
            settle()

            assertThat(stateAs<ChoosingTeam>().selectedTeam).isEqualTo(team)
        }

        @Test
        fun confirmingWithoutASelectedTeamDoesNothing() {
            newModel()
            startNewLeague(LeagueStart.BUNDLED)

            model.confirmTeam()
            settle()

            assertThat(state()).isInstanceOf(ChoosingTeam::class.java)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun confirmingTheTeamSavesTheNewSeasonAndOpensTheHomeAtTheFirstRound() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val team = firstTeamOffered(choosing)

            model.confirmTeam()
            settle()

            val home = stateAs<Home>()
            assertThat(home.home.teamName()).isEqualTo(team)
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 1")
            assertThat(home.saveFailure).isNull()
            assertThat(repository.savedCount).isEqualTo(1)
            assertThat(repository.savedSeason().league().userTeamName()).isEqualTo(team)
            assertThat(repository.savedSeason().closedRoundCount()).isZero()
        }

        @Test
        fun goingBackDiscardsTheLeagueAndLeavesTheExistingSaveUntouched() {
            newModel(seasonWithUser())
            val before = repository.savedFileContent()
            model.start(LeagueStart.BUNDLED)
            model.confirmOverwrite()
            settle()

            model.back()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
            assertThat(repository.savedFileContent()).isEqualTo(before)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun afterTheFirstSaveTheStartScreenOffersContinueReadFromTheRepository() {
            chooseFirstTeamOfAFreshLeague()
            model.confirmTeam()
            settle()

            model.back()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
        }
    }

    @Nested
    @Timeout(120)
    inner class InspectingTheTeamsOffered {

        @Test
        fun openingTheDetailShowsTheSquadOfThatTeamAndKeepsTheSelection() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val selected = firstTeamOffered(choosing)
            val other = secondTeamOffered(choosing)

            model.openTeamDetail(other)
            settle()

            val sheet = stateAs<TeamSheet>()
            assertThat(sheet.squad.teamName()).isEqualTo(other)
            assertThat((sheet.returnTo as ChoosingTeam).selectedTeam).isEqualTo(selected)
        }

        @Test
        fun theDetailOfATeamOfferedShowsItsPastPlacements() {
            newModel(playPast = { league, _ -> sixthSeasonOf(league) })
            startNewLeague(LeagueStart.BUNDLED)
            val team = firstTeamOffered(stateAs<ChoosingTeam>())

            model.openTeamDetail(team)
            settle()

            assertThat(stateAs<TeamSheet>().squad.placementLines()).hasSize(1)
        }

        @Test
        fun backFromTheDetailReturnsToTheListWithTheSameSelection() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val selected = firstTeamOffered(choosing)
            model.openTeamDetail(secondTeamOffered(choosing))
            settle()

            model.back()
            settle()

            val returned = stateAs<ChoosingTeam>()
            assertThat(returned.selectedTeam).isEqualTo(selected)
            assertThat(returned.choice).isEqualTo(choosing.choice)
        }

        @Test
        fun aPlayerOfTheDetailOpensItsDetailAndBackReturnsToTheSquadDetail() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val other = secondTeamOffered(choosing)
            model.openTeamDetail(other)
            settle()
            val sheet = stateAs<TeamSheet>()
            val listed = sheet.squad.groups().first().players().first()

            model.openPlayer(listed.index())
            settle()
            val detail = stateAs<PlayerSheet>()
            model.back()
            settle()

            assertThat(detail.player.name()).isEqualTo(listed.name())
            assertThat(detail.player.stars()).isEqualTo(listed.stars())
            assertThat(state()).isEqualTo(sheet)
        }

        @Test
        fun anIndexOutsideTheRosterOfTheDetailIsIgnored() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            model.openTeamDetail(secondTeamOffered(choosing))
            settle()
            val sheet = stateAs<TeamSheet>()

            model.openPlayer(-1)
            model.openPlayer(OUTSIDE_ROSTER_INDEX)
            settle()

            assertThat(state()).isEqualTo(sheet)
        }

        @Test
        fun aNameThatIsNotOfferedDoesNotOpenTheDetail() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val before = state()

            model.openTeamDetail("Squadra Inesistente")
            settle()

            assertThat(before).isEqualTo(choosing.copy(selectedTeam = firstTeamOffered(choosing)))
            assertThat(state()).isEqualTo(before)
        }

        @Test
        fun choosingTheTeamOfTheDetailSelectsItAndReturnsToTheList() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val other = secondTeamOffered(choosing)
            model.openTeamDetail(other)
            settle()

            model.chooseSheetTeam()
            settle()

            assertThat(stateAs<ChoosingTeam>().selectedTeam).isEqualTo(other)
        }

        @Test
        fun confirmingAfterTheDetailStartsTheSeasonWithTheSelectedTeam() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val selected = firstTeamOffered(choosing)
            model.openTeamDetail(secondTeamOffered(choosing))
            settle()
            model.back()
            settle()

            model.confirmTeam()
            settle()

            assertThat(stateAs<Home>().home.teamName()).isEqualTo(selected)
            assertThat(repository.savedSeason().league().userTeamName()).isEqualTo(selected)
        }

        @Test
        fun theDetailOfAnotherTeamCanBeOpenedAfterComingBack() {
            val choosing = chooseFirstTeamOfAFreshLeague()
            val first = firstTeamOffered(choosing)
            val second = secondTeamOffered(choosing)
            model.openTeamDetail(second)
            settle()
            model.back()
            settle()

            model.openTeamDetail(first)
            settle()

            assertThat(stateAs<TeamSheet>().squad.teamName()).isEqualTo(first)
        }

        @Test
        fun theDetailOfTheUserSquadDoesNotOfferTheChoiceOfTheTeam() {
            openHomeOnSavedSeason()
            model.openSquad()
            settle()

            model.chooseSheetTeam()
            settle()

            assertThat(stateAs<TeamSheet>().canChooseTeam).isFalse()
        }
    }

    @Nested
    @Timeout(120)
    inner class ContinuingASavedSeason {

        @Test
        fun continueOpensTheHomeAtTheSavedRound() {
            newModel(seasonWithUser(closedRounds = 2))

            model.continueSaved()
            settle()

            val home = stateAs<Home>()
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 3")
            assertThat(home.saveFailure).isNull()
            assertThat(home.exitWithoutSaveRequested).isFalse()
        }

        @Test
        fun continueOnAFinishedSeasonOpensTheEndOfSeasonHome() {
            newModel(finishedSeason())

            model.continueSaved()
            settle()

            val home = stateAs<Home>()
            assertThat(home.home.seasonOver()).isTrue()
            assertThat(home.home.roundHeading()).isEqualTo("Fine stagione")
        }

        @Test
        fun aCorruptedFileGivesUnreadableWithTheItalianMessageAndTheFileStaysIdentical() {
            newModel(seasonWithUser())
            val before = repository.savedFileContent()
            val corrupted = InMemorySeasonRepository.corruptedFileFailure()
            repository.failLoadingWith(corrupted)

            model.continueSaved()
            settle()

            assertThat(state()).isEqualTo(LoadFailed(LoadProblem.UNREADABLE, corrupted.message!!))
            assertThat(repository.savedFileContent()).isEqualTo(before)
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun aReadErrorGivesUnreadableWithItsMessage() {
            newModel(seasonWithUser())
            repository.failLoadingWith(IOException("read error"))

            model.continueSaved()
            settle()

            assertThat(state()).isEqualTo(LoadFailed(LoadProblem.UNREADABLE, "read error"))
        }

        @Test
        fun aReadErrorWithoutAMessageGivesTheNameOfTheClass() {
            newModel(seasonWithUser())
            repository.failLoadingWith(IOException())

            model.continueSaved()
            settle()

            assertThat(state()).isEqualTo(LoadFailed(LoadProblem.UNREADABLE, "IOException"))
        }

        @Test
        fun aSeasonWithoutAUserTeamGivesNoUserTeamWithAnEmptyDetail() {
            newModel(Season(bundledLeague))

            model.continueSaved()
            settle()

            assertThat(state()).isEqualTo(LoadFailed(LoadProblem.NO_USER_TEAM, ""))
        }

        @Test
        fun goingBackFromALoadFailureReturnsToTheStartScreen() {
            newModel(seasonWithUser())
            repository.failLoadingWith(IOException("read error"))
            model.continueSaved()
            settle()

            model.back()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
        }
    }

    @Nested
    @Timeout(120)
    inner class MovingAroundTheHome {

        @Test
        fun nextMatchOpensWithTheHighlightsViewAndTheViewCanBeChosen() {
            val home = openHomeOnSavedSeason()

            model.openNextMatch()
            settle()
            assertThat(state()).isEqualTo(NextMatch(home.home, MatchViewMode.HIGHLIGHTS))

            model.chooseViewMode(MatchViewMode.FULL_MATCH)
            settle()
            assertThat(state()).isEqualTo(NextMatch(home.home, MatchViewMode.FULL_MATCH))
        }

        @Test
        fun nextMatchDoesNotOpenWhenTheSeasonIsOver() {
            newModel(finishedSeason())
            model.continueSaved()
            settle()
            val home = state()

            model.openNextMatch()
            settle()

            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun standingsOpenOnTheTableOfTheUserAndATableCanBeSelected() {
            openHomeOnSavedSeason()

            model.openStandings()
            settle()
            val standings = stateAs<Standings>()
            assertThat(standings.selectedTable).isEqualTo(standings.board.userTableIndex())

            model.selectTable(2)
            settle()
            assertThat(stateAs<Standings>().selectedTable).isEqualTo(2)
        }

        @Test
        fun aTableOutsideTheBoardIsIgnored() {
            openHomeOnSavedSeason()
            model.openStandings()
            settle()
            val standings = stateAs<Standings>()
            val outside = standings.board.tables().size

            model.selectTable(outside)
            model.selectTable(-1)
            settle()

            assertThat(state()).isEqualTo(standings)
        }

        @Test
        fun theSquadOpensWithTheSheetOfTheUserTeam() {
            val home = openHomeOnSavedSeason()

            model.openSquad()
            settle()

            assertThat(stateAs<TeamSheet>().squad.teamName()).isEqualTo(home.home.teamName())
        }

        @Test
        fun aPlayerOpensTheDetailOfThePlayerAtThatPositionOfTheSquad() {
            openHomeOnSavedSeason()
            model.openSquad()
            settle()
            val sheet = stateAs<TeamSheet>()

            sheet.squad.groups().flatMap { group -> group.players() }.forEach { listed ->
                model.openPlayer(listed.index())
                settle()
                val detail = stateAs<PlayerSheet>()
                assertThat(detail.player.name()).isEqualTo(listed.name())
                assertThat(detail.player.roleLabel()).isEqualTo(listed.roleLabel())
                assertThat(detail.player.stars()).isEqualTo(listed.stars())
                assertThat(detail.returnTo).isEqualTo(sheet)
                model.back()
                settle()
            }
        }

        @Test
        fun backFromThePlayerReturnsToTheSquadAndThenToTheHome() {
            val home = openHomeOnSavedSeason()
            model.openSquad()
            settle()
            val sheet = stateAs<TeamSheet>()
            model.openPlayer(0)

            model.back()
            settle()
            assertThat(state()).isEqualTo(sheet)

            model.back()
            settle()
            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun aPlayerOutsideTheSquadIsIgnored() {
            openHomeOnSavedSeason()
            model.openSquad()
            settle()
            val sheet = stateAs<TeamSheet>()

            model.openPlayer(sheet.squad.groups().sumOf { group -> group.players().size })
            model.openPlayer(-1)
            settle()

            assertThat(state()).isEqualTo(sheet)
        }

        @Test
        fun aPlayerCannotBeOpenedFromTheHome() {
            val home = openHomeOnSavedSeason()

            model.openPlayer(0)
            settle()

            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun aSeasonWithoutACupOffersNoCupAndOpensNone() {
            val home = openHomeOnSavedSeason()

            model.openCup()
            settle()

            assertThat(home.home.hasCup()).isFalse()
            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun backFromStandingsReturnsToTheHome() {
            val home = openHomeOnSavedSeason()
            model.openStandings()

            model.back()
            settle()

            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun backFromTheSquadReturnsToTheHome() {
            val home = openHomeOnSavedSeason()
            model.openSquad()

            model.back()
            settle()

            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun backFromNextMatchReturnsToTheHome() {
            val home = openHomeOnSavedSeason()
            model.openNextMatch()

            model.back()
            settle()

            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun backFromTheHomeWithTheLastSaveDoneReturnsToTheStartScreenWithoutSaving() {
            openHomeOnSavedSeason()

            model.back()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun backFromTheStartScreenDoesNothing() {
            newModel(seasonWithUser())
            val start = state()

            model.back()
            settle()

            assertThat(state()).isEqualTo(start)
        }

        @Test
        fun commandsOutOfTheirScreenDoNothing() {
            val home = openHomeOnSavedSeason()

            model.play()
            model.chooseViewMode(MatchViewMode.FULL_MATCH)
            model.selectTable(1)
            model.leaveResult()
            model.abandonMatch()
            model.confirmExitWithoutSave()
            model.cancelExit()
            model.finishMatch("${KEY_PREFIX}1-1", summaryOf(Score(1, 0)))
            settle()

            assertThat(state()).isEqualTo(home)
            assertThat(closer.calls).isEmpty()
        }
    }

    @Nested
    @Timeout(120)
    inner class PlayingTheMatch {

        @Test
        fun theDugoutStarsAreTheRaterOfThePresenterWithTheWindowOfTheLeagueAndNotTheWholeScale() {
            val presenter = LeaguePresenter.italian()
            newModel(presenter = presenter)
            val players = bundledLeague.groups()
                .flatMap { group -> group.teams() }
                .flatMap { team -> team.squad().players() }
            val wholeScale = StarRater()

            val dugoutStars = players.map { player -> model.dugoutStars.starsOf(player) }
            val presenterStars = players.map { player -> presenter.starRater().starsOf(player) }
            val wholeScaleStars = players.map { player -> wholeScale.starsOf(player) }

            assertThat(model.dugoutStars).isSameAs(presenter.starRater())
            assertThat(dugoutStars).isEqualTo(presenterStars)
            assertThat(dugoutStars).isNotEqualTo(wholeScaleStars)
        }

        @Test
        fun playOpensTheMatchOfTheCalendarWithItsSeedAndTheSideOfTheUser() {
            val season = seasonWithUser()
            val expected = UserMatchPlanner.standard().nextUserMatch(season).orElseThrow()
            val playing = openPlaying()

            assertThat(playing.match.round()).isEqualTo(expected.round())
            assertThat(playing.match.seed()).isEqualTo(expected.seed())
            assertThat(playing.match.userSide()).isEqualTo(expected.userSide())
            assertThat(playing.match.home().name()).isEqualTo(expected.home().name())
            assertThat(playing.match.away().name()).isEqualTo(expected.away().name())
            assertThat(playing.roundClosing).isEqualTo(RoundClosing.NOT_STARTED)
            assertThat(playing.viewMode).isEqualTo(MatchViewMode.HIGHLIGHTS)
        }

        @Test
        fun playKeepsTheChosenView() {
            openHomeOnSavedSeason()
            model.openNextMatch()
            model.chooseViewMode(MatchViewMode.FULL_MATCH)
            model.play()
            settle()

            assertThat(stateAs<Playing>().viewMode).isEqualTo(MatchViewMode.FULL_MATCH)
        }

        @Test
        fun aSecondPlayOpensNoSecondMatch() {
            openHomeOnSavedSeason()
            model.openNextMatch()

            model.play()
            model.play()
            settle()

            assertThat(stateAs<Playing>().matchKey).isEqualTo("${KEY_PREFIX}1-1")
        }

        @Test
        fun playStartsNoMatchWhenTheRememberedLineupHasAnUnavailableStarter() {
            val userTeam = bundledLeague.groups().first().teamNames().first()
            val league = bundledLeague.withUserTeam(userTeam)
            val draft = NaturalLineups.draftFor(league.teamNamed(userTeam).squad())
            val starter = draft.letters().entries.first { entry -> entry.value != LineupLetter.RESERVE }.key
            val absences = Absences.none().with(league.idOf(userTeam, starter.name()), Absence(AbsenceCause.INJURED, 99))
            val season = Season(league, emptyList(), absences)
            season.confirmUserLineup(draft, emptyList())
            newModel(season)
            model.continueSaved()
            settle()
            model.openNextMatch()

            model.play()
            settle()

            val nextMatch = stateAs<NextMatch>()
            assertThat(nextMatch.home.lineupReady()).isFalse()
        }

        @Test
        fun playFromTheHomeOrWhilePlayingDoesNothing() {
            val home = openHomeOnSavedSeason()
            model.play()
            settle()
            assertThat(state()).isEqualTo(home)

            model.openNextMatch()
            model.play()
            settle()
            val playing = state()

            model.play()
            settle()
            assertThat(state()).isSameAs(playing)
        }

        @Test
        fun everyMatchHasItsOwnKeyWithTheLeaguePrefixDifferentFromTheFriendlyOnes() {
            val first = openPlaying()
            val second = replay()
            val third = replay()

            val keys = listOf(first.matchKey, second.matchKey, third.matchKey)
            assertThat(keys).doesNotHaveDuplicates()
            assertThat(keys).allMatch { key -> key.startsWith(KEY_PREFIX) }
            assertThat(keys).doesNotContainAnyElementsOf(friendlyKeys())
        }

        @Test
        fun aNewStartOfTheLeagueDoesNotRepeatAKeyAlreadyGiven() {
            val first = openPlaying()
            model.abandonMatch()
            model.back()
            model.continueSaved()
            model.openNextMatch()
            model.play()
            settle()
            val second = stateAs<Playing>()
            model.abandonMatch()
            model.back()
            model.start(LeagueStart.BUNDLED)
            model.confirmOverwrite()
            settle()
            model.selectTeam(firstTeamOffered(stateAs<ChoosingTeam>()))
            model.confirmTeam()
            model.openNextMatch()
            confirmTheNaturalLineupFromTheNextMatch()
            model.play()
            settle()
            val third = stateAs<Playing>()

            val keys = listOf(first.matchKey, second.matchKey, third.matchKey)
            assertThat(keys).doesNotHaveDuplicates()
        }

        @Test
        fun leavingTheMatchBeforeTheResultReturnsToTheHomeAtTheSameRound() {
            openPlaying()

            model.abandonMatch()
            settle()

            val home = stateAs<Home>()
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 1")
            assertThat(closer.calls).isEmpty()
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun backWhilePlayingDoesNothing() {
            val playing = openPlaying()

            model.back()
            settle()

            assertThat(state()).isSameAs(playing)
        }

        @Test
        fun theReplayOfAnAbandonedMatchHasTheSameSeed() {
            val first = openPlaying()

            val second = replay()

            assertThat(second.match.seed()).isEqualTo(first.match.seed())
            assertThat(second.matchKey).isNotEqualTo(first.matchKey)
        }
    }

    @Nested
    @Timeout(120)
    inner class ClosingTheRound {

        @Test
        fun theResultDeliveredByAnotherThreadClosesAndSavesTheRoundWithNobodyObservingTheState() {
            val playing = openPlaying()

            val delivering = thread { model.finishMatch(playing.matchKey, summaryOf(Score(2, 1))) }
            delivering.join(WAIT_MILLIS)
            settle()

            assertThat(state()).isEqualTo(playing.copy(roundClosing = RoundClosing.DONE))
            assertThat(closer.calls.single().userResult).isEqualTo(playing.match.resultWith(Score(2, 1)))
            assertThat(repository.savedCount).isEqualTo(1)
            assertThat(repository.savedSeason().closedRoundCount()).isEqualTo(1)
        }

        @Test
        fun theDeliveredSummaryCarriesItsIncidentsToTheRoundClosing() {
            val playing = openPlaying()
            val incident = incidentOfTheUserSideIn(playing.match)

            model.finishMatch(playing.matchKey, summaryWith(listOf(incident)))
            settle()

            val userTeamName = userSquadOf(playing.match).name()
            val expected = listOf(TeamIncident(userTeamName, incident))
            assertThat(closer.calls.single().userResult.incidents()).isEqualTo(expected)
        }

        @Test
        fun theRealSimulatorRegistersTheIncidentsOfTheDeliveredSummaryInTheSavedSeason() {
            newModelWithRealSimulator(seasonWithUser(), LeagueSimulator.standard())
            model.continueSaved()
            model.openNextMatch()
            model.play()
            settle()
            val playing = stateAs<Playing>()
            val incident = incidentOfTheUserSideIn(playing.match)

            model.finishMatch(playing.matchKey, summaryWith(listOf(incident)))
            model.leaveResult()
            settle()

            val userTeamName = userSquadOf(playing.match).name()
            val saved = repository.savedSeason()
            val playerId = saved.league().idOf(userTeamName, incident.player().name())
            val absence = saved.absences().absenceOf(playerId)
            assertThat(absence).isPresent()
            assertThat(absence.get().cause()).isEqualTo(AbsenceCause.INJURED)
        }

        @Test
        fun theRoundIsPublishedAsInProgressBeforeTheSimulationRuns() {
            val playing = openPlaying()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()

            val expected = playing.copy(roundClosing = RoundClosing.IN_PROGRESS)
            assertThat(closer.calls.single().stateAtEntry).isEqualTo(expected)
        }

        @Test
        fun theSameResultDeliveredTwiceClosesOneRound() {
            val playing = openPlaying()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()

            assertThat(closer.calls).hasSize(1)
            assertThat(repository.savedCount).isEqualTo(1)
        }

        @Test
        fun theSameResultDeliveredByTwoThreadsAtTheSameTimeClosesOneRound() {
            val playing = openPlaying()
            val gate = CountDownLatch(1)

            val deliveries = List(2) {
                thread {
                    gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
                    model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
                }
            }
            gate.countDown()
            deliveries.forEach { delivery -> delivery.join(WAIT_MILLIS) }
            settle()

            assertThat(closer.calls).hasSize(1)
            assertThat(repository.savedCount).isEqualTo(1)
        }

        @Test
        fun aDeliveryOfAnEarlierAttemptClosesNothingAndSavesNothing() {
            val first = openPlaying()
            val second = replay()

            model.finishMatch(first.matchKey, summaryOf(Score(5, 0)))
            settle()

            assertThat(state()).isSameAs(second)
            assertThat(second.roundClosing).isEqualTo(RoundClosing.NOT_STARTED)
            assertThat(closer.calls).isEmpty()
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun aDeliveryAfterAbandoningIsIgnoredAndTheNextMatchClosesWithItsOwnScore() {
            val first = openPlaying()
            model.abandonMatch()
            settle()
            val home = state()

            model.finishMatch(first.matchKey, summaryOf(Score(5, 0)))
            settle()
            assertThat(state()).isSameAs(home)
            assertThat(closer.calls).isEmpty()

            model.openNextMatch()
            model.play()
            settle()
            val second = stateAs<Playing>()
            model.finishMatch(second.matchKey, summaryOf(Score(3, 0)))
            settle()

            assertThat(closer.calls.single().userResult).isEqualTo(second.match.resultWith(Score(3, 0)))
            assertThat(repository.savedCount).isEqualTo(1)
        }

        @Test
        fun leavingTheResultAfterTheClosureOpensTheHomeAtTheNextRound() {
            val playing = openPlaying()
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))

            model.leaveResult()
            settle()

            val home = stateAs<Home>()
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 2")
            assertThat(home.saveFailure).isNull()
        }

        @Test
        fun abandoningAfterTheClosureLeadsToTheSameHomeAsLeavingTheResult() {
            val playing = openPlaying()
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))

            model.abandonMatch()
            settle()

            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 2")
        }

        @Test
        fun aFailedSimulationLeavesTheSeasonUnchangedAndSavesNothing() {
            val playing = openPlaying()
            closer.failure = IllegalArgumentException("simulation failed")

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()

            assertThat(state()).isEqualTo(playing.copy(roundClosing = RoundClosing.FAILED))
            assertThat(repository.saveAttemptCount).isZero()
        }

        @Test
        fun leavingAfterAFailedSimulationShowsTheRoundErrorAndBackReturnsToTheSameRound() {
            val playing = openPlaying()
            closer.failure = IllegalArgumentException("simulation failed")
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))

            model.leaveResult()
            settle()
            assertThat(state()).isEqualTo(RoundFailed("simulation failed"))

            model.back()
            settle()
            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 1")
        }

        @Test
        fun abandoningAfterAFailedSimulationShowsTheRoundError() {
            val playing = openPlaying()
            closer.failure = IllegalArgumentException("simulation failed")
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))

            model.abandonMatch()
            settle()

            assertThat(state()).isEqualTo(RoundFailed("simulation failed"))
        }

        @Test
        fun theMatchCanBePlayedAgainAfterAFailedSimulation() {
            val playing = openPlaying()
            closer.failure = IllegalArgumentException("simulation failed")
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.leaveResult()
            model.back()
            settle()
            closer.failure = null

            val replayed = replay()
            model.finishMatch(replayed.matchKey, summaryOf(Score(1, 0)))
            settle()

            assertThat(state()).isEqualTo(replayed.copy(roundClosing = RoundClosing.DONE))
            assertThat(repository.savedSeason().closedRoundCount()).isEqualTo(1)
        }

        @Test
        fun aFailedSaveAfterTheClosureKeepsTheClosedRoundAndWarnsOnTheHome() {
            val playing = openPlaying()
            repository.failSaving(1)

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.leaveResult()
            settle()

            val home = stateAs<Home>()
            assertThat(home.saveFailure).isEqualTo(DISK_FULL)
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 2")
        }

        @Test
        fun theWarningDisappearsAtTheFirstSuccessfulSave() {
            val playing = openPlaying()
            repository.failSaving(1)
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.leaveResult()
            model.openNextMatch()
            model.play()
            settle()
            val second = stateAs<Playing>()

            model.finishMatch(second.matchKey, summaryOf(Score(0, 0)))
            model.leaveResult()
            settle()

            val home = stateAs<Home>()
            assertThat(home.saveFailure).isNull()
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 3")
        }

        @Test
        fun theRealSimulatorClosesTheRoundWithTheDeliveredResult() {
            val season = seasonWithUser()
            val simulator = LeagueSimulator.standard()
            newModelWithRealSimulator(season, simulator)
            model.continueSaved()
            model.openNextMatch()
            model.play()
            settle()
            val playing = stateAs<Playing>()

            model.finishMatch(playing.matchKey, summaryOf(Score(3, 2)))
            model.leaveResult()
            settle()

            val saved = repository.savedSeason()
            assertThat(saved.closedRoundCount()).isEqualTo(1)
            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 2")
        }
    }

    @Nested
    @Timeout(120)
    inner class ShowingTheMatchRatings {

        @Test
        fun theRatingsOfAFinishedMatchOpenAndBackReturnsToTheMatch() {
            val playing = openPlaying()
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
            openHomeOnSavedSeason()
            model.openNextMatch()
            settle()
            val nextMatch = state()

            model.showRatings()
            settle()

            assertThat(state()).isEqualTo(nextMatch)
        }
    }

    @Nested
    @Timeout(120)
    inner class ShowingTheMatchAnalysis {

        @Test
        fun theAnalysisOfAFinishedMatchOpensFromTheUserSideAndBackReturnsToTheMatch() {
            val playing = openPlaying()
            model.finishMatch(playing.matchKey, analysedSummary())
            settle()
            val finished = state()

            model.showAnalysis()
            settle()

            val sheet = stateAs<MatchAnalysisSheet>()
            assertThat(sheet.viewpoint).isEqualTo(playing.match.userSide())
            assertThat(sheet.homeName).isEqualTo(playing.match.home().name())
            assertThat(sheet.awayName).isEqualTo(playing.match.away().name())

            model.back()
            settle()

            assertThat(state()).isEqualTo(finished)
        }

        @Test
        fun theAnalysisDoesNotOpenForASuspendedMatch() {
            val playing = openPlaying()
            model.finishMatch(playing.matchKey, analysedSummary(suspended = true))
            settle()
            val finished = state()

            model.showAnalysis()
            settle()

            assertThat(state()).isEqualTo(finished)
        }

        @Test
        fun theAnalysisDoesNotOpenWhenTheFinishedMatchHasNone() {
            val playing = openPlaying()
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()
            val finished = state()

            model.showAnalysis()
            settle()

            assertThat(state()).isEqualTo(finished)
        }
    }

    @Nested
    @Timeout(120)
    inner class OrderOfTheCommands {

        @Test
        fun theCommandsAreServedOnTheWorkerThreadAndNotOnTheCallingOne() {
            val playing = openPlaying()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()

            val workerThread = workerThread()
            assertThat(workerThread).isNotSameAs(Thread.currentThread())
            assertThat(closer.calls.map { call -> call.thread }).containsOnly(workerThread)
            assertThat(repository.threadsThatSaved).containsOnly(workerThread)
            assertThat(repository.threadsThatLoaded).containsOnly(workerThread)
        }

        @Test
        fun aCommandReturnsBeforeItRunsAndTheStateStaysUntilItsTurn() {
            val home = openHomeOnSavedSeason()
            val release = occupyTheWorker()

            model.openStandings()
            assertThat(state()).isEqualTo(home)

            release.countDown()
            settle()
            assertThat(state()).isInstanceOf(Standings::class.java)
        }

        @Test
        fun leavingQueuedBeforeTheDeliveryReturnsToTheSameRoundAndTheDeliveryIsIgnored() {
            val playing = openPlaying()
            val release = occupyTheWorker()

            model.leaveResult()
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            release.countDown()
            settle()

            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 1")
            assertThat(closer.calls).isEmpty()
            assertThat(repository.saveAttemptCount).isZero()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()
            assertThat(closer.calls).isEmpty()
        }

        @Test
        fun theDeliveryQueuedBeforeLeavingClosesAndSavesOnceThenOpensTheNextRound() {
            val playing = openPlaying()
            val release = occupyTheWorker()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.leaveResult()
            release.countDown()
            settle()

            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 2")
            assertThat(closer.calls).hasSize(1)
            assertThat(closer.calls.single().stateAtEntry)
                .isEqualTo(playing.copy(roundClosing = RoundClosing.IN_PROGRESS))
            assertThat(repository.savedCount).isEqualTo(1)
        }

        @Test
        fun abandoningQueuedAfterTheDeliveryBehavesLikeLeavingTheResult() {
            val playing = openPlaying()
            val release = occupyTheWorker()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.abandonMatch()
            release.countDown()
            settle()

            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 2")
            assertThat(repository.savedCount).isEqualTo(1)
        }

        @Test
        fun leavingQueuedAfterAFailedClosureShowsTheRoundErrorAndBackReturnsHome() {
            val playing = openPlaying()
            closer.failure = IllegalArgumentException("simulation failed")
            val release = occupyTheWorker()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.leaveResult()
            release.countDown()
            settle()
            assertThat(state()).isEqualTo(RoundFailed("simulation failed"))

            model.back()
            settle()
            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 1")
        }

        @Test
        fun abandoningQueuedAfterAFailedClosureShowsTheRoundError() {
            val playing = openPlaying()
            closer.failure = IllegalArgumentException("simulation failed")
            val release = occupyTheWorker()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.abandonMatch()
            release.countDown()
            settle()

            assertThat(state()).isEqualTo(RoundFailed("simulation failed"))
        }

        @Test
        fun leavingQueuedAfterAFailedSaveOpensTheNextRoundWithTheWarning() {
            val playing = openPlaying()
            repository.failSaving(1)
            val release = occupyTheWorker()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            model.leaveResult()
            release.countDown()
            settle()

            val home = stateAs<Home>()
            assertThat(home.saveFailure).isEqualTo(DISK_FULL)
            assertThat(home.home.roundHeading()).isEqualTo("Giornata 2")
        }

        @Test
        fun noOrderOfDeliveryAndLeavingLeavesTheUserOnThePlayingScreen() {
            val orders = listOf(
                listOf("finish", "leave"),
                listOf("finish", "abandon"),
                listOf("leave", "finish"),
                listOf("abandon", "finish"),
            )
            orders.forEach { order ->
                val playing = openPlaying()
                val release = occupyTheWorker()

                order.forEach { command -> send(command, playing) }
                release.countDown()
                settle()

                assertThat(state()).isInstanceOf(Home::class.java)
            }
        }
    }

    @Nested
    @Timeout(120)
    inner class UnexpectedErrors {

        @Test
        fun anUnexpectedSaveErrorDuringTheClosureKeepsTheRoundClosedWithTheWarning() {
            val playing = openPlaying()
            repository.failSaving(1) { IllegalStateException("save broke") }

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()
            assertThat(state()).isEqualTo(playing.copy(roundClosing = RoundClosing.DONE))

            model.leaveResult()
            settle()
            assertThat(stateAs<Home>().saveFailure).isEqualTo("save broke")
            assertThat(stateAs<Home>().home.roundHeading()).isEqualTo("Giornata 2")
        }

        @Test
        fun anUnexpectedSimulationErrorGivesFailedAndThenTheRoundError() {
            val playing = openPlaying()
            closer.failure = RuntimeException("sim broke")

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()
            assertThat(state()).isEqualTo(playing.copy(roundClosing = RoundClosing.FAILED))

            model.leaveResult()
            settle()
            assertThat(state()).isEqualTo(RoundFailed("sim broke"))
        }

        @Test
        fun anErrorOfTheSeedGeneratorGivesLeagueFailedAndBackReturnsToTheStartScreen() {
            newModel()
            seeds.failure = RuntimeException("no seed")

            model.start(LeagueStart.GENERATED)
            settle()
            assertThat(state()).isEqualTo(LeagueFailed("no seed"))

            model.back()
            settle()
            assertThat(state()).isEqualTo(Start(saveAvailable = false, pendingOverwrite = null))
        }

        @Test
        fun anErrorThatIsNotAnExceptionGivesLeagueFailedAndTheWorkerKeepsServing() {
            newModel()
            seeds.failure = AssertionError("seed broke")

            model.start(LeagueStart.GENERATED)
            settle()
            assertThat(state()).isEqualTo(LeagueFailed("seed broke"))

            model.back()
            settle()
            assertThat(state()).isEqualTo(Start(saveAvailable = false, pendingOverwrite = null))
        }

        @Test
        fun anErrorThatIsNotAnExceptionInTheSimulationGivesFailed() {
            val playing = openPlaying()
            closer.failure = NoClassDefFoundError("missing")

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()

            assertThat(state()).isEqualTo(playing.copy(roundClosing = RoundClosing.FAILED))
        }

        @Test
        fun anUnexpectedLoadErrorGivesUnreadable() {
            newModel(seasonWithUser())
            repository.failLoadingWith(RuntimeException("load broke"))

            model.continueSaved()
            settle()

            assertThat(state()).isEqualTo(LoadFailed(LoadProblem.UNREADABLE, "load broke"))
        }

        @Test
        fun anUnexpectedSaveErrorWhenConfirmingTheTeamOpensTheHomeWithTheWarning() {
            chooseFirstTeamOfAFreshLeague()
            repository.failSaving(1) { RuntimeException("save broke") }

            model.confirmTeam()
            settle()

            assertThat(stateAs<Home>().saveFailure).isEqualTo("save broke")
        }

        @Test
        fun afterAnErrorTheNextCommandIsServedAndNoFinalStateIsTransient() {
            newModel()
            seeds.failure = RuntimeException("no seed")
            model.start(LeagueStart.GENERATED)
            settle()
            assertThat(isTransient(state())).isFalse()

            model.back()
            seeds.failure = null
            startNewLeague(LeagueStart.BUNDLED)

            assertThat(state()).isInstanceOf(ChoosingTeam::class.java)
            assertThat(isTransient(state())).isFalse()
        }

        @Test
        fun afterAFailedClosureAndAFailedLoadNoFinalStateIsTransient() {
            val playing = openPlaying()
            closer.failure = RuntimeException("sim broke")
            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()
            assertThat(isTransient(state())).isFalse()

            model.leaveResult()
            model.back()
            model.back()
            repository.failLoadingWith(RuntimeException("load broke"))
            model.continueSaved()
            settle()

            assertThat(state()).isInstanceOf(LoadFailed::class.java)
            assertThat(isTransient(state())).isFalse()
        }

        private fun isTransient(current: LeagueScreenState): Boolean =
            current is Preparing || current is PastSeasons ||
                (current is Playing && current.roundClosing == RoundClosing.IN_PROGRESS)
    }

    @Nested
    @Timeout(120)
    inner class SaveFailures {

        @Test
        fun backWithAFailedSaveRetriesAndWhenItSucceedsReturnsToTheStartScreenWithTheSeasonSaved() {
            chooseFirstTeamOfAFreshLeague()
            repository.failSaving(1)
            model.confirmTeam()
            settle()
            assertThat(stateAs<Home>().saveFailure).isEqualTo(DISK_FULL)

            model.back()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = true, pendingOverwrite = null))
            assertThat(repository.savedSeason().league().userTeam()).isPresent()
        }

        @Test
        fun backWithAFailedSaveThatFailsAgainAsksConfirmationWithTheNewFailure() {
            val failed = homeWithAFailedSave()

            model.back()
            settle()

            val asking = stateAs<Home>()
            assertThat(asking.exitWithoutSaveRequested).isTrue()
            assertThat(asking.saveFailure).isEqualTo(DISK_FULL)
            assertThat(asking.home).isEqualTo(failed.home)
        }

        @Test
        fun theRetryShowsPreparingWhileItSaves() {
            homeWithAFailedSave()
            statesAtSaving.clear()

            model.back()
            settle()

            assertThat(statesAtSaving).containsExactly(Preparing(Preparation.SAVING))
        }

        @Test
        fun exitingAnywayReturnsToTheStartScreen() {
            homeWithAFailedSave()
            model.back()
            settle()

            model.confirmExitWithoutSave()
            settle()

            assertThat(state()).isEqualTo(Start(saveAvailable = false, pendingOverwrite = null))
        }

        @Test
        fun stayingClosesTheWindowAndKeepsTheWarning() {
            val failed = homeWithAFailedSave()
            model.back()
            settle()

            model.cancelExit()
            settle()

            assertThat(state()).isEqualTo(failed)
        }

        @Test
        fun backOnTheWindowActsLikeStaying() {
            val failed = homeWithAFailedSave()
            model.back()
            settle()

            model.back()
            settle()

            assertThat(state()).isEqualTo(failed)
        }

        @Test
        fun theWarningSurvivesAGiroOnTheStandingsAndTheNextBackRetries() {
            assertTheWarningSurvivesAndTheNextBackRetries { model.openStandings() }
        }

        @Test
        fun theWarningSurvivesAGiroOnTheSquadAndTheNextBackRetries() {
            assertTheWarningSurvivesAndTheNextBackRetries { model.openSquad() }
        }

        @Test
        fun theWarningSurvivesAGiroOnTheNextMatchAndTheNextBackRetries() {
            assertTheWarningSurvivesAndTheNextBackRetries { model.openNextMatch() }
        }

        @Test
        fun theWarningSurvivesAGiroOnTheRoundErrorAndTheNextBackRetries() {
            assertTheWarningSurvivesAndTheNextBackRetries {
                model.openNextMatch()
                model.play()
                settle()
                val playing = stateAs<Playing>()
                closer.failure = IllegalArgumentException("simulation failed")
                model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
                model.leaveResult()
            }
        }

        @Test
        fun theWarningSurvivesAnAbandonedMatch() {
            val failed = homeWithAFailedSave()
            model.openNextMatch()
            model.play()
            model.abandonMatch()
            settle()

            assertThat(state()).isEqualTo(failed)
        }

        private fun assertTheWarningSurvivesAndTheNextBackRetries(giro: () -> Unit) {
            val failed = homeWithAFailedSave()
            giro()
            settle()

            model.back()
            settle()
            assertThat(state()).isEqualTo(failed)

            model.back()
            settle()
            val asking = stateAs<Home>()
            assertThat(asking.exitWithoutSaveRequested).isTrue()
            assertThat(asking.saveFailure).isEqualTo(DISK_FULL)
        }

        private fun homeWithAFailedSave(): Home {
            chooseFirstTeamOfAFreshLeague()
            repository.failSaving(3)
            model.confirmTeam()
            model.openNextMatch()
            confirmTheNaturalLineupFromTheNextMatch()
            model.back()
            settle()
            return stateAs()
        }
    }

    @Nested
    @Timeout(120)
    inner class PlayingTheCupMatch {

        private val cupClosings = CopyOnWriteArrayList<Pair<UserMatch, KnockoutResult>>()

        @Test
        fun theHomeOffersTheCupMatchOfTheWaitingTurn() {
            val home = openHomeOnWaitingCupTurn()

            assertThat(home.home.nextMatchLine()).startsWith("Prossima partita (coppa)")
        }

        @Test
        fun theCupMatchIsPlayedInTheKnockoutFormat() {
            val playing = openCupPlaying()

            assertThat(playing.match.competition()).isEqualTo(MatchCompetition.CUP)
            assertThat(playing.match.format()).isEqualTo(MatchFormat.KNOCKOUT)
        }

        @Test
        fun theKnockoutResultOfTheSummaryClosesTheTurnOnceAndSavesTheSeason() {
            val playing = openCupPlaying()
            val userTeamName = userSquadOf(playing.match).name()
            val summary = knockoutSummaryWonBy(playing.match.userSide())

            model.finishMatch(playing.matchKey, summary)
            model.finishMatch(playing.matchKey, summary)
            settle()

            val saved = repository.savedSeason()
            val expectedState = playing.copy(roundClosing = RoundClosing.DONE)
            assertThat(state()).isEqualTo(expectedState)
            assertThat(cupClosings).hasSize(1)
            assertThat(repository.savedCount).isEqualTo(1)
            assertThat(saved.pendingCupTurn()).isEmpty()
            assertThat(saved.cup().closedTurns()).hasSize(1)
            assertThat(saved.cupSurvivors()).contains(userTeamName)
        }

        @Test
        fun theTurnIsClosedWithTheResultAndNotWithAnotherRoundOfTheLeague() {
            val playing = openCupPlaying()
            val summary = knockoutSummaryWonBy(playing.match.userSide())

            model.finishMatch(playing.matchKey, summary)
            settle()

            val closing = cupClosings.single()
            val deliveredResult = summary.knockoutResult().orElseThrow()
            assertThat(closing.first.round()).isEqualTo(playing.match.round())
            assertThat(closing.second).isEqualTo(deliveredResult)
            assertThat(closer.calls).isEmpty()
        }

        @Test
        fun afterTheCupMatchTheHomeOffersTheNextRoundOfTheLeague() {
            val playing = openCupPlaying()
            val summary = knockoutSummaryWonBy(playing.match.userSide())
            model.finishMatch(playing.matchKey, summary)

            model.leaveResult()
            settle()

            val home = stateAs<Home>()
            assertThat(home.home.nextMatchLine()).doesNotContain("(coppa)")
        }

        @Test
        fun aUserEliminatedInTheCupNeverSeesACupMatchAgain() {
            val playing = openCupPlaying()
            val opponent = playing.match.userSide().opposite()
            val userTeamName = userSquadOf(playing.match).name()

            model.finishMatch(playing.matchKey, knockoutSummaryWonBy(opponent))
            model.leaveResult()
            model.openNextMatch()
            settle()

            val saved = repository.savedSeason()
            assertThat(saved.cupSurvivors()).doesNotContain(userTeamName)
            assertThat(stateAs<NextMatch>().home.nextMatchLine()).doesNotContain("(coppa)")
        }

        @Test
        fun aCupMatchWithoutAKnockoutResultFailsTheRoundAndSavesNothing() {
            val playing = openCupPlaying()

            model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            settle()

            val expectedState = playing.copy(roundClosing = RoundClosing.FAILED)
            assertThat(state()).isEqualTo(expectedState)
            assertThat(repository.savedCount).isZero()
        }

        @Test
        fun aSeasonWithACupOffersItAndOpensTheTableBeforeAnyTurnIsClosed() {
            val home = openHomeOnWaitingCupTurn()

            model.openCup()
            settle()

            val cup = stateAs<CupBoard>()
            assertThat(home.home.hasCup()).isTrue()
            assertThat(cup.board.mode()).isEqualTo(CupViewMode.TABLE)
            assertThat(cup.selectedView).isEqualTo(CupViewMode.TABLE)
            assertThat(cup.board.turns()).isEmpty()
            assertThat(cup.selectedTurn).isZero()
        }

        @Test
        fun theCupOpensOnTheLatestClosedTurn() {
            val cup = openCupBoardOf(seasonWithClosedCupTurns(2))

            assertThat(cup.board.turns()).hasSize(2)
            assertThat(cup.selectedTurn).isEqualTo(1)
        }

        @Test
        fun aClosedTurnOtherThanTheLatestCanBeSelected() {
            val cup = openCupBoardOf(seasonWithClosedCupTurns(2))

            model.selectCupTurn(0)
            settle()

            assertThat(state()).isEqualTo(cup.copy(selectedTurn = 0))
        }

        @Test
        fun aTurnOutOfRangeIsIgnored() {
            val cup = openCupBoardOf(seasonWithClosedCupTurns(2))

            model.selectCupTurn(2)
            model.selectCupTurn(-1)
            settle()

            assertThat(state()).isEqualTo(cup)
        }

        @Test
        fun aCupInTheClosedRoundOfSixteenOpensAsTheBracketOnItsLatestTurn() {
            val cup = openCupBoardOf(seasonInTheClosedRoundOfSixteen())

            assertThat(cup.board.mode()).isEqualTo(CupViewMode.BRACKET)
            assertThat(cup.selectedView).isEqualTo(CupViewMode.BRACKET)
            assertThat(cup.board.bracketColumns()).isNotEmpty()
            assertThat(cup.board.turns()).hasSize(3)
            assertThat(cup.selectedTurn).isEqualTo(2)
        }

        @Test
        fun theBracketCanBeLeftForTheTableAndReachedAgain() {
            val bracket = openCupBoardOf(seasonInTheClosedRoundOfSixteen())

            model.selectCupView(CupViewMode.TABLE)
            settle()
            val table = stateAs<CupBoard>()
            model.selectCupView(CupViewMode.BRACKET)
            settle()

            assertThat(table).isEqualTo(bracket.copy(selectedView = CupViewMode.TABLE))
            assertThat(state()).isEqualTo(bracket)
        }

        @Test
        fun aTurnCanBeSelectedInTheTableOfABracket() {
            val bracket = openCupBoardOf(seasonInTheClosedRoundOfSixteen())

            model.selectCupView(CupViewMode.TABLE)
            model.selectCupTurn(0)
            settle()

            val expected = bracket.copy(selectedView = CupViewMode.TABLE, selectedTurn = 0)
            assertThat(state()).isEqualTo(expected)
        }

        @Test
        fun theBracketCannotBeSelectedWhileTheCupIsShownAsATable() {
            val closedTurnCup = openCupBoardAfterTheUserWinsTheTurn()

            model.selectCupView(CupViewMode.BRACKET)
            settle()

            assertThat(state()).isEqualTo(closedTurnCup)
            assertThat(closedTurnCup.board.bracketColumns()).isEmpty()
        }

        @Test
        fun backFromTheCupReturnsToTheHome() {
            val home = openHomeOnWaitingCupTurn()
            model.openCup()

            model.back()
            settle()

            assertThat(state()).isEqualTo(home)
        }

        @Test
        fun theCupCannotBeOpenedFromAnotherScreen() {
            openHomeOnWaitingCupTurn()
            model.openNextMatch()
            settle()
            val nextMatch = state()

            model.openCup()
            settle()

            assertThat(state()).isEqualTo(nextMatch)
        }

        private fun openCupBoardAfterTheUserWinsTheTurn(): CupBoard {
            val playing = openCupPlaying()
            model.finishMatch(playing.matchKey, knockoutSummaryWonBy(playing.match.userSide()))
            model.leaveResult()
            model.openCup()
            settle()
            return stateAs()
        }

        private fun openCupBoardOf(season: Season): CupBoard {
            newModelRecordingCupClosings(season)
            model.continueSaved()
            model.openCup()
            settle()
            return stateAs()
        }

        private fun openHomeOnWaitingCupTurn(): Home {
            newModelRecordingCupClosings(seasonWithTheUserInTheWaitingCupTurn())
            model.continueSaved()
            settle()
            return stateAs()
        }

        private fun openCupPlaying(): Playing {
            openHomeOnWaitingCupTurn()
            model.openNextMatch()
            model.play()
            settle()
            return stateAs()
        }

        private fun newModelRecordingCupClosings(saved: Season) {
            repository = InMemorySeasonRepository(saved)
            val newLeagues = NewLeagueFactory(sharedLeagueFactory) { seeds.next() }
            val presenter = LeaguePresenter.italian()
            val planner = UserMatchPlanner.standard()
            val standard = quietPastProgression()
            val recording = { season: Season, match: UserMatch, result: KnockoutResult ->
                cupClosings.add(match to result)
                standard.closeCupTurn(season, match, result)
            }
            val progression = SeasonProgression(closer::close, recording, standard.startNextSeason, ::playQuietPast)
            model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        }
    }

    private fun userSquadOf(match: UserMatch): Squad =
        if (match.userSide() == MatchSide.HOME) match.home() else match.away()

    private fun incidentOfTheUserSideIn(match: UserMatch): MatchIncident.Injured {
        val injured = userSquadOf(match).players().first()
        return MatchIncident.Injured(match.userSide(), injured, InjurySeverity.LIGHT)
    }

    private fun newModel(
        saved: Season? = null,
        presenter: LeaguePresenter = LeaguePresenter.italian(),
        playPast: (League, PastProgressListener) -> Season = ::playQuietPast,
    ) {
        repository = InMemorySeasonRepository(saved) { statesAtSaving.add(model.state.value) }
        val newLeagues = NewLeagueFactory(sharedLeagueFactory) { seeds.next() }
        val planner = UserMatchPlanner.standard()
        val progression = progressionClosingRoundsAndPlayingThePastWith(closer::close, playPast)
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
    }

    private fun newModelWithRealSimulator(saved: Season, simulator: LeagueSimulator) {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(sharedLeagueFactory) { seeds.next() }
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        val progression = progressionClosingRoundsWith(simulator::playRound)
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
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

    private fun workerThread(): Thread {
        val reading = executor.submit(Callable { Thread.currentThread() })
        return reading.get(WAIT_SECONDS, TimeUnit.SECONDS)
    }

    private fun occupyTheWorker(): CountDownLatch {
        val release = CountDownLatch(1)
        val occupied = CountDownLatch(1)
        executor.execute {
            occupied.countDown()
            release.await(WAIT_SECONDS, TimeUnit.SECONDS)
        }
        assertThat(occupied.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue()
        return release
    }

    private fun send(command: String, playing: Playing) {
        when (command) {
            "finish" -> model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
            "leave" -> model.leaveResult()
            "abandon" -> model.abandonMatch()
            else -> error("unknown command $command")
        }
    }

    private fun firstTeamOffered(choosing: ChoosingTeam): String =
        choosing.choice.groups().first().teams().first().teamName()

    private fun secondTeamOffered(choosing: ChoosingTeam): String =
        choosing.choice.groups().flatMap { group -> group.teams() }[1].teamName()

    private fun startNewLeague(kind: LeagueStart) {
        model.start(kind)
        settle()
    }

    private fun chooseFirstTeamOfAFreshLeague(): ChoosingTeam {
        newModel()
        startNewLeague(LeagueStart.BUNDLED)
        val offered = stateAs<ChoosingTeam>()
        model.selectTeam(firstTeamOffered(offered))
        settle()
        return offered
    }

    private fun confirmTheNaturalLineupFromTheNextMatch() {
        model.openLineup()
        settle()
        val lineup = stateAs<Lineup>()
        NaturalLineups.assignmentsOf(lineup.desk).forEach { assignment ->
            model.selectLetter(assignment.second)
            model.tapPlayer(assignment.first)
        }
        model.confirmLineup()
        settle()
    }

    private fun openHomeOnSavedSeason(closedRounds: Int = 0): Home {
        newModel(seasonWithUser(closedRounds))
        model.continueSaved()
        settle()
        return stateAs()
    }

    private fun openPlaying(closedRounds: Int = 0): Playing {
        openHomeOnSavedSeason(closedRounds)
        model.openNextMatch()
        model.play()
        settle()
        return stateAs()
    }

    private fun replay(): Playing {
        model.abandonMatch()
        model.openNextMatch()
        model.play()
        settle()
        return stateAs()
    }

    private fun friendlyKeys(): List<String> {
        val navigation = MatchNavigationViewModel()
        return listOf(1L, 2L, 3L, 4L).map { seed ->
            navigation.startMatch(seed)
            navigation.match.value!!.key
        }
    }
}
