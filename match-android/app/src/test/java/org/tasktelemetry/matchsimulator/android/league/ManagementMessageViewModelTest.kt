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
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ManagementMessageSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundAvailability
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.summary.MatchIncident
import org.tasktelemetry.matchsimulator.summary.MatchSummary

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "management-message-test-worker"
private const val SEED = 12345L
private const val PROMOTED_TO = "Serie Z"
private const val OPENING_APPROVAL_TENTHS = 500

enum class Destination {
    ABSENCES,
    HOME,
}

@Timeout(120)
class ManagementMessageViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val bundledLeague by lazy { LeagueFactory.standard().bundled() }
    private val presenter = LeaguePresenter.italian()
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @ParameterizedTest
    @EnumSource(Destination::class)
    fun afterTheResultOfARoundWithAPromotionPeakTheMessageComesBeforeTheDestination(destination: Destination) {
        val playing = openPlayingWithAPromotionPeakOnClosing()

        finishAndLeave(playing, summaryLeadingTo(destination, playing.match))
        val sheet = stateAs<ManagementMessageSheet>()

        assertThat(sheet.view.mood()).isEqualTo(ManagementMessageMood.JOY)
        assertThat(sheet.view.body()).contains(PROMOTED_TO)
        assertThat(sheet.next).isInstanceOf(classOf(destination))
    }

    @ParameterizedTest
    @CsvSource("CONTINUE,ABSENCES", "CONTINUE,HOME", "BACK,ABSENCES", "BACK,HOME")
    fun continueAndBackLeaveTheMessageForTheSameDestination(leaving: Leaving, destination: Destination) {
        val playing = openPlayingWithAPromotionPeakOnClosing()
        finishAndLeave(playing, summaryLeadingTo(destination, playing.match))
        val sheet = stateAs<ManagementMessageSheet>()

        leave(leaving)
        settle()

        assertThat(state()).isEqualTo(sheet.next)
        assertThat(state()).isInstanceOf(classOf(destination))
    }

    @Test
    fun continuingOutsideTheMessageScreenChangesNothing() {
        val playing = openPlayingWithAPromotionPeakOnClosing()

        model.continueAfterManagementMessage()
        settle()

        assertThat(state()).isEqualTo(playing)
    }

    private fun leave(leaving: Leaving) {
        when (leaving) {
            Leaving.CONTINUE -> model.continueAfterManagementMessage()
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

    private fun openPlayingWithAPromotionPeakOnClosing(): Playing {
        val saved = startedSeason()
        val repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        val progression = progressionClosingRoundsWithAPromotionPeak()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
        model.continueSaved()
        model.openNextMatch()
        model.play()
        settle()
        return stateAs()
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

    private fun startedSeason(): Season {
        val teamName = bundledLeague.groups().first().teamNames().first()
        val league = bundledLeague.withUserTeam(teamName)
        val season = Season.started(league)
        val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(teamName).squad())
        season.confirmUserLineup(lineup, emptyList())
        return season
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

enum class Leaving {
    CONTINUE,
    BACK,
}

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
