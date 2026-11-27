package org.tasktelemetry.matchsimulator.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import org.tasktelemetry.matchsimulator.android.match.MatchNavigationViewModel
import org.tasktelemetry.matchsimulator.android.match.MatchRoute
import org.tasktelemetry.matchsimulator.android.selection.BundledTeam
import org.tasktelemetry.matchsimulator.android.selection.SeedChoice
import org.tasktelemetry.matchsimulator.android.selection.SeedInput
import org.tasktelemetry.matchsimulator.android.selection.TeamChoice
import org.tasktelemetry.matchsimulator.android.selection.TeamSelectionScreen
import org.tasktelemetry.matchsimulator.narration.SetupDescription

@Composable
fun MatchSimulatorApp(teams: List<BundledTeam>, seedInput: SeedInput, setupDescription: SetupDescription) {
    var choice by rememberSaveable(stateSaver = TeamChoice.Saver) { mutableStateOf(TeamChoice.initial(teams)) }
    var seedRejected by rememberSaveable { mutableStateOf(false) }
    val navigation = viewModel<MatchNavigationViewModel>()
    val playing = navigation.match.collectAsState().value

    val request = playing?.let { choice.requestFor(teams, it.seed) }
    if (playing == null || request == null) {
        TeamSelectionScreen(
            teams = teams,
            choice = choice,
            seedRejected = seedRejected,
            onChoice = {
                choice = it
                seedRejected = false
            },
            onPlay = {
                when (val seedChoice = seedInput.read(choice.seedText)) {
                    is SeedChoice.Accepted -> navigation.startMatch(seedChoice.seed)
                    is SeedChoice.Rejected -> seedRejected = true
                }
            },
        )
        return
    }
    MatchRoute(request, playing.key, setupDescription, navigation::backToSelection)
}
