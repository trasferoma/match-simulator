package org.tasktelemetry.matchsimulator.android.league

import java.util.Optional
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice
import org.tasktelemetry.matchsimulator.league.past.PastProgress
import org.tasktelemetry.matchsimulator.league.presentation.CoachView
import org.tasktelemetry.matchsimulator.league.presentation.CupBoardView
import org.tasktelemetry.matchsimulator.league.presentation.CupViewMode
import org.tasktelemetry.matchsimulator.league.presentation.FinancesView
import org.tasktelemetry.matchsimulator.league.presentation.LeadersBoardView
import org.tasktelemetry.matchsimulator.league.presentation.LeagueHomeView
import org.tasktelemetry.matchsimulator.league.presentation.LineupView
import org.tasktelemetry.matchsimulator.league.presentation.ManagementMessageView
import org.tasktelemetry.matchsimulator.league.presentation.ManagementView
import org.tasktelemetry.matchsimulator.league.presentation.MarketFilterView
import org.tasktelemetry.matchsimulator.league.presentation.MarketView
import org.tasktelemetry.matchsimulator.league.presentation.PlayerDetailView
import org.tasktelemetry.matchsimulator.league.presentation.RecordBoardView
import org.tasktelemetry.matchsimulator.league.presentation.RecordNewsView
import org.tasktelemetry.matchsimulator.league.presentation.RoundAvailabilityView
import org.tasktelemetry.matchsimulator.league.presentation.RoundSalesView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonEvolutionView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonHistoryView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonReviewView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonStartView
import org.tasktelemetry.matchsimulator.league.presentation.SquadView
import org.tasktelemetry.matchsimulator.league.presentation.StandingsBoardView
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceView
import org.tasktelemetry.matchsimulator.league.presentation.TeamTrackingView
import org.tasktelemetry.matchsimulator.league.presentation.TrackedRoundView
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.summary.MatchRatings
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis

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

private const val ALL_CHOICES_LABEL = 0
private const val LABELS_BEFORE_THE_CHOICES = 1

private fun roleOfLabel(roleLabelIndex: Int): Optional<Role> {
    if (roleLabelIndex == ALL_CHOICES_LABEL) {
        return Optional.empty()
    }
    val role = Role.values()[roleLabelIndex - LABELS_BEFORE_THE_CHOICES]
    return Optional.of(role)
}

sealed interface LeagueScreenState {

    data class Start(val saveAvailable: Boolean, val pendingOverwrite: LeagueStart?) : LeagueScreenState

    data class Preparing(val reason: Preparation) : LeagueScreenState

    data class PastSeasons(val progress: PastProgress) : LeagueScreenState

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
        val seasonEndWarning: String? = null,
    ) : LeagueScreenState

    data class SeasonSummary(
        val review: SeasonReviewView,
        val evolution: SeasonEvolutionView? = null,
    ) : LeagueScreenState

    data class SeasonStartSheet(val view: SeasonStartView) : LeagueScreenState

    data class Standings(val board: StandingsBoardView, val selectedTable: Int) : LeagueScreenState

    data class Leaders(
        val board: LeadersBoardView,
        val selectedGroup: Int,
        val selectedKind: LeadersKind,
    ) : LeagueScreenState

    data class Management(val view: ManagementView) : LeagueScreenState

    data class Finances(val view: FinancesView) : LeagueScreenState

    data class Market(val view: MarketView) : LeagueScreenState {

        val bandLabelIndex: Int get() = view.filter().bandIndex() + LABELS_BEFORE_THE_CHOICES

        val roleLabelIndex: Int
            get() = view.filter().role()
                .map { role -> role.ordinal + LABELS_BEFORE_THE_CHOICES }
                .orElse(ALL_CHOICES_LABEL)

        fun offersLabels(bandLabelIndex: Int, roleLabelIndex: Int): Boolean =
            bandLabelIndex in view.bandLabels().indices && roleLabelIndex in view.roleLabels().indices

        fun offersPlayer(playerId: Int): Boolean = view.lines().any { line -> line.playerId() == playerId }

        fun filterOf(bandLabelIndex: Int, roleLabelIndex: Int): MarketFilterView {
            val role = roleOfLabel(roleLabelIndex)
            return MarketFilterView(bandLabelIndex - LABELS_BEFORE_THE_CHOICES, role)
        }
    }

    data class MarketPlayerSheet(
        val player: PlayerDetailView,
        val playerId: Int,
        val filter: MarketFilterView,
        val response: String = "",
    ) : LeagueScreenState

    data class Coach(val view: CoachView, val pendingTraining: TrainingChoice? = null) : LeagueScreenState {

        fun enabledButtonFor(choice: TrainingChoice): Boolean =
            view.trainingButtons().any { button -> button.choice() == choice && button.enabled() }

        fun confirmationText(): String? =
            view.trainingButtons().firstOrNull { button -> button.choice() == pendingTraining }?.confirmation()
    }

    data class History(val view: SeasonHistoryView) : LeagueScreenState

    data class CupBoard(
        val board: CupBoardView,
        val selectedView: CupViewMode,
        val selectedTurn: Int,
    ) : LeagueScreenState

    data class TeamSheet(
        val squad: SquadView,
        val returnTo: LeagueScreenState,
        val tracking: TeamTrackingView? = null,
    ) : LeagueScreenState {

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

    data class MatchAnalysisSheet(
        val analysis: MatchAnalysis,
        val viewpoint: MatchSide,
        val homeName: String,
        val awayName: String,
        val returnTo: Playing,
    ) : LeagueScreenState

    data class RoundSalesSheet(val view: RoundSalesView, val next: LeagueScreenState) : LeagueScreenState

    data class ManagementMessageSheet(val view: ManagementMessageView, val next: LeagueScreenState) : LeagueScreenState

    data class TrackedTeamsSheet(val view: TrackedRoundView, val next: LeagueScreenState) : LeagueScreenState

    data class RecordBoard(val view: RecordBoardView, val resetRequested: Boolean = false) : LeagueScreenState

    data class RecordNewsSheet(val view: RecordNewsView, val next: LeagueScreenState) : LeagueScreenState

    data class RoundAvailability(val view: RoundAvailabilityView) : LeagueScreenState

    data class RoundFailed(val reason: String) : LeagueScreenState

    data class LeagueFailed(val reason: String) : LeagueScreenState
}
