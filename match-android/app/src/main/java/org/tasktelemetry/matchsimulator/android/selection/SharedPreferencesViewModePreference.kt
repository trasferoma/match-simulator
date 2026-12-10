package org.tasktelemetry.matchsimulator.android.selection

import android.content.Context
import android.content.SharedPreferences

class SharedPreferencesViewModePreference(private val preferences: SharedPreferences) : ViewModePreference {

    override fun read(): MatchViewMode {
        val storedName = preferences.getString(VIEW_MODE_KEY, null)
        val storedMode = MatchViewMode.values().firstOrNull { mode -> mode.name == storedName }
        return storedMode ?: MatchViewMode.DEFAULT
    }

    override fun write(mode: MatchViewMode) {
        val editor = preferences.edit()
        editor.putString(VIEW_MODE_KEY, mode.name)
        editor.apply()
    }

    companion object {

        private const val PREFERENCES_FILE_NAME = "preferenze"
        private const val VIEW_MODE_KEY = "tipo_partita"

        fun inside(context: Context): SharedPreferencesViewModePreference {
            val preferences = context.getSharedPreferences(PREFERENCES_FILE_NAME, Context.MODE_PRIVATE)
            return SharedPreferencesViewModePreference(preferences)
        }
    }
}
