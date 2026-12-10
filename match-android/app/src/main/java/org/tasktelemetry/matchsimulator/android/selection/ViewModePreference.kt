package org.tasktelemetry.matchsimulator.android.selection

interface ViewModePreference {

    fun read(): MatchViewMode

    fun write(mode: MatchViewMode)
}
