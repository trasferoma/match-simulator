package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk
import org.tasktelemetry.matchsimulator.league.presentation.CoachView
import org.tasktelemetry.matchsimulator.league.presentation.CupBoardView
import org.tasktelemetry.matchsimulator.league.presentation.CupViewMode
import org.tasktelemetry.matchsimulator.league.presentation.FinancesView
import org.tasktelemetry.matchsimulator.league.presentation.LeadersBoardView
import org.tasktelemetry.matchsimulator.league.presentation.LeagueHomeView
import org.tasktelemetry.matchsimulator.league.presentation.LineupView
import org.tasktelemetry.matchsimulator.league.presentation.ManagementView
import org.tasktelemetry.matchsimulator.league.presentation.PlayerDetailView
import org.tasktelemetry.matchsimulator.league.presentation.RoundAvailabilityView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonEvolutionView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonHistoryView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonReviewView
import org.tasktelemetry.matchsimulator.league.presentation.SquadView
import org.tasktelemetry.matchsimulator.league.presentation.StandingsBoardView
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceView
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.summary.MatchRatings

enum class Preparation {
    GENERATING,
    LOADING,
    SAVING,
    NEW_SEASON,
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

enum class LeadersKind {
    SCORERS,
    GOALKEEPERS,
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

    data class Leaders(
        val board: LeadersBoardView,
        val selectedGroup: Int,
        val selectedKind: LeadersKind,
    ) : LeagueScreenState

    data class Management(val view: ManagementView) : LeagueScreenState

    data class Finances(val view: FinancesView) : LeagueScreenState

    data class Coach(val view: CoachView) : LeagueScreenState

    data class History(val view: SeasonHistoryView) : LeagueScreenState

    data class CupBoard(
        val board: CupBoardView,
        val selectedView: CupViewMode,
        val selectedTurn: Int,
    ) : LeagueScreenState

    data class TeamSheet(val squad: SquadView, val returnTo: LeagueScreenState) : LeagueScreenState {

        val canChooseTeam: Boolean get() = returnTo is ChoosingTeam
    }

    data class PlayerSheet(
        val player: PlayerDetailView,
        val returnTo: LeagueScreenState,
        val rosterIndex: Int? = null,
        val renewalResponse: String = "",
        val years: Int = 0,
    ) : LeagueScreenState

    data class NextMatch(val home: LeagueHomeView, val viewMode: MatchViewMode) : LeagueScreenState

    data class Lineup(val desk: LineupDesk, val view: LineupView, val viewMode: MatchViewMode) : LeagueScreenState

    data class Playing(
        val match: UserMatch,
        val viewMode: MatchViewMode,
        val matchKey: String,
        val roundClosing: RoundClosing = RoundClosing.NOT_STARTED,
    ) : LeagueScreenState

    data class MatchRatingsSheet(
        val ratings: MatchRatings,
        val homeName: String,
        val awayName: String,
        val returnTo: Playing,
        val inspectable: Set<PlayerKey>,
    ) : LeagueScreenState

    data class RoundAvailability(val view: RoundAvailabilityView) : LeagueScreenState

    data class RoundFailed(val reason: String) : LeagueScreenState

    data class LeagueFailed(val reason: String) : LeagueScreenState
}
