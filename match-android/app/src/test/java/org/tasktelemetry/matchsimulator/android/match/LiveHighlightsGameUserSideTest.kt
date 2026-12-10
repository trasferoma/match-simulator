package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch

class LiveHighlightsGameUserSideTest {

    private val script = UserInjuryScript()
    private val highlights = LiveHighlightsMatch.standard(HighlightsConfigReader().readDefault())
    private val game = LiveHighlightsGame(script::prepare, script::keepTheMatch, highlights)
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()

    @Test
    fun aGameGuidedOnTheAwaySideMarksOnlyTheAwayInjury() {
        val told = playGuidedBy(MatchSide.AWAY)

        assertMarksOnly(told, MatchSide.AWAY)
    }

    @Test
    fun theSameGameInstancePassesEachMatchItsOwnSide() {
        val homeMatch = playGuidedBy(MatchSide.HOME)
        val awayMatch = playGuidedBy(MatchSide.AWAY)

        assertMarksOnly(homeMatch, MatchSide.HOME)
        assertMarksOnly(awayMatch, MatchSide.AWAY)
    }

    @Test
    fun aGameWithoutControlMarksNothing() {
        val listener = RecordedHighlights()
        val selections = MatchSelections.free()

        game.play(home, away, SEED, selections, listener, null)

        assertThat(listener.toldLines).isNotEmpty()
        assertThat(listener.markedLines()).isEmpty()
    }

    private fun playGuidedBy(side: MatchSide): RecordedHighlights {
        val listener = RecordedHighlights()
        val control = script.highlightsControlOf(side)
        script.playUntilTheInjuriesAreDelivered { playWith(control, listener) }
        return listener
    }

    private fun playWith(control: HumanControl, listener: RecordedHighlights) {
        val selections = MatchSelections.free()
        game.play(home, away, SEED, selections, listener, control)
    }

    private fun assertMarksOnly(told: RecordedHighlights, side: MatchSide) {
        val guidedName = script.injuredPlayerName(side)
        val otherName = script.injuredPlayerName(side.opposite())
        val guidedLine = told.toldLines.single { it.contains(guidedName) }
        val otherLine = told.toldLines.single { it.contains(otherName) }

        assertThat(guidedLine).startsWith(RecordedHighlights.INJURY_LABEL)
        assertThat(otherLine).doesNotStartWith(RecordedHighlights.INJURY_LABEL)
    }

    private companion object {
        const val SEED = 42L
    }
}
