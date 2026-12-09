package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment
import org.tasktelemetry.matchsimulator.summary.MatchSummary

object ReferenceMatch {

    const val SEED = 42L

    class Played(val toldLines: List<String>, val summary: MatchSummary)

    val played: Played by lazy { playWithoutTheApp() }

    private fun playWithoutTheApp(): Played {
        val config = HighlightsConfigReader().readDefault()
        val game = LiveHighlightsGame.standard(config)
        val listener = StopLinesListener()
        val summary = game.play(ExampleTeams.home(), ExampleTeams.away(), SEED, MatchSelections.free(), listener, null)
        return Played(listener.toldLines, summary)
    }

    private class StopLinesListener : HighlightsListener {

        val toldLines = mutableListOf<String>()

        override fun segmentNarrated(segment: NarratedSegment) {
            val lines = when (segment) {
                is NarratedSegment.Stop -> segment.lines()
                is NarratedSegment.ReplayStop -> segment.lines()
                is NarratedSegment.Frame -> emptyList()
            }
            lines.forEach { toldLines.add(it.text()) }
        }

        override fun chronicleFinished() = Unit

        override fun chroniclePaused() = Unit
    }
}
