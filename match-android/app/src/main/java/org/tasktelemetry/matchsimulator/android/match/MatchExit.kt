package org.tasktelemetry.matchsimulator.android.match

import androidx.annotation.StringRes
import org.tasktelemetry.matchsimulator.android.R

data class MatchExit(
    @StringRes val finishedActionLabel: Int,
    @StringRes val failureActionLabel: Int,
    val onMatchOver: (MatchResult) -> Unit,
    val onLeaveResult: () -> Unit,
    val onAbandoned: () -> Unit,
    @StringRes val resultPendingNotice: Int? = null,
    val onShowRatings: ((MatchResult) -> Unit)? = null,
    val onShowAnalysis: ((MatchResult) -> Unit)? = null,
) {

    fun acceptsBack(state: MatchScreenState): Boolean = !isResultWaiting(state)

    fun onBack(state: MatchScreenState) {
        if (state is MatchScreenState.Finished) {
            onLeaveResult()
            return
        }
        onAbandoned()
    }

    fun onFailureAction() = onAbandoned()

    private fun isResultWaiting(state: MatchScreenState): Boolean =
        state is MatchScreenState.Finished && resultPendingNotice != null

    companion object {

        fun friendly(onBackToSelection: () -> Unit): MatchExit =
            MatchExit(
                finishedActionLabel = R.string.new_match,
                failureActionLabel = R.string.back_to_selection,
                onMatchOver = {},
                onLeaveResult = onBackToSelection,
                onAbandoned = onBackToSelection,
                resultPendingNotice = null,
            )
    }
}
