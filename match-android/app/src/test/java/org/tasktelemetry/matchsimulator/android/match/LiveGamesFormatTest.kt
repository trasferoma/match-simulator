package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LiveGamesFormatTest {

    private val config = HighlightsConfigReader().readDefault()
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val selections = MatchSelections.free()

    @Test
    fun theHighlightsGameInTheRegularFormatGivesNoKnockoutResult() {
        val summary = playHighlights(MatchFormat.REGULAR)

        assertThat(summary.knockoutResult()).isEmpty()
    }

    @Test
    fun theHighlightsGameInTheKnockoutFormatGivesTheKnockoutResult() {
        val summary = playHighlights(MatchFormat.KNOCKOUT)

        assertThat(summary.knockoutResult()).isPresent()
    }

    @Test
    fun theFullMatchGameInTheRegularFormatGivesNoKnockoutResult() {
        val summary = playFullMatch(MatchFormat.REGULAR)

        assertThat(summary.knockoutResult()).isEmpty()
    }

    @Test
    fun theFullMatchGameInTheKnockoutFormatGivesTheKnockoutResult() {
        val summary = playFullMatch(MatchFormat.KNOCKOUT)

        assertThat(summary.knockoutResult()).isPresent()
    }

    private fun playHighlights(format: MatchFormat): MatchSummary {
        val game = LiveHighlightsGame.standard(config, format)
        val listener = SilentHighlights()
        return game.play(home, away, SEED, selections, listener, null)
    }

    private fun playFullMatch(format: MatchFormat): MatchSummary {
        val game = LiveFullMatchGame.standard(config, format)
        val listener = SilentFullMatch()
        return game.play(home, away, SEED, selections, listener, null)
    }

    private class SilentHighlights : HighlightsListener {

        override fun segmentNarrated(segment: NarratedSegment) = Unit

        override fun chronicleFinished() = Unit

        override fun chroniclePaused() = Unit
    }

    private class SilentFullMatch : FullMatchListener {

        override fun beatsReady(beats: List<HighlightBeat>) = Unit

        override fun matchFinished() = Unit

        override fun matchPaused() = Unit
    }

    private companion object {
        const val SEED = 42L
    }
}
