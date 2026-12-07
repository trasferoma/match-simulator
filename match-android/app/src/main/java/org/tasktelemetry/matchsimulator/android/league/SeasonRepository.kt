package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.model.Season

interface SeasonRepository {

    fun hasSave(): Boolean

    fun load(): Season

    fun save(season: Season)
}
