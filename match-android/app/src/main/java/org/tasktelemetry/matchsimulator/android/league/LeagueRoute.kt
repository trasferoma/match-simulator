package org.tasktelemetry.matchsimulator.android.league

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.match.AnalysisScreen
import org.tasktelemetry.matchsimulator.android.match.MatchExit
import org.tasktelemetry.matchsimulator.android.match.MatchResult
import org.tasktelemetry.matchsimulator.android.match.MatchRoute
import org.tasktelemetry.matchsimulator.android.match.RatingsDetailLinks
import org.tasktelemetry.matchsimulator.android.match.RatingsScreen
import org.tasktelemetry.matchsimulator.android.selection.EnginePolicy
import org.tasktelemetry.matchsimulator.android.selection.MatchRequest
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.android.selection.ViewModePreference
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey
import org.tasktelemetry.matchsimulator.narration.SetupDescription

@Composable
fun LeagueRoute(
    repository: SeasonRepository,
    viewModePreference: ViewModePreference,
    clubSizeLog: ClubSizeLog,
    recordBooks: RecordBookRepository,
    setupDescription: SetupDescription,
    onFriendly: () -> Unit,
) {
    val viewModel = viewModel<LeagueViewModel> {
        LeagueViewModel.standard(repository, viewModePreference, clubSizeLog, recordBooks)
    }
    val state by viewModel.state.collectAsState()
    val backIsOurs = state !is LeagueScreenState.Start
    BackHandler(enabled = backIsOurs) { viewModel.back() }
    LeagueScreen(state, viewModel, viewModel.dugoutStars, setupDescription, onFriendly)
}

@Composable
private fun LeagueScreen(
    state: LeagueScreenState,
    controls: LeagueControls,
    dugoutStars: StarRater,
    setupDescription: SetupDescription,
    onFriendly: () -> Unit,
) {
    when (state) {
        is LeagueScreenState.Start -> StartScreen(state, controls, onFriendly)
        is LeagueScreenState.Preparing, is LeagueScreenState.PastSeasons -> PreparationScreen(state)
        is LeagueScreenState.LoadFailed -> LeagueErrorScreen(state)
        is LeagueScreenState.ChoosingTeam -> LeagueTeamChoiceScreen(state, controls)
        is LeagueScreenState.Home -> LeagueHomeScreen(state, controls)
        is LeagueScreenState.Standings -> StandingsScreen(state, controls)
        is LeagueScreenState.Leaders -> LeadersScreen(state, controls)
        is LeagueScreenState.Management -> ManagementScreen(state, controls)
        is LeagueScreenState.Finances -> FinancesScreen(state, controls)
        is LeagueScreenState.Market -> MarketScreen(state, controls)
        is LeagueScreenState.Coach -> CoachScreen(state, controls)
        is LeagueScreenState.History -> HistoryScreen(state, controls)
        is LeagueScreenState.CupBoard -> CupScreen(state, controls)
        is LeagueScreenState.TeamSheet -> SquadScreen(state, controls)
        is LeagueScreenState.PlayerSheet -> PlayerDetailScreen(state.player, controls, state.renewalResponse)
        is LeagueScreenState.MarketPlayerSheet -> PlayerDetailScreen(state.player, controls, state.response)
        is LeagueScreenState.NextMatch -> NextMatchScreen(state, controls)
        is LeagueScreenState.Lineup -> LineupScreen(state, controls)
        is LeagueScreenState.SeasonSummary -> SeasonSummaryScreen(state, controls)
        is LeagueScreenState.SeasonStartSheet -> SeasonStartScreen(state, controls)
        is LeagueScreenState.Playing -> LeagueMatch(state, controls, dugoutStars, setupDescription)
        is LeagueScreenState.MatchRatingsSheet -> LeagueRatings(state, controls)
        is LeagueScreenState.MatchAnalysisSheet -> LeagueAnalysis(state, controls)
        is LeagueScreenState.RoundSalesSheet -> RoundSalesScreen(state, controls)
        is LeagueScreenState.ManagementMessageSheet -> ManagementMessageScreen(state, controls)
        is LeagueScreenState.TrackedTeamsSheet -> TrackedTeamsScreen(state, controls)
        is LeagueScreenState.RecordBoard -> RecordBoardScreen(state, controls)
        is LeagueScreenState.RecordNewsSheet -> RecordNewsScreen(state, controls)
        is LeagueScreenState.RoundAvailability -> RoundAvailabilityScreen(state, controls)
        is LeagueScreenState.RoundFailed -> LeagueErrorScreen(state)
        is LeagueScreenState.LeagueFailed -> LeagueErrorScreen(state)
    }
}

@Composable
private fun PreparationScreen(state: LeagueScreenState) {
    if (state is LeagueScreenState.Preparing && state.reason != Preparation.GENERATING) {
        LeagueWaitingScreen(state)
        return
    }
    val pastSeasons = state as? LeagueScreenState.PastSeasons
    LeagueGenerationScreen(pastSeasons?.progress)
}

@Composable
private fun LeagueMatch(
    state: LeagueScreenState.Playing,
    controls: LeagueControls,
    dugoutStars: StarRater,
    setupDescription: SetupDescription,
) {
    val request = requestOf(state, dugoutStars)
    val exit = matchExitOf(state, controls)
    MatchRoute(request, state.matchKey, setupDescription, exit)
}

@Composable
private fun LeagueRatings(state: LeagueScreenState.MatchRatingsSheet, controls: LeagueControls) {
    val inspectable = state.inspectable
    val links = RatingsDetailLinks(
        canOpenPlayer = { team, player -> PlayerKey(team, player) in inspectable },
        onTeam = controls::openTeamDetail,
        onPlayer = controls::openRatedPlayer,
    )
    RatingsScreen(state.ratings, state.homeName, state.awayName, links, controls::back)
}

@Composable
private fun LeagueAnalysis(state: LeagueScreenState.MatchAnalysisSheet, controls: LeagueControls) {
    AnalysisScreen(state.analysis, state.viewpoint, state.homeName, state.awayName, controls::back)
}

private fun requestOf(state: LeagueScreenState.Playing, dugoutStars: StarRater): MatchRequest {
    val match = state.match
    val selections = MatchSelections(match.homeSelection(), match.awaySelection())
    val engine = EnginePolicy.APP.leagueEngine
    val viewMode = engine.shownViewMode(state.viewMode)
    return MatchRequest(
        match.home(),
        match.away(),
        match.seed(),
        match.userSide(),
        viewMode,
        dugoutStars,
        selections,
        match.format(),
        engine,
    )
}

private fun matchExitOf(state: LeagueScreenState.Playing, controls: LeagueControls): MatchExit {
    val matchKey = state.matchKey
    val pendingNotice = resultPendingNoticeOf(state.roundClosing)
    return MatchExit(
        finishedActionLabel = R.string.league_back_to_league,
        failureActionLabel = R.string.league_back_to_league,
        onMatchOver = { result -> deliverResult(controls, matchKey, result) },
        onLeaveResult = controls::leaveResult,
        onAbandoned = controls::abandonMatch,
        resultPendingNotice = pendingNotice,
        onShowRatings = { controls.showRatings() },
        onShowAnalysis = { controls.showAnalysis() },
    )
}

private fun deliverResult(controls: LeagueControls, matchKey: String, result: MatchResult) {
    controls.finishMatch(matchKey, result.summary)
}

private fun resultPendingNoticeOf(closing: RoundClosing): Int? =
    if (closing == RoundClosing.IN_PROGRESS) R.string.league_round_closing else null
