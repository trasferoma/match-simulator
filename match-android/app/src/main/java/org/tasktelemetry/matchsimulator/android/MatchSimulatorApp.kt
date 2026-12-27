package org.tasktelemetry.matchsimulator.android

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import org.tasktelemetry.matchsimulator.android.league.ClubSizeLog
import org.tasktelemetry.matchsimulator.android.league.LeagueRoute
import org.tasktelemetry.matchsimulator.android.league.LineupScreen
import org.tasktelemetry.matchsimulator.android.league.RecordBookRepository
import org.tasktelemetry.matchsimulator.android.league.SeasonRepository
import org.tasktelemetry.matchsimulator.android.match.AnalysisScreen
import org.tasktelemetry.matchsimulator.android.match.MatchExit
import org.tasktelemetry.matchsimulator.android.match.MatchNavigationViewModel
import org.tasktelemetry.matchsimulator.android.match.MatchResult
import org.tasktelemetry.matchsimulator.android.match.MatchRoute
import org.tasktelemetry.matchsimulator.android.match.RatingsScreen
import org.tasktelemetry.matchsimulator.android.selection.BundledTeam
import org.tasktelemetry.matchsimulator.android.selection.EnginePolicy
import org.tasktelemetry.matchsimulator.android.selection.FriendlyLineupViewModel
import org.tasktelemetry.matchsimulator.android.selection.MatchEngineChoice
import org.tasktelemetry.matchsimulator.android.selection.SeedChoice
import org.tasktelemetry.matchsimulator.android.selection.SeedInput
import org.tasktelemetry.matchsimulator.android.selection.TeamChoice
import org.tasktelemetry.matchsimulator.android.selection.TeamSelectionScreen
import org.tasktelemetry.matchsimulator.android.selection.ViewModePreference
import org.tasktelemetry.matchsimulator.narration.SetupDescription

@Composable
fun MatchSimulatorApp(
    teams: List<BundledTeam>,
    seedInput: SeedInput,
    setupDescription: SetupDescription,
    repository: SeasonRepository,
    viewModePreference: ViewModePreference,
    clubSizeLog: ClubSizeLog,
    recordBooks: RecordBookRepository,
) {
    var inFriendly by rememberSaveable { mutableStateOf(false) }
    if (inFriendly) {
        FriendlyApp(teams, seedInput, setupDescription, viewModePreference, onBackToStart = { inFriendly = false })
        return
    }
    LeagueRoute(
        repository,
        viewModePreference,
        clubSizeLog,
        recordBooks,
        setupDescription,
        onFriendly = { inFriendly = true },
    )
}

@Composable
private fun FriendlyApp(
    teams: List<BundledTeam>,
    seedInput: SeedInput,
    setupDescription: SetupDescription,
    viewModePreference: ViewModePreference,
    onBackToStart: () -> Unit,
) {
    var storedChoice by rememberSaveable(stateSaver = TeamChoice.Saver) {
        mutableStateOf(initialChoice(teams, viewModePreference))
    }
    val enginePolicy = EnginePolicy.APP
    val choice = enginePolicy.appliedTo(storedChoice)
    var seedRejected by rememberSaveable { mutableStateOf(false) }
    var ratingsShown by remember { mutableStateOf<MatchResult?>(null) }
    var analysisShown by remember { mutableStateOf<MatchResult?>(null) }
    val navigation = viewModel<MatchNavigationViewModel>()
    val lineupModel = viewModel<FriendlyLineupViewModel> { FriendlyLineupViewModel.standard() }
    val playing = navigation.match.collectAsState().value
    val lineup = lineupModel.state.collectAsState().value
    val guidedTeam = choice.guidedTeam(teams)
    LaunchedEffect(guidedTeam) { lineupModel.follow(guidedTeam) }

    val request = playing?.let { choice.requestFor(teams, it.seed, lineup.selections()) }
    if (playing == null || request == null) {
        val sheet = lineup.sheet()
        if (sheet != null) {
            BackHandler(onBack = lineupModel::back)
            LineupScreen(sheet.teamName, sheet.view, lineupModel)
            return
        }
        BackHandler(onBack = onBackToStart)
        TeamSelectionScreen(
            teams = teams,
            choice = choice,
            seedRejected = seedRejected,
            lineup = lineup,
            offersEngineChoice = enginePolicy.offersTheChoice,
            onChoice = {
                rememberViewMode(choice, it, viewModePreference)
                storedChoice = it
                seedRejected = false
            },
            onOpenLineup = lineupModel::openLineup,
            onPlay = {
                when (val seedChoice = seedInput.read(choice.seedText)) {
                    is SeedChoice.Accepted -> navigation.startMatch(seedChoice.seed)
                    is SeedChoice.Rejected -> seedRejected = true
                }
            },
        )
        return
    }
    val indicativeJudgements = request.engine == MatchEngineChoice.AGENTS
    val shownRatings = ratingsShown
    if (shownRatings != null) {
        val ratings = shownRatings.summary.ratings()
        val homeName = request.home.name()
        val awayName = request.away.name()
        BackHandler { ratingsShown = null }
        RatingsScreen(ratings, homeName, awayName, { ratingsShown = null }, indicativeJudgements)
        return
    }
    val shownAnalysis = analysisShown
    val viewpoint = request.controlledSide
    val analysis = shownAnalysis?.summary?.analysis()?.orElse(null)
    if (analysis != null && viewpoint != null) {
        val homeName = request.home.name()
        val awayName = request.away.name()
        BackHandler { analysisShown = null }
        AnalysisScreen(analysis, viewpoint, homeName, awayName, { analysisShown = null }, indicativeJudgements)
        return
    }
    val friendlyExit = MatchExit.friendly(navigation::backToSelection)
    val exit = friendlyExit.copy(
        onShowRatings = { result -> ratingsShown = result },
        onShowAnalysis = { result -> analysisShown = result },
    )
    MatchRoute(request, playing.key, setupDescription, exit)
}

private fun initialChoice(teams: List<BundledTeam>, viewModePreference: ViewModePreference): TeamChoice {
    val rememberedViewMode = viewModePreference.read()
    return TeamChoice.initial(teams, rememberedViewMode)
}

private fun rememberViewMode(previous: TeamChoice, next: TeamChoice, viewModePreference: ViewModePreference) {
    if (next.viewMode != previous.viewMode) {
        viewModePreference.write(next.viewMode)
    }
}
