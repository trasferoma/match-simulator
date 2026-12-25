package org.tasktelemetry.matchsimulator.android.selection

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.seconds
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
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.match.FullMatchGame
import org.tasktelemetry.matchsimulator.android.match.HighlightsGame
import org.tasktelemetry.matchsimulator.android.match.LiveQuickMatchGame
import org.tasktelemetry.matchsimulator.android.match.MatchViewModel
import org.tasktelemetry.matchsimulator.android.match.QuickMatchGame
import org.tasktelemetry.matchsimulator.android.match.continueAtEveryStop
import org.tasktelemetry.matchsimulator.android.selection.FriendlyLineupState.Guided
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.quick.LiveQuickMatch

@OptIn(ExperimentalCoroutinesApi::class)
@Timeout(120)
class QuickFriendlyMatchFlowTest {

    private val main = StandardTestDispatcher()
    private val lineupExecutor = Executors.newSingleThreadExecutor { task -> daemonWorkerFor(task) }
    private val engineExecutor = Executors.newCachedThreadPool()
    private val engineDispatcher = engineExecutor.asCoroutineDispatcher()
    private val config = HighlightsConfigReader().readDefault()
    private val lineupModel = lineupModelOn(lineupExecutor)
    private val home = BundledTeam.Valid(ExampleTeams.HOME_FILE, ExampleTeams.home())
    private val away = BundledTeam.Valid(ExampleTeams.AWAY_FILE, ExampleTeams.away())
    private val teams: List<BundledTeam> = listOf(home, away)
    private val noHighlights = HighlightsGame { _, _, _, _, _, _ -> error("the highlights are not played in this test") }
    private val noFullMatch = FullMatchGame { _, _, _, _, _, _ -> error("the full match is not played in this test") }

    @BeforeEach
    fun installTheVirtualMainThread() {
        Dispatchers.setMain(main)
    }

    @AfterEach
    fun restoreTheMainThreadAndStopTheThreads() {
        Dispatchers.resetMain()
        lineupExecutor.shutdownNow()
        engineExecutor.shutdownNow()
    }

    @Test
    fun aQuickFriendlyGoesFromTheTeamChoiceThroughTheLineupAndItsStyleToTheResult() =
        runTest(main, timeout = FLOW_TIMEOUT) {
            val withoutGuidedTeam = TeamChoice(home.fileName, away.fileName, "").withViewMode(MatchViewMode.QUICK)
                .withEngine(MatchEngineChoice.CURRENT)
            val choice = withoutGuidedTeam.withControlledSide(MatchSide.HOME)
            val guidedTeam = choice.guidedTeam(teams)!!
            lineupModel.follow(guidedTeam)
            lineupModel.openLineup()
            settleTheLineup()
            val notReadyYet = canPlay(choice)

            val chosenStyle = assignTheWholeLineupWithAStyle()
            lineupModel.confirmLineup()
            settleTheLineup()
            val readyNow = canPlay(choice)
            val selections = lineupModel.state.value.selections()
            val request = choice.requestFor(teams, SEED, selections)!!
            val handed = AtomicReference<PreparedMatch>()
            val quickGame = quickGameKeeping(handed)
            val viewModel = MatchViewModel(config, noHighlights, noFullMatch, quickGame, engineDispatcher)
            viewModel.start(
                request.home,
                request.away,
                request.seed,
                request.controlledSide,
                request.viewMode,
                starRater = request.starRater,
                selections = request.selections,
            )
            val played = viewModel.continueAtEveryStop()

            assertThat(withoutGuidedTeam.canPlayWith(teams)).isFalse()
            assertThat(notReadyYet).isFalse()
            assertThat(readyNow).isTrue()
            assertThat(request.viewMode).isEqualTo(MatchViewMode.QUICK)
            assertThat(request.controlledSide).isEqualTo(MatchSide.HOME)
            assertThat(handed.get().home().style()).isEqualTo(chosenStyle)
            assertThat(played.stops).isNotEmpty()
            assertThat(played.finished.result.controlled).isTrue()
            assertThat(played.finished.result.seed).isEqualTo(SEED)
        }

    private fun canPlay(choice: TeamChoice): Boolean {
        val guidedTeam = choice.guidedTeam(teams)
        val lineupIsReady = lineupModel.state.value.isReadyFor(guidedTeam)
        return choice.canPlayWith(teams) && lineupIsReady
    }

    private fun assignTheWholeLineupWithAStyle(): PlayStyle {
        val guided = lineupModel.state.value as Guided
        val otherThanAutomatic = guided.view.styles().first { option -> !option.selected() }
        val style = guided.desk.styleOptions()[otherThanAutomatic.index()].orElseThrow()
        val assignments = NaturalLineups.assignmentsOf(guided.desk)
        assignments.forEach { assignment ->
            lineupModel.selectLetter(assignment.second)
            lineupModel.tapPlayer(assignment.first)
        }
        lineupModel.chooseStyle(otherThanAutomatic.index())
        settleTheLineup()
        return style
    }

    private fun quickGameKeeping(handed: AtomicReference<PreparedMatch>): QuickMatchGame {
        val preparation = MatchPreparation.standard()
        val handControl = { prepared: PreparedMatch, side: MatchSide, session: DugoutSession ->
            val handedOver = preparation.handControlTo(prepared, side, session)
            handed.set(handedOver)
            handedOver
        }
        val quickMatch = LiveQuickMatch.standard()
        return LiveQuickMatchGame(preparation::prepare, handControl, quickMatch)
    }

    private fun settleTheLineup() {
        lineupExecutor.submit(Runnable {}).get(SETTLE_SECONDS, TimeUnit.SECONDS)
    }

    private fun lineupModelOn(executor: ExecutorService): FriendlyLineupViewModel {
        val lineupPresenter = LeaguePresenter.italian().lineupPresenter()
        val worker = executor.asCoroutineDispatcher()
        return FriendlyLineupViewModel(lineupPresenter, CoachConfig.defaults(), worker)
    }

    private fun daemonWorkerFor(task: Runnable): Thread {
        val thread = Thread(task, LINEUP_WORKER)
        thread.isDaemon = true
        return thread
    }

    private companion object {
        const val SEED = 42L
        const val SETTLE_SECONDS = 10L
        const val LINEUP_WORKER = "quick-friendly-test-lineup-worker"
        val FLOW_TIMEOUT = 120.seconds
    }
}
