package org.tasktelemetry.matchsimulator.android.match

import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.narration.field.LiveFullMatch
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch

@OptIn(ExperimentalCoroutinesApi::class)
class UserInjuryOnThePhoneTest {

    private val script = UserInjuryScript()
    private val config = HighlightsConfigReader().readDefault()
    private val highlights = LiveHighlightsMatch.standard(config)
    private val fullMatch = LiveFullMatch.standard(config)
    private val highlightsGame = LiveHighlightsGame(script::prepare, script::keepTheMatch, highlights)
    private val fullMatchGame = LiveFullMatchGame(script::prepare, script::keepTheMatch, fullMatch)
    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val dedicatedPause: Duration = config.userInjuryPause()

    @Test
    fun theHighlightsPlayerShowsTheMarkedLineAndWaitsTheDedicatedPauseAfterIt() = runTest {
        val beats = highlightsBeatsGuidedBy(MatchSide.HOME)

        val player = playedByThePhone(beats)

        assertOnlyTheGuidedLineIsMarked(player, MatchSide.HOME)
        assertTheDedicatedPauseFollowsTheMarkedLine(beats)
        assertThat(testScheduler.currentTime).isGreaterThanOrEqualTo(dedicatedPause.toMillis())
    }

    @Test
    fun theFullMatchStateShowsTheMarkedLineAndWaitsTheDedicatedPauseAfterIt() = runTest {
        val beats = fullMatchBeatsGuidedBy(MatchSide.HOME)

        val player = playedByThePhone(beats)

        assertOnlyTheGuidedLineIsMarked(player, MatchSide.HOME)
        assertTheDedicatedPauseFollowsTheMarkedLine(beats)
        assertThat(testScheduler.currentTime).isGreaterThanOrEqualTo(dedicatedPause.toMillis())
    }

    private fun highlightsBeatsGuidedBy(side: MatchSide): List<HighlightBeat> {
        val steps = Channel<MatchStep>(Channel.UNLIMITED)
        val pace = HighlightsPace(config)
        val listener = ChannelHighlightsListener(pace, steps)
        val control = script.highlightsControlOf(side)
        script.playUntilTheInjuriesAreDelivered { playHighlights(control, listener) }
        return beatsSentTo(steps)
    }

    private fun fullMatchBeatsGuidedBy(side: MatchSide): List<HighlightBeat> {
        val steps = Channel<MatchStep>(Channel.UNLIMITED)
        val listener = ChannelFullMatchListener(steps)
        val control = script.fullMatchControlOf(side)
        script.playUntilTheInjuriesAreDelivered { playFullMatch(control, listener) }
        return beatsSentTo(steps)
    }

    private fun playHighlights(control: HumanControl, listener: ChannelHighlightsListener) {
        val selections = MatchSelections.free()
        highlightsGame.play(home, away, SEED, selections, listener, control)
    }

    private fun playFullMatch(control: HumanControl, listener: ChannelFullMatchListener) {
        val selections = MatchSelections.free()
        fullMatchGame.play(home, away, SEED, selections, listener, control)
    }

    private fun beatsSentTo(steps: Channel<MatchStep>): List<HighlightBeat> {
        val sent = generateSequence { steps.tryReceive().getOrNull() }.toList()
        return sent.filterIsInstance<MatchStep.Beat>().map { it.beat }
    }

    private suspend fun playedByThePhone(beats: List<HighlightBeat>): HighlightsPlayer {
        val steps = Channel<MatchStep>(Channel.UNLIMITED)
        beats.forEach { beat ->
            val step = MatchStep.Beat(beat)
            steps.send(step)
        }
        steps.close()
        val player = HighlightsPlayer()
        player.play(steps)
        return player
    }

    private fun assertOnlyTheGuidedLineIsMarked(player: HighlightsPlayer, side: MatchSide) {
        val toldLines = player.state.value.lines
        val guidedName = script.injuredPlayerName(side)
        val otherName = script.injuredPlayerName(side.opposite())
        val guidedLine = toldLines.single { it.contains(guidedName) }
        val otherLine = toldLines.single { it.contains(otherName) }

        assertThat(guidedLine).startsWith(RecordedHighlights.INJURY_LABEL)
        assertThat(otherLine).doesNotStartWith(RecordedHighlights.INJURY_LABEL)
    }

    private fun assertTheDedicatedPauseFollowsTheMarkedLine(beats: List<HighlightBeat>) {
        val afterTheMarkedLine = beats.dropWhile { !isMarkedLine(it) }.drop(1)
        val firstWait = afterTheMarkedLine.filterIsInstance<HighlightBeat.Wait>().first()
        val expectedWait = HighlightBeat.Wait(dedicatedPause)

        assertThat(firstWait).isEqualTo(expectedWait)
    }

    private fun isMarkedLine(beat: HighlightBeat): Boolean =
        beat is HighlightBeat.Show && beat.text().startsWith(RecordedHighlights.INJURY_LABEL)

    private companion object {
        const val SEED = 42L
    }
}
