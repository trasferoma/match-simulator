package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk
import org.tasktelemetry.matchsimulator.league.presentation.LineupView

data class LineupSheet(val teamName: String, val view: LineupView)

sealed interface FriendlyLineupState {

    fun sheet(): LineupSheet?

    fun isReadyFor(guided: GuidedTeam?): Boolean

    fun selections(): MatchSelections

    data object Unguided : FriendlyLineupState {

        override fun sheet(): LineupSheet? = null

        override fun isReadyFor(guided: GuidedTeam?): Boolean = guided == null

        override fun selections(): MatchSelections = MatchSelections.free()
    }

    data class Guided(
        val team: GuidedTeam,
        val desk: LineupDesk,
        val view: LineupView,
        val sheetOpen: Boolean,
        val confirmed: SideSelection?,
    ) : FriendlyLineupState {

        override fun sheet(): LineupSheet? {
            if (!sheetOpen) {
                return null
            }
            val teamName = team.squad.name()
            return LineupSheet(teamName, view)
        }

        override fun isReadyFor(guided: GuidedTeam?): Boolean = guided == team && confirmed != null

        override fun selections(): MatchSelections {
            val guidedSelection = confirmed ?: SideSelection.free()
            val automaticSelection = SideSelection.free()
            return when (team.side) {
                MatchSide.HOME -> MatchSelections(guidedSelection, automaticSelection)
                MatchSide.AWAY -> MatchSelections(automaticSelection, guidedSelection)
            }
        }
    }
}
