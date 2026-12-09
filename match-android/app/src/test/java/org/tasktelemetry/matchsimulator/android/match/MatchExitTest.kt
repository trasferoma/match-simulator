package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.dugout.DugoutView

class MatchExitTest {

    private val calls = mutableListOf<String>()
    private val pitch = ScriptedSegments.viewAt(1)
    private val dugoutState = DugoutState(
        DugoutView(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()), null, null,
    )
    private val starting = MatchScreenState.Starting
    private val playing = MatchScreenState.Playing(pitch, emptyList())
    private val inDugout = MatchScreenState.InDugout(pitch, emptyList(), dugoutState)
    private val finished = MatchScreenState.Finished(pitch, emptyList(), MatchResult(ReferenceMatch.played.summary, 1L))
    private val failed = MatchScreenState.Failed(MatchFailure.of(IllegalStateException("broken")))
    private val statesOtherThanFinished = listOf(starting, playing, inDugout, failed)

    @Test
    fun backOnTheResultLeavesTheResult() {
        val exit = recordingExit()

        exit.onBack(finished)

        assertThat(calls).containsExactly("leaveResult")
    }

    @Test
    fun backOnEveryOtherStateAbandonsTheMatch() {
        val exit = recordingExit()

        statesOtherThanFinished.forEach { exit.onBack(it) }

        assertThat(calls).containsExactly("abandoned", "abandoned", "abandoned", "abandoned")
    }

    @Test
    fun theFailureActionAbandonsTheMatchAndNeverLeavesTheResult() {
        val exit = recordingExit()

        exit.onFailureAction()

        assertThat(calls).containsExactly("abandoned")
    }

    @Test
    fun theFriendlyExitKeepsTheLabelsOfTodayAndSendsBothActionsBackToTheSelection() {
        var backToSelection = 0
        val exit = MatchExit.friendly { backToSelection++ }

        exit.onLeaveResult()
        exit.onAbandoned()

        assertThat(exit.finishedActionLabel).isEqualTo(R.string.new_match)
        assertThat(exit.failureActionLabel).isEqualTo(R.string.back_to_selection)
        assertThat(exit.resultPendingNotice).isNull()
        assertThat(backToSelection).isEqualTo(2)
    }

    @Test
    fun theFriendlyExitStartsWithoutTheRatingsActionAndAcceptsOneThroughCopy() {
        val shown = mutableListOf<MatchResult>()
        val exit = MatchExit.friendly {}
        val withRatings = exit.copy(onShowRatings = { result -> shown.add(result) })

        withRatings.onShowRatings?.invoke(finished.result)

        assertThat(exit.onShowRatings).isNull()
        assertThat(shown).containsExactly(finished.result)
    }

    @Test
    fun backIsRefusedOnTheResultWhileTheResultIsPending() {
        val exit = recordingExit(resultPendingNotice = R.string.new_match)

        assertThat(exit.acceptsBack(finished)).isFalse()
    }

    @Test
    fun backIsAcceptedOnTheResultWhenNothingIsPending() {
        val exit = recordingExit(resultPendingNotice = null)

        assertThat(exit.acceptsBack(finished)).isTrue()
    }

    @Test
    fun backIsAcceptedOnEveryOtherStateWithOrWithoutAPendingResult() {
        val pending = recordingExit(resultPendingNotice = R.string.new_match)
        val notPending = recordingExit(resultPendingNotice = null)

        statesOtherThanFinished.forEach {
            assertThat(pending.acceptsBack(it)).isTrue()
            assertThat(notPending.acceptsBack(it)).isTrue()
        }
    }

    @Test
    fun theLabelsOfTheResultAndOfTheFailureStayDistinct() {
        val exit = recordingExit()

        assertThat(exit.finishedActionLabel).isEqualTo(FINISHED_LABEL)
        assertThat(exit.failureActionLabel).isEqualTo(FAILURE_LABEL)
        assertThat(exit.finishedActionLabel).isNotEqualTo(exit.failureActionLabel)
    }

    private fun recordingExit(resultPendingNotice: Int? = null) =
        MatchExit(
            finishedActionLabel = FINISHED_LABEL,
            failureActionLabel = FAILURE_LABEL,
            onMatchOver = { calls.add("matchOver") },
            onLeaveResult = { calls.add("leaveResult") },
            onAbandoned = { calls.add("abandoned") },
            resultPendingNotice = resultPendingNotice,
        )

    private companion object {
        const val FINISHED_LABEL = 1001
        const val FAILURE_LABEL = 1002
    }
}
