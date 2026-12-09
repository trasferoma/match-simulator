package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection

data class MatchSelections(val home: SideSelection, val away: SideSelection) {

    companion object {

        fun free(): MatchSelections {
            val homeSelection = SideSelection.free()
            val awaySelection = SideSelection.free()
            return MatchSelections(homeSelection, awaySelection)
        }
    }
}
