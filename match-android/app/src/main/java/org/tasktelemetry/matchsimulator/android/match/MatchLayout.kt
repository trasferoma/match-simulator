package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode

data class MatchLayout(
    val scoreboard: Boolean,
    val strip: Boolean,
    val field: Boolean,
    val replayLabel: Boolean,
    val currentLine: Boolean,
    val lineList: Boolean,
    val dugoutButton: Boolean,
    val stopPanel: Boolean,
) {

    companion object {

        fun of(mode: MatchViewMode, fieldShown: Boolean, hasControlledTeam: Boolean): MatchLayout {
            val highlights = mode == MatchViewMode.HIGHLIGHTS
            val quick = mode == MatchViewMode.QUICK
            return MatchLayout(
                scoreboard = true,
                strip = highlights,
                field = fieldShown,
                replayLabel = highlights && fieldShown,
                currentLine = !quick && (fieldShown || !highlights),
                lineList = quick || (highlights && !fieldShown),
                dugoutButton = hasControlledTeam && !quick,
                stopPanel = quick,
            )
        }
    }
}
