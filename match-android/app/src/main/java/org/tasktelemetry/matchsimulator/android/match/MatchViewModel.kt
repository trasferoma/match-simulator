package org.tasktelemetry.matchsimulator.android.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.BooleanSupplier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.tasktelemetry.matchsimulator.android.dugout.DugoutCommand
import org.tasktelemetry.matchsimulator.android.dugout.DugoutControls
import org.tasktelemetry.matchsimulator.android.dugout.DugoutGate
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.dugout.PhoneDugout
import org.tasktelemetry.matchsimulator.android.selection.MatchEngineChoice
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.dugout.DugoutPresenter
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace
import org.tasktelemetry.matchsimulator.narration.quick.QuickDecision
import org.tasktelemetry.matchsimulator.summary.MatchSummary
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig
import org.tasktelemetry.matchsimulator.summary.report.MomentReadingPresenter

class MatchViewModel(
    private val config: HighlightsConfig,
    private val highlightsGame: HighlightsGame,
    private val fullMatchGame: FullMatchGame,
    private val quickMatchGame: QuickMatchGame,
    private val engineDispatcher: CoroutineDispatcher,
    private val topViewGame: TopViewGame = LiveTopViewGame.standard(config),
) : ViewModel(), DugoutControls, QuickControls {

    private val gate = DugoutGate()
    val motion = MotionPlayer()

    private val player = HighlightsPlayer(gate, motion)
    private val steps = Channel<MatchStep>(STEP_BUFFER_SIZE)
    private val commands = Channel<DugoutCommand>(Channel.UNLIMITED)
    private val decisions = Channel<QuickDecision>(Channel.UNLIMITED)
    private val segmentsAhead = Channel<Unit>(SEGMENTS_AHEAD_OF_THE_SCREEN)
    private val pauseRequest = AtomicBoolean(false)
    private val summary = CompletableDeferred<MatchSummary>()
    private var started = false

    val state: StateFlow<MatchScreenState> = player.state

    val frameMillis: Int = config.framePause().toMillis().toInt()

    fun start(
        home: Squad,
        away: Squad,
        seed: Long,
        controlledSide: MatchSide? = null,
        viewMode: MatchViewMode = MatchViewMode.HIGHLIGHTS,
        onMatchOver: (MatchResult) -> Unit = {},
        starRater: StarRater = StarRater(),
        selections: MatchSelections = MatchSelections.free(),
        engine: MatchEngineChoice = MatchEngineChoice.CURRENT,
    ) {
        check(!started) { "the match has already been started" }
        started = true
        val control = controlledSide?.let { side -> createHumanControl(side, starRater) }
        val isControlled = control != null
        if (isControlled) {
            watchTheEndOfTheMatch()
        }
        val staging = stagingOf(engine, viewMode)
        viewModelScope.launch(engineDispatcher) { playTheMatch(home, away, seed, selections, control, staging) }
        viewModelScope.launch { showTheMatch(seed, isControlled, onMatchOver) }
    }

    fun leaveMatch() {
        cancelChannels()
        viewModelScope.coroutineContext.cancelChildren()
    }

    override fun requestDugout() {
        val requested = player.requestDugout()
        if (requested) {
            pauseRequest.set(true)
        }
    }

    override fun substitute(leavingNumber: Int, enteringNumber: Int) {
        val command = DugoutCommand.Substitute(leavingNumber, enteringNumber)
        forward(command)
    }

    override fun proposeFormation(target: Deployment) {
        val command = DugoutCommand.ProposeFormation(target)
        forward(command)
    }

    override fun confirmProposal() = forward(DugoutCommand.ConfirmProposal)

    override fun dropProposal() = forward(DugoutCommand.DropProposal)

    override fun changeStyle(style: PlayStyle) {
        val command = DugoutCommand.ChangeStyle(style)
        forward(command)
    }

    override fun undoMoves() = forward(DugoutCommand.Undo)

    override fun continueMatch() {
        val left = player.leaveStop()
        if (!left) {
            return
        }
        decisions.trySend(QuickDecision.CONTINUE)
    }

    override fun openDugoutFromStop() {
        val left = player.leaveStopForDugout()
        if (!left) {
            return
        }
        pauseRequest.set(true)
        decisions.trySend(QuickDecision.OPEN_DUGOUT)
    }

    override fun resume() {
        if (!gate.acceptsCommands()) {
            return
        }
        gate.closeCommands()
        commands.trySend(DugoutCommand.Resume)
    }

    override fun onCleared() {
        cancelChannels()
    }

    private fun forward(command: DugoutCommand) {
        if (!gate.acceptsCommands()) {
            return
        }
        commands.trySend(command)
    }

    private fun cancelChannels() {
        steps.cancel()
        commands.cancel()
        decisions.cancel()
        segmentsAhead.cancel()
    }

    private fun stagingOf(engine: MatchEngineChoice, viewMode: MatchViewMode): Staging {
        if (engine.showsTheTopViewIn(viewMode)) {
            return Staging.TOP_VIEW
        }
        return stagingOfTheViewMode(viewMode)
    }

    private fun stagingOfTheViewMode(viewMode: MatchViewMode): Staging =
        when (viewMode) {
            MatchViewMode.HIGHLIGHTS -> Staging.HIGHLIGHTS
            MatchViewMode.FULL_MATCH -> Staging.FULL_MATCH
            MatchViewMode.QUICK -> Staging.QUICK
        }

    private fun createHumanControl(side: MatchSide, starRater: StarRater): HumanControl =
        HumanControl(side) { coachName, alignChronicle ->
            val presenter = DugoutPresenter.italian(coachName, starRater)
            val analysisConfig = AnalysisConfig.defaults()
            val readingConfig = MomentReadingConfig.defaults()
            val momentPresenter = MomentReadingPresenter.italian()
            PhoneDugout(
                pauseRequest, steps, commands, presenter, analysisConfig, readingConfig, momentPresenter,
                alignChronicle,
            )
        }

    private fun watchTheEndOfTheMatch() {
        gate.enable()
        viewModelScope.launch { announceTheEndOfTheMatch() }
    }

    private suspend fun announceTheEndOfTheMatch() {
        summary.await()
        player.announceMatchOver()
    }

    private fun playTheMatch(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        control: HumanControl?,
        staging: Staging,
    ) {
        try {
            val matchSummary = playStaged(staging, home, away, seed, selections, control)
            gate.matchOver()
            summary.complete(matchSummary)
            steps.close()
        } catch (cancelled: CancellationException) {
            steps.cancel(cancelled)
            throw cancelled
        } catch (failure: Throwable) {
            steps.close(failure)
        }
    }

    private fun playStaged(
        staging: Staging,
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        control: HumanControl?,
    ): MatchSummary =
        when (staging) {
            Staging.HIGHLIGHTS -> playHighlightsWithReplays(home, away, seed, selections, control)
            Staging.FULL_MATCH -> playFullMatch(home, away, seed, selections, control)
            Staging.QUICK -> playQuickMatch(home, away, seed, selections, control)
            Staging.TOP_VIEW -> playTopView(home, away, seed, selections, control)
        }

    private fun playHighlightsWithReplays(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        control: HumanControl?,
    ): MatchSummary {
        val pace = HighlightsPace.withReplays(config)
        val listener = ChannelHighlightsListener(pace, steps)
        return highlightsGame.play(home, away, seed, selections, listener, control)
    }

    private fun playFullMatch(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        control: HumanControl?,
    ): MatchSummary {
        val listener = ChannelFullMatchListener(steps)
        return fullMatchGame.play(home, away, seed, selections, listener, control)
    }

    private fun playTopView(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        control: HumanControl?,
    ): MatchSummary {
        val listener = ChannelTopViewListener(steps, segmentsAhead)
        return topViewGame.play(home, away, seed, selections, listener, control)
    }

    private fun playQuickMatch(
        home: Squad,
        away: Squad,
        seed: Long,
        selections: MatchSelections,
        control: HumanControl?,
    ): MatchSummary {
        val humanControl = requireNotNull(control) { QUICK_MODE_NEEDS_A_CONTROLLED_TEAM }
        val listener = ChannelQuickStopListener(steps, decisions, config.eventLinePause())
        val dugoutPending = BooleanSupplier { pauseRequest.get() }
        return quickMatchGame.play(home, away, seed, selections, listener, humanControl, dugoutPending)
    }

    private suspend fun showTheMatch(seed: Long, controlled: Boolean, onMatchOver: (MatchResult) -> Unit) {
        val result = showTheMatchUntilItsResult(seed, controlled) ?: return
        onMatchOver(result)
    }

    private suspend fun showTheMatchUntilItsResult(seed: Long, controlled: Boolean): MatchResult? =
        try {
            showTheResult(seed, controlled)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            cancelChannels()
            val report = MatchFailure.of(failure)
            player.fail(report)
            null
        }

    private suspend fun showTheResult(seed: Long, controlled: Boolean): MatchResult {
        player.play(steps)
        val matchSummary = summary.await()
        val result = MatchResult(matchSummary, seed, controlled)
        player.showResult(result)
        return result
    }

    private enum class Staging {
        HIGHLIGHTS,
        FULL_MATCH,
        QUICK,
        TOP_VIEW,
    }

    companion object {

        private const val STEP_BUFFER_SIZE = 16
        private const val SEGMENTS_AHEAD_OF_THE_SCREEN = 2
        private const val QUICK_MODE_NEEDS_A_CONTROLLED_TEAM = "the quick mode needs a controlled team"

        fun standard(
            format: MatchFormat = MatchFormat.REGULAR,
            engine: MatchEngineChoice = MatchEngineChoice.CURRENT,
        ): MatchViewModel {
            val config = HighlightsConfigReader().readDefault()
            val highlightsGame = LiveHighlightsGame.standardWithReplays(config, format)
            val fullMatchGame = LiveFullMatchGame.standard(config, format)
            val quickMatchGame = LiveQuickMatchGame.standard(format, engine)
            val topViewGame = LiveTopViewGame.standard(config, format)
            return MatchViewModel(
                config,
                highlightsGame,
                fullMatchGame,
                quickMatchGame,
                Dispatchers.Default,
                topViewGame,
            )
        }
    }
}
