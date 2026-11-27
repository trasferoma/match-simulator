package org.tasktelemetry.matchsimulator.android.selection

import org.tasktelemetry.matchsimulator.coach.squad.Squad

sealed interface BundledTeam {

    val fileName: String

    val displayName: String

    data class Valid(override val fileName: String, val squad: Squad) : BundledTeam {

        override val displayName: String = squad.name()
    }

    data class Invalid(override val fileName: String, val message: String) : BundledTeam {

        override val displayName: String = fileName
    }
}
