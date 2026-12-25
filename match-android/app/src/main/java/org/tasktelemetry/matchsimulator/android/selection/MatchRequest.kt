package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide

data class MatchRequest(
    val home: Squad,
    val away: Squad,
    val seed: Long,
    val controlledSide: MatchSide? = null,
    val viewMode: MatchViewMode = MatchViewMode.HIGHLIGHTS,
    val starRater: StarRater = WHOLE_SCALE_STAR_RATER,
    val selections: MatchSelections = MatchSelections.free(),
    val format: MatchFormat = MatchFormat.REGULAR,
    val engine: MatchEngineChoice = MatchEngineChoice.CURRENT,
) {

    private companion object {
        val WHOLE_SCALE_STAR_RATER = StarRater()
    }
}
