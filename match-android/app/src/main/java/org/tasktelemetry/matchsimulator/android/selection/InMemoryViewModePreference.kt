package org.tasktelemetry.matchsimulator.android.selection

class InMemoryViewModePreference(private var mode: MatchViewMode = MatchViewMode.DEFAULT) : ViewModePreference {

    override fun read(): MatchViewMode = mode

    override fun write(mode: MatchViewMode) {
        this.mode = mode
    }
}
