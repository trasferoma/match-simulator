package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ManagementMessageSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundAvailability
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TrackedTeamsSheet
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile
import org.tasktelemetry.matchsimulator.league.model.MatchResult
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.TeamTrackingView
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams
import org.tasktelemetry.matchsimulator.league.tracking.TrackingProfile
import org.tasktelemetry.matchsimulator.summary.MatchIncident
import org.tasktelemetry.matchsimulator.summary.MatchSummary

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "tracked-teams-test-worker"
private const val SEED = 12345L
private const val PROMOTED_TO = "Serie Z"
private const val OPENING_APPROVAL_TENTHS = 500

@Timeout(120)
class TrackedTeamsViewModelTest {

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
    fun theButtonAlternatesTrackedAndNotTrackedAndEveryPressIsSaved() {
        val other = otherTeam()
        val sheet = openSheetOfAnotherTeam(startedSeason(), other)

        model.toggleTracking()
        settle()
        val tracked = stateAs<TeamSheet>()
        val savedAfterTracking = repository.savedSeason().trackedTeams().names()
        model.toggleTracking()
        settle()
        val untracked = stateAs<TeamSheet>()
        val savedAfterUntracking = repository.savedSeason().trackedTeams().names()

        assertThat(trackingOf(sheet).tracked()).isFalse()
        assertThat(trackingOf(tracked).tracked()).isTrue()
        assertThat(savedAfterTracking).containsExactly(other)
        assertThat(trackingOf(untracked).tracked()).isFalse()
        assertThat(savedAfterUntracking).isEmpty()
    }

    @Test
    fun backFromTheSheetTheStandingsShowTheTrackingJustChanged() {
        val other = otherTeam()
        openSheetOfAnotherTeam(startedSeason(), other)

        model.toggleTracking()
        settle()
        model.back()
        settle()

        val lines = stateAs<Standings>().board.tables().flatMap { table -> table.lines() }
        val trackedNames = lines.filter { line -> line.tracked() }.map { line -> line.teamName() }
        assertThat(trackedNames).containsExactly(other)
    }

    @Test
    fun withTheMaximumTrackedTheButtonOfAnotherTeamIsDisabledAndPressingItDoesNothing() {
        val other = otherTeam()
        val full = startedSeason().withTracked(*teamsOtherThan(userTeam(), other).take(maximumTracked()).toTypedArray())
        val sheet = openSheetOfAnotherTeam(full, other)
        val savesBefore = repository.savedCount

        model.toggleTracking()
        settle()

        assertThat(trackingOf(sheet).enabled()).isFalse()
        assertThat(state()).isSameAs(sheet)
        assertThat(repository.savedCount).isEqualTo(savesBefore)
        assertThat(repository.savedSeason().trackedTeams().size()).isEqualTo(maximumTracked())
    }

    @Test
    fun theSheetOpenedDuringTheInitialChoiceOfTheTeamHasNoTrackingButton() {
        val choosing = chooseFromAFreshLeague()
        val offered = choosing.choice.groups().flatMap { group -> group.teams() }[1].teamName()

        model.openTeamDetail(offered)
        settle()

        assertThat(stateAs<TeamSheet>().tracking).isNull()
    }

    @ParameterizedTest
    @EnumSource(Destination::class)
    fun theTrackedTeamsComeAfterTheManagementMessageAndBeforeTheDestination(destination: Destination) {
        val playing = openPlayingWithAPromotionPeakOnClosing(trackingOtherTeam())

        finishAndLeave(playing, summaryLeadingTo(destination, playing.match))
        val message = stateAs<ManagementMessageSheet>()
        val tracked = message.next as TrackedTeamsSheet

        val expected = presenter.trackedTeamsAfterRoundOf(repository.savedSeason()).orElseThrow()
        assertThat(tracked.view).isEqualTo(expected)
        assertThat(tracked.next).isInstanceOf(classOf(destination))
    }

    @ParameterizedTest
    @CsvSource("CONTINUE,ABSENCES", "CONTINUE,HOME", "BACK,ABSENCES", "BACK,HOME")
    fun continueAndBackLeaveTheTrackedTeamsForTheSameDestination(leaving: Leaving, destination: Destination) {
        val playing = openPlayingWithAPromotionPeakOnClosing(trackingOtherTeam())
        finishAndLeave(playing, summaryLeadingTo(destination, playing.match))
        model.continueAfterManagementMessage()
        settle()
        val sheet = stateAs<TrackedTeamsSheet>()

        leave(leaving)
        settle()

        assertThat(state()).isEqualTo(sheet.next)
        assertThat(state()).isInstanceOf(classOf(destination))
    }

    @Test
    fun aTeamTrackedFromTheRatingsSheetOfTheResultAppearsInTheTrackedTeamsPage() {
        val other = otherTeam()
        val playing = openPlayingWithAPromotionPeakOnClosing(startedSeason())
        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
        model.showRatings()
        model.openTeamDetail(other)
        model.toggleTracking()
        model.back()
        model.back()
        model.leaveResult()
        model.continueAfterManagementMessage()
        settle()

        val tracked = stateAs<TrackedTeamsSheet>()

        val expected = presenter.trackedTeamsAfterRoundOf(repository.savedSeason()).orElseThrow()
        assertThat(repository.savedSeason().trackedTeams().names()).containsExactly(other)
        assertThat(tracked.view).isEqualTo(expected)
    }

