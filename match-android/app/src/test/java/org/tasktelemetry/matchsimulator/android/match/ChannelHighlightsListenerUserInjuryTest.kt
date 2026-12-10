package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.Channel
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace
import org.tasktelemetry.matchsimulator.narration.highlights.LinePause
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedLine
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment

class ChannelHighlightsListenerUserInjuryTest {

    private val config = HighlightsConfigReader().readDefault()
    private val steps = Channel<MatchStep>(Channel.UNLIMITED)
    private val listener = ChannelHighlightsListener(HighlightsPace(config), steps)
    private val view = ScriptedSegments.viewAt(2)

    @Test
    fun theDedicatedPauseOfTheLastStopArrivesBetweenTheInjuryAndTheSuspension() {
        listener.segmentNarrated(lastStopWithInjuryAndSuspension())

        val sent = beatsSent()

        val fieldShown = HighlightBeat.Show.field("field", view)
        val pauseBeforeInjury = HighlightBeat.Wait(config.eventLinePause())
        val injuryShown = HighlightBeat.Show("field", view, INJURY_TEXT)
        val dedicatedPause = HighlightBeat.Wait(config.userInjuryPause())
        val suspensionShown = HighlightBeat.Show("field", view, SUSPENSION_TEXT)
        assertThat(sent).containsExactly(fieldShown, pauseBeforeInjury, injuryShown, dedicatedPause, suspensionShown)
    }

    @Test
    fun forgettingThePendingPauseAtTheEndOfTheChronicleDoesNotCancelTheDedicatedPause() {
        listener.segmentNarrated(lastStopWithInjuryAndSuspension())

        listener.chronicleFinished()
        val sent = beatsSent()

        val dedicatedPause = HighlightBeat.Wait(config.userInjuryPause())
        assertThat(sent).contains(dedicatedPause)
    }

    @Test
    fun forgettingThePendingPauseWhenTheChronicleIsPausedDoesNotCancelTheDedicatedPause() {
        listener.segmentNarrated(lastStopWithInjuryAndSuspension())

        listener.chroniclePaused()
        val sent = beatsSent()

        val dedicatedPause = HighlightBeat.Wait(config.userInjuryPause())
        assertThat(sent).contains(dedicatedPause)
    }

    private fun lastStopWithInjuryAndSuspension(): NarratedSegment {
        val injury = NarratedLine(INJURY_TEXT, LinePause.EVENT_LINE, "field", view, true)
        val suspension = NarratedLine(SUSPENSION_TEXT, LinePause.EVENT_LINE, "field", view)
        val lines = listOf(injury, suspension)
        return NarratedSegment.Stop("field", view, lines, false)
    }

    private fun beatsSent(): List<HighlightBeat> {
        val sent = generateSequence { steps.tryReceive().getOrNull() }.toList()
        return sent.filterIsInstance<MatchStep.Beat>().map { it.beat }
    }

    private companion object {
        const val INJURY_TEXT = "INFORTUNIO. injury"
        const val SUSPENSION_TEXT = "suspended"
    }
}
