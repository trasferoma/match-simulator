package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.engine.MatchSide

data class MatchRequest(
    val home: BundledTeam.Valid,
    val away: BundledTeam.Valid,
    val seed: Long,
    val controlledSide: MatchSide? = null,
    val viewMode: MatchViewMode = MatchViewMode.HIGHLIGHTS,
)
