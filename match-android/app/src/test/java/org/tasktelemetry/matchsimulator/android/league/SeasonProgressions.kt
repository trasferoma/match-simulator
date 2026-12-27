package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.past.PastProgress
import org.tasktelemetry.matchsimulator.league.past.PastProgressListener
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter

private val firstSeasons: FirstSeasonStarter by lazy { FirstSeasonStarter.standard() }

internal val QUIET_PROGRESS = PastProgress(1, 5, 1, 38)

internal fun playQuietPast(league: League, listener: PastProgressListener): Season {
    val season = firstSeasons.start(league)
    listener.advanced(QUIET_PROGRESS)
    return season
}

internal fun quietPastProgression(): SeasonProgression = SeasonProgression.standard(::playQuietPast)

internal fun progressionClosingRoundsWith(closeRound: (Season, ExternalMatchResult) -> Unit): SeasonProgression =
    progressionClosingRoundsAndPlayingThePastWith(closeRound, ::playQuietPast)

internal fun progressionClosingRoundsAndPlayingThePastWith(
    closeRound: (Season, ExternalMatchResult) -> Unit,
    playPast: (League, PastProgressListener) -> Season,
): SeasonProgression {
    val standard = quietPastProgression()
    return SeasonProgression(closeRound, standard.closeCupTurn, standard.startNextSeason, playPast)
}
