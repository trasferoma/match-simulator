package org.tasktelemetry.matchsimulator.android.selection

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SharedPreferencesViewModePreferenceTest {

    private val preferences = FakeSharedPreferences()

    @Test
    fun withNothingSavedTheHighlightsAreTheDefault() {
        val preference = SharedPreferencesViewModePreference(preferences)

        assertThat(preference.read()).isEqualTo(MatchViewMode.HIGHLIGHTS)
    }

    @Test
    fun everyViewModeIsSavedAndReadBackByANewInstanceOverTheSameFile() {
        MatchViewMode.values().forEach { mode ->
            SharedPreferencesViewModePreference(preferences).write(mode)

            val afterRestart = SharedPreferencesViewModePreference(preferences)

            assertThat(afterRestart.read()).isEqualTo(mode)
        }
    }

    @Test
    fun aCorruptSavedValueFallsBackToTheHighlights() {
        preferences.putRawString("tipo_partita", "NOT_A_VIEW_MODE")
        val preference = SharedPreferencesViewModePreference(preferences)

        assertThat(preference.read()).isEqualTo(MatchViewMode.HIGHLIGHTS)
    }
}
