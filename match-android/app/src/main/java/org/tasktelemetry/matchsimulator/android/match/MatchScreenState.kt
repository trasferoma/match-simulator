package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.narration.PitchView

sealed interface MatchScreenState {

    val lines: List<String>

    data object Starting : MatchScreenState {

        override val lines: List<String> = emptyList()
    }

    data class Playing(
        val pitch: PitchView,
        override val lines: List<String>,
        val dugoutRequest: DugoutRequest = DugoutRequest.UNAVAILABLE,
        val field: FieldFrame? = null,
        val possession: String? = null,
        val benchSignal: BenchSignalView? = null,
    ) : MatchScreenState {

        val currentLine: String? get() = possession ?: lines.lastOrNull()

        val shownBenchSignal: BenchSignalView?
            get() = if (dugoutRequest == DugoutRequest.AVAILABLE) benchSignal else null
    }

    data class InDugout(val pitch: PitchView, override val lines: List<String>, val dugout: DugoutState) :
        MatchScreenState

    data class AtStop(
        val pitch: PitchView,
        override val lines: List<String>,
        val title: String,
        val benchSignal: BenchSignalView? = null,
    ) : MatchScreenState

    data class Finished(val pitch: PitchView, override val lines: List<String>, val result: MatchResult) :
        MatchScreenState

    data class Failed(val failure: MatchFailure) : MatchScreenState {

        override val lines: List<String> = emptyList()
    }
}
