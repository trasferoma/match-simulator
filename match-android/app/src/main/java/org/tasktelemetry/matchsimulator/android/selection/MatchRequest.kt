package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide

data class MatchRequest(
    val home: Squad,
    val away: Squad,
    val seed: Long,
    val controlledSide: MatchSide? = null,
    val viewMode: MatchViewMode = MatchViewMode.HIGHLIGHTS,
)
