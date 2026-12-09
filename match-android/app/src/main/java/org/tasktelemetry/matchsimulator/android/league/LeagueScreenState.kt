package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk
import org.tasktelemetry.matchsimulator.league.presentation.InstantResultView
import org.tasktelemetry.matchsimulator.league.presentation.LeagueHomeView
import org.tasktelemetry.matchsimulator.league.presentation.LineupView
import org.tasktelemetry.matchsimulator.league.presentation.PlayerDetailView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonEvolutionView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonReviewView
import org.tasktelemetry.matchsimulator.league.presentation.SquadView
import org.tasktelemetry.matchsimulator.league.presentation.StandingsBoardView
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceView
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.summary.MatchRatings

enum class Preparation {
    GENERATING,
    LOADING,
    SAVING,
    NEW_SEASON,
    INSTANT_MATCH,
}

enum class LoadProblem {
    UNREADABLE,
    NO_USER_TEAM,
}

enum class RoundClosing {
    NOT_STARTED,
    IN_PROGRESS,
    DONE,
    FAILED,
}

sealed interface LeagueScreenState {

    data class Start(val saveAvailable: Boolean, val pendingOverwrite: LeagueStart?) : LeagueScreenState

    data class Preparing(val reason: Preparation) : LeagueScreenState

    data class LeagueGenerated(val choosing: ChoosingTeam) : LeagueScreenState

    data class LoadFailed(val problem: LoadProblem, val detail: String) : LeagueScreenState

    data class ChoosingTeam(
        val choice: TeamChoiceView,
        val selectedTeam: String?,
        val selectedGroup: Int = 0,
        val confirmationRequested: Boolean = false,
    ) : LeagueScreenState

    data class Home(
        val home: LeagueHomeView,
        val saveFailure: String?,
        val exitWithoutSaveRequested: Boolean = false,
    ) : LeagueScreenState

    data class SeasonSummary(
        val review: SeasonReviewView,
        val evolution: SeasonEvolutionView? = null,
    ) : LeagueScreenState

    data class Standings(val board: StandingsBoardView, val selectedTable: Int) : LeagueScreenState

    data class TeamSheet(val squad: SquadView, val choosing: ChoosingTeam? = null) : LeagueScreenState

    data class PlayerSheet(
        val player: PlayerDetailView,
        val squad: SquadView,
        val choosing: ChoosingTeam? = null,
    ) : LeagueScreenState

    data class LineupPlayerSheet(val player: PlayerDetailView, val lineup: Lineup) : LeagueScreenState

    data class NextMatch(val home: LeagueHomeView, val viewMode: MatchViewMode) : LeagueScreenState

    data class Lineup(val desk: LineupDesk, val view: LineupView, val viewMode: MatchViewMode) : LeagueScreenState

    data class Playing(
        val match: UserMatch,
        val viewMode: MatchViewMode,
        val matchKey: String,
        val roundClosing: RoundClosing = RoundClosing.NOT_STARTED,
    ) : LeagueScreenState

    data class InstantResult(val result: InstantResultView, val ratings: MatchRatings) : LeagueScreenState

    data class MatchRatingsSheet(
        val ratings: MatchRatings,
        val homeName: String,
        val awayName: String,
        val returnTo: LeagueScreenState,
    ) : LeagueScreenState

    data class RoundFailed(val reason: String) : LeagueScreenState

    data class LeagueFailed(val reason: String) : LeagueScreenState
}
