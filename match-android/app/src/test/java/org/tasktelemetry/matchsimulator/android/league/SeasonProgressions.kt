package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult
import org.tasktelemetry.matchsimulator.league.model.Season

internal fun progressionClosingRoundsWith(closeRound: (Season, ExternalMatchResult) -> Unit): SeasonProgression {
    val standard = SeasonProgression.standard()
    return SeasonProgression(closeRound, standard.closeCupTurn, standard.startNextSeason)
}
