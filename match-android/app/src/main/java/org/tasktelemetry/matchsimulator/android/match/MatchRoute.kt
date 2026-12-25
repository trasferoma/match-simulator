package org.tasktelemetry.matchsimulator.android.match

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.dugout.DugoutScreen
import org.tasktelemetry.matchsimulator.android.selection.MatchRequest
import org.tasktelemetry.matchsimulator.narration.SetupDescription

@Composable
fun MatchRoute(
    request: MatchRequest,
    matchKey: String,
    setupDescription: SetupDescription,
    exit: MatchExit,
) {
    val viewModel = viewModel<MatchViewModel>(key = matchKey) { startedMatchFor(request, exit.onMatchOver) }
    val state by viewModel.state.collectAsState()
    BackHandler { goBack(viewModel, exit, state) }
    val isMatchRunning = isMatchRunning(state)
    KeepScreenOnWhile(isMatchRunning)
    when (val current = state) {
        is MatchScreenState.Starting -> StartingScreen(request)
        is MatchScreenState.Playing -> PlayingMatch(request, current, setupDescription, viewModel)
        is MatchScreenState.AtStop -> StoppedMatchScreen(request, current, setupDescription, viewModel)
        is MatchScreenState.InDugout -> DugoutScreen(current.dugout, currentScoreLine(request, current), viewModel)
        is MatchScreenState.Finished -> FinishedMatch(request, current.result, exit, viewModel)
        is MatchScreenState.Failed -> FailureScreen(
            current.failure,
            exit.failureActionLabel,
        ) { leaveAfterFailure(viewModel, exit) }
    }
}

@Composable
private fun PlayingMatch(
    request: MatchRequest,
    playing: MatchScreenState.Playing,
    setupDescription: SetupDescription,
    viewModel: MatchViewModel,
) {
    val showsTheTopView = request.engine.showsTheTopViewIn(request.viewMode)
    val topViewMotion = viewModel.motion.takeIf { showsTheTopView }
    MatchScreen(request, playing, setupDescription, viewModel.frameMillis, viewModel::requestDugout, topViewMotion)
}

@Composable
private fun currentScoreLine(request: MatchRequest, inDugout: MatchScreenState.InDugout): String {
    val score = inDugout.pitch.score()
    val minute = inDugout.pitch.time().display()
    return stringResource(
        R.string.dugout_score_line,
        request.home.name(),
        score.home(),
        score.away(),
        request.away.name(),
        minute,
    )
}

@Composable
private fun FinishedMatch(request: MatchRequest, result: MatchResult, exit: MatchExit, viewModel: MatchViewModel) {
    val ratingsAction = ratingsActionOf(exit, result)
    val analysisAction = analysisActionOf(request, exit, result)
    val detailActions = ResultDetailActions(ratingsAction, analysisAction)
    ResultScreen(request, result, exit.finishedActionLabel, exit.resultPendingNotice, detailActions) {
        leaveResult(viewModel, exit)
    }
}

private fun goBack(viewModel: MatchViewModel, exit: MatchExit, state: MatchScreenState) {
    if (!exit.acceptsBack(state)) {
        return
    }
    viewModel.leaveMatch()
    exit.onBack(state)
}

private fun ratingsActionOf(exit: MatchExit, result: MatchResult): (() -> Unit)? {
    val showRatings = exit.onShowRatings ?: return null
    return { showRatings(result) }
}

private fun analysisActionOf(request: MatchRequest, exit: MatchExit, result: MatchResult): (() -> Unit)? {
    val showAnalysis = exit.onShowAnalysis ?: return null
    if (!offersAnalysis(result.summary, request.controlledSide)) {
        return null
    }
    return { showAnalysis(result) }
}

private fun leaveResult(viewModel: MatchViewModel, exit: MatchExit) {
    viewModel.leaveMatch()
    exit.onLeaveResult()
}

private fun leaveAfterFailure(viewModel: MatchViewModel, exit: MatchExit) {
    viewModel.leaveMatch()
    exit.onFailureAction()
}

private fun isMatchRunning(state: MatchScreenState): Boolean =
    state is MatchScreenState.Starting ||
        state is MatchScreenState.Playing ||
        state is MatchScreenState.AtStop ||
        state is MatchScreenState.InDugout

@Composable
private fun KeepScreenOnWhile(running: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
}

private fun startedMatchFor(request: MatchRequest, onMatchOver: (MatchResult) -> Unit): MatchViewModel {
    val viewModel = MatchViewModel.standard(request.format, request.engine)
    viewModel.start(
        request.home,
        request.away,
        request.seed,
        request.controlledSide,
        request.viewMode,
        onMatchOver,
        request.starRater,
        request.selections,
        request.engine,
    )
    return viewModel
}
