package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.narration.PitchView

sealed interface MatchScreenState {

    val lines: List<String>

    data object Starting : MatchScreenState {

        override val lines: List<String> = emptyList()
    }

    data class Playing(val pitch: PitchView, override val lines: List<String>) : MatchScreenState

    data class Finished(val pitch: PitchView, override val lines: List<String>, val result: MatchResult) :
        MatchScreenState

    data class Failed(val failure: MatchFailure) : MatchScreenState {

        override val lines: List<String> = emptyList()
    }
}
