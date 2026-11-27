package org.tasktelemetry.matchsimulator.android.match

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewmodel.compose.viewModel
import org.tasktelemetry.matchsimulator.android.selection.MatchRequest
import org.tasktelemetry.matchsimulator.narration.SetupDescription

@Composable
fun MatchRoute(
    request: MatchRequest,
    matchKey: String,
    setupDescription: SetupDescription,
    onBackToSelection: () -> Unit,
) {
    val viewModel = viewModel<MatchViewModel>(key = matchKey) { startedMatchFor(request) }
    val state by viewModel.state.collectAsState()
    val leaveMatch = {
        viewModel.leaveMatch()
        onBackToSelection()
    }
    BackHandler(onBack = leaveMatch)
    val isMatchRunning = state is MatchScreenState.Starting || state is MatchScreenState.Playing
    KeepScreenOnWhile(isMatchRunning)
    when (val current = state) {
        is MatchScreenState.Starting -> StartingScreen(request)
        is MatchScreenState.Playing ->
            MatchScreen(request, current.pitch, current.lines, setupDescription, viewModel.frameMillis)
        is MatchScreenState.Finished -> ResultScreen(request, current.result, leaveMatch)
        is MatchScreenState.Failed -> FailureScreen(current.failure, leaveMatch)
    }
}

@Composable
private fun KeepScreenOnWhile(running: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
}

private fun startedMatchFor(request: MatchRequest): MatchViewModel {
    val viewModel = MatchViewModel.standard()
    viewModel.start(request.home.squad, request.away.squad, request.seed)
    return viewModel
}