    @Test
    fun aCupMatchAfterALeagueMatchWithTheTrackedTeamsPageDoesNotInheritThePage() {
        val saved = seasonOneRoundBeforeTheCupTurnOfTheUser()
        val first = openPlaying(saved.withTracked(firstTeamOtherThan(saved.league().userTeamName())))
        finishAndLeave(first, summaryOf(Score(1, 0)))
        leaveSalesAndMessageIfAny()
        stateAs<TrackedTeamsSheet>()
        model.continueAfterTrackedTeams()
        model.openNextMatch()
        model.play()
        settle()
        val cup = stateAs<Playing>()

        finishAndLeave(cup, knockoutSummaryWonBy(cup.match.userSide()))

        assertThat(cup.match.competition()).isEqualTo(MatchCompetition.CUP)
        assertThat(state()).isInstanceOf(Home::class.java)
    }

    private fun leave(leaving: Leaving) {
        when (leaving) {
            Leaving.CONTINUE -> model.continueAfterTrackedTeams()
            Leaving.BACK -> model.back()
        }
    }

    private fun summaryLeadingTo(destination: Destination, match: UserMatch): MatchSummary =
        when (destination) {
            Destination.ABSENCES -> summaryWith(listOf(newInjuryOf(match)))
            Destination.HOME -> summaryOf(Score(1, 0))
        }

    private fun classOf(destination: Destination): Class<out LeagueScreenState> =
        when (destination) {
            Destination.ABSENCES -> RoundAvailability::class.java
            Destination.HOME -> Home::class.java
        }

    private fun newInjuryOf(match: UserMatch): MatchIncident.Injured {
        val squad = if (match.userSide() == MatchSide.HOME) match.home() else match.away()
        val lineup = NaturalLineups.draftFor(squad)
        val inTheLineup = lineup.letters().keys.map { player -> player.name() }
        val injured = squad.players().first { player -> player.name() !in inTheLineup }
        return MatchIncident.Injured(match.userSide(), injured, InjurySeverity.LIGHT)
    }

    private fun finishAndLeave(playing: Playing, summary: MatchSummary) {
        model.finishMatch(playing.matchKey, summary)
        model.leaveResult()
        settle()
    }

    private fun leaveSalesAndMessageIfAny() {
        model.continueAfterRoundSales()
        model.continueAfterManagementMessage()
        settle()
    }

    private fun trackingOf(sheet: TeamSheet): TeamTrackingView = checkNotNull(sheet.tracking)

    private fun userTeam(): String = bundledLeague.groups().first().teamNames().first()

    private fun otherTeam(): String = bundledLeague.groups().first().teamNames()[1]

    private fun maximumTracked(): Int = TrackingProfile.defaults().maxTeams()

    private fun teamsOtherThan(vararg excluded: String): List<String> {
        val teamNames = bundledLeague.groups().flatMap { group -> group.teamNames() }
        return teamNames.filter { teamName -> teamName !in excluded }
    }

    private fun firstTeamOtherThan(excluded: String): String = teamsOtherThan(excluded).first()

    private fun trackingOtherTeam(): Season = startedSeason().withTracked(otherTeam())

    private fun Season.withTracked(vararg teamNames: String): Season {
        val tracked = teamNames.fold(TrackedTeams.none()) { teams, teamName -> teams.with(teamName) }
        recordTrackedTeams(tracked)
        return this
    }

    private fun startedSeason(): Season = startedSeasonOf(userTeam())

    private fun startedSeasonOf(teamName: String): Season {
        val league = bundledLeague.withUserTeam(teamName)
        val season = Season.started(league)
        val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(teamName).squad())
        season.confirmUserLineup(lineup, emptyList())
        return season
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

    private fun progressionClosingRoundsWithAPromotionPeak(): SeasonProgression {
        val standard = SeasonProgression.standard()
        return progressionClosingRoundsWith { season, result ->
            standard.closeRound(season, result)
            season.recordManagementApproval(approvalWithAPromotionPeak())
        }
    }

    private fun approvalWithAPromotionPeak(): ManagementApproval {
        val promotionTenths = ManagementProfile.defaults().milestones().promotionTenths()
        val peak = ApprovalChange(ApprovalReason.PROMOTION, promotionTenths, listOf(PROMOTED_TO))
        return ManagementApproval(OPENING_APPROVAL_TENTHS, 0, 0, promotionTenths, listOf(peak), emptyList())
    }

    private fun newModel(saved: Season?, progression: SeasonProgression) {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
    }

    private fun openSheetOfAnotherTeam(saved: Season, teamName: String): TeamSheet {
        newModel(saved, SeasonProgression.standard())
        model.continueSaved()
        model.openStandings()
        model.openTeamDetail(teamName)
        settle()
        return stateAs()
    }

    private fun openPlayingWithAPromotionPeakOnClosing(saved: Season): Playing =
        openPlaying(saved, progressionClosingRoundsWithAPromotionPeak())

    private fun openPlaying(saved: Season, progression: SeasonProgression = SeasonProgression.standard()): Playing {
        newModel(saved, progression)
        model.continueSaved()
        model.openNextMatch()
        model.play()
        settle()
        return stateAs()
    }

    private fun chooseFromAFreshLeague(): ChoosingTeam {
        newModel(null, SeasonProgression.standard())
        model.start(LeagueStart.BUNDLED)
        model.finishGenerationIntro()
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
