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
) {

    companion object {

        fun of(mode: MatchViewMode, fieldShown: Boolean, hasControlledTeam: Boolean): MatchLayout {
            val highlights = mode == MatchViewMode.HIGHLIGHTS
            return MatchLayout(
                scoreboard = true,
                strip = highlights,
                field = fieldShown,
                replayLabel = highlights && fieldShown,
                currentLine = fieldShown || !highlights,
                lineList = highlights && !fieldShown,
                dugoutButton = hasControlledTeam,
            )
        }
    }
}
