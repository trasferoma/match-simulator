package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundAvailability
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundFailed
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.Player
import org.tasktelemetry.matchsimulator.league.availability.Absence
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause
import org.tasktelemetry.matchsimulator.league.availability.Absences
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.MatchResult
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.summary.MatchIncident
import org.tasktelemetry.matchsimulator.summary.MatchSummary

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "round-availability-test-worker"
private const val SEED = 12345L
private const val RETURN_ROUND_AFTER_THE_FIRST = 2

@Timeout(120)
class RoundAvailabilityViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val bundledLeague by lazy { LeagueFactory.standard().bundled() }
    private val presenter = LeaguePresenter.italian()
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun afterALeagueMatchWithANewInjuryAndNothingElseThePageComesBeforeTheHome() {
        val playing = openPlaying(seasonInProgress())
        val injured = injuredOutsideTheLineup(playing.match)

        finishAndLeave(playing, summaryWith(listOf(injured)))
        val page = stateAs<RoundAvailability>()

        val saved = repository.savedSeason()
        val expected = presenter.availabilityAfterRoundOf(Absences.none(), saved).orElseThrow()
        assertThat(page.view).isEqualTo(expected)
        assertThat(page.view.groups()).hasSize(1)
        assertThat(page.view.groups().single().lines().single()).startsWith(injured.player().name())
    }

    @Test
    fun theDoneButtonOfThePageReturnsToTheHome() {
        val playing = openPlaying(seasonInProgress())
        finishAndLeave(playing, summaryWith(listOf(injuredOutsideTheLineup(playing.match))))
        stateAs<RoundAvailability>()

        model.back()
        settle()

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun aPlayerWhoseAbsenceEndsWithTheNextRoundReturnsOnThePage() {
        val absent = playerOutsideTheLineup()
        val before = Absence(AbsenceCause.INJURED, RETURN_ROUND_AFTER_THE_FIRST)
        val absencesBefore = Absences.none().with(bundledLeague.idOf(userTeam(), absent.name()), before)
        val playing = openPlaying(seasonWith(absencesBefore))

        finishAndLeave(playing, summaryOf(Score(1, 0)))
        val page = stateAs<RoundAvailability>()

        val saved = repository.savedSeason()
        val expected = presenter.availabilityAfterRoundOf(absencesBefore, saved).orElseThrow()
        assertThat(page.view).isEqualTo(expected)
        assertThat(page.view.groups()).hasSize(1)
        assertThat(page.view.groups().single().lines().single()).startsWith(absent.name())
    }

    @Test
    fun withNoReturnAndNoNewAbsenceTheHomeComesDirectly() {
        val playing = openPlaying(seasonInProgress())

        finishAndLeave(playing, summaryOf(Score(1, 0)))

        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun afterACupMatchTheHomeComesDirectly() {
        val playing = openPlaying(seasonWithTheUserInTheWaitingCupTurn())
        val summary = knockoutSummaryWonBy(playing.match.userSide())

        finishAndLeave(playing, summary)

        assertThat(playing.match.competition()).isEqualTo(MatchCompetition.CUP)
        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun afterTheLastRoundOfTheSeasonTheHomeComesDirectlyEvenWithANewInjury() {
        val playing = openPlaying(seasonOnItsLastRound())
        val injured = injuredOutsideTheLineup(playing.match)

        finishAndLeave(playing, summaryWith(listOf(injured)))
        leaveAnyManagementMessage()

        assertThat(repository.savedSeason().isOver()).isTrue()
        assertThat(state()).isInstanceOf(Home::class.java)
    }

    @Test
    fun whenTheClosingFailsTheFailureScreenComesAndNotThePage() {
        val failing = progressionClosingRoundsWith { _, _ -> error("the round cannot be closed") }
        val playing = openPlaying(seasonInProgress(), failing)

        finishAndLeave(playing, summaryWith(listOf(injuredOutsideTheLineup(playing.match))))

        assertThat(state()).isInstanceOf(RoundFailed::class.java)
    }

    @Test
    fun aCupMatchAfterALeagueMatchWithAPageDoesNotInheritThePage() {
        val first = openPlaying(seasonOneRoundBeforeTheCupTurnOfTheUser())
        finishAndLeave(first, summaryWith(listOf(injuredOutsideTheLineup(first.match))))
        stateAs<RoundAvailability>()
        model.back()
        model.openNextMatch()
        model.play()
        settle()
        val cup = stateAs<Playing>()

        finishAndLeave(cup, knockoutSummaryWonBy(cup.match.userSide()))

        assertThat(cup.match.competition()).isEqualTo(MatchCompetition.CUP)
        assertThat(state()).isInstanceOf(Home::class.java)
    }

    private fun finishAndLeave(playing: Playing, summary: MatchSummary) {
        model.finishMatch(playing.matchKey, summary)
        model.leaveResult()
        settle()
    }

    private fun leaveAnyManagementMessage() {
        model.continueAfterManagementMessage()
        settle()
    }

    private fun injuredOutsideTheLineup(match: UserMatch): MatchIncident.Injured {
        val squad = userSquadOf(match)
        val lineup = repository.savedSeason().userLineup().orElseThrow()
        val injured = firstPlayerOutside(lineup, squad)
        return MatchIncident.Injured(match.userSide(), injured, InjurySeverity.LIGHT)
    }

    private fun playerOutsideTheLineup(): Player {
        val squad = bundledLeague.teamNamed(userTeam()).squad()
        val lineup = NaturalLineups.draftFor(squad)
        return firstPlayerOutside(lineup, squad)
    }

    private fun firstPlayerOutside(lineup: LineupDraft, squad: Squad): Player {
        val inTheLineup = lineup.letters().keys.map { player -> player.name() }
        return squad.players().first { player -> player.name() !in inTheLineup }
    }

    private fun userSquadOf(match: UserMatch): Squad =
        if (match.userSide() == MatchSide.HOME) match.home() else match.away()

    private fun userTeam(): String = bundledLeague.groups().first().teamNames().first()

    private fun seasonInProgress(): Season = seasonWith(Absences.none())

    private fun seasonWith(absences: Absences): Season {
        val league = bundledLeague.withUserTeam(userTeam())
        val lineup = NaturalLineups.draftFor(league.teamNamed(userTeam()).squad())
        return Season(league, emptyList(), absences, lineup)
    }

    private fun seasonOnItsLastRound(): Season {
        val totalRounds = fullyPlayedSeason().closedRoundCount()
        val season = seasonInProgress()
        repeat(totalRounds - 1) { closeRoundWithoutGoals(season) }
        return season
    }

    private fun fullyPlayedSeason(): Season {
        val season = seasonInProgress()
        while (!season.isOver()) {
            closeRoundWithoutGoals(season)
        }
        return season
    }

    private fun seasonWithTheUserInTheWaitingCupTurn(): Season {
        val teamName = teamWhoseUserPlaysTheWaitingCupTurn()
        return seasonWaitingForTheCupTurnOf(teamName)
    }

    private fun seasonOneRoundBeforeTheCupTurnOfTheUser(): Season {
        val teamName = teamWhoseUserPlaysTheWaitingCupTurn()
        val roundsBeforeTheTurn = seasonWaitingForTheCupTurnOf(teamName).closedRoundCount() - 1
        val season = startedSeasonOf(teamName)
        repeat(roundsBeforeTheTurn) { closeRoundWithoutGoals(season) }
        return season
    }

    private fun teamWhoseUserPlaysTheWaitingCupTurn(): String {
        val teamNames = bundledLeague.groups().flatMap { group -> group.teamNames() }
        return teamNames.first { teamName -> userPlaysTheWaitingCupTurn(seasonWaitingForTheCupTurnOf(teamName)) }
    }

    private fun seasonWaitingForTheCupTurnOf(teamName: String): Season {
        val season = startedSeasonOf(teamName)
        while (season.pendingCupTurn().isEmpty) {
            closeRoundWithoutGoals(season)
        }
        return season
    }

    private fun startedSeasonOf(teamName: String): Season {
        val league = bundledLeague.withUserTeam(teamName)
        val season = Season.started(league)
        val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(teamName).squad())
        season.confirmUserLineup(lineup, emptyList())
        return season
    }

    private fun userPlaysTheWaitingCupTurn(season: Season): Boolean {
        val planned = UserMatchPlanner.standard().nextUserMatch(season)
        return planned.map { match -> match.competition() == MatchCompetition.CUP }.orElse(false)
    }

    private fun closeRoundWithoutGoals(season: Season) {
        val round = season.nextRound()
        val fixtures = season.league().groups().flatMap { group -> group.calendar().fixturesOf(round) }
        val results = fixtures.map { fixture -> MatchResult(round, fixture.home(), fixture.away(), 0, 0) }
        season.closeRound(results)
    }

    private fun openPlaying(
        saved: Season,
        progression: SeasonProgression = SeasonProgression.standard(),
    ): Playing {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.continueSaved()
        model.openNextMatch()
        model.play()
        settle()
        return stateAs()
    }

    private fun state(): LeagueScreenState = model.state.value

    private inline fun <reified T : LeagueScreenState> stateAs(): T {
        val current = model.state.value
        assertThat(current).isInstanceOf(T::class.java)
        return current as T
    }

    private fun settle() {
        executor.submit(Runnable {}).get(SETTLE_SECONDS, TimeUnit.SECONDS)
    }
}

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
