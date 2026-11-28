package org.tasktelemetry.matchsimulator.android.match

import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

@OptIn(ExperimentalCoroutinesApi::class)
class HighlightsPlayerTest {

    private val firstView = ScriptedSegments.viewAt(0)
    private val secondView = ScriptedSegments.viewAt(1)
    private val thirdView = ScriptedSegments.viewAt(2)
    private val fourthView = ScriptedSegments.viewAt(3)

    @Test
    fun showsAppendLinesInOrderAndWaitsLastExactlyTheirDuration() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        val recorded = mutableListOf<Pair<Long, MatchScreenState>>()
        val recording = launch(UnconfinedTestDispatcher(testScheduler)) {
            player.state.collect { recorded.add(testScheduler.currentTime to it) }
        }
        beats.sendBeat(HighlightBeat.Show.field("field 0", firstView))
        beats.sendBeat(HighlightBeat.Wait(Duration.ofMillis(150)))
        beats.sendBeat(HighlightBeat.Show("field 1", secondView, "first line"))
        beats.sendBeat(HighlightBeat.Wait(Duration.ofMillis(1500)))
        beats.sendBeat(HighlightBeat.Show("field 2", thirdView, "second line"))
        beats.sendBeat(HighlightBeat.Wait(Duration.ofMillis(2200)))
        beats.sendBeat(HighlightBeat.Show.field("field 3", fourthView))
        beats.close()

        player.play(beats)
        recording.cancel()

        val playing = recorded.map { it.second }.filterIsInstance<MatchScreenState.Playing>()
        assertThat(recorded.map { it.first }).containsExactly(0L, 0L, 150L, 1650L, 3850L)
        assertThat(playing.map { it.pitch }).containsExactly(firstView, secondView, thirdView, fourthView)
        assertThat(playing.map { it.lines }).containsExactly(
            emptyList(),
            listOf("first line"),
            listOf("first line", "second line"),
            listOf("first line", "second line"),
        )
        assertThat(playing.last().lines.last()).isEqualTo("second line")
        assertThat(testScheduler.currentTime).isEqualTo(3850L)
    }

    @Test
    fun aShowWithoutTextKeepsTheLinesAndAWaitOfZeroDoesNotAdvanceTime() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Show("field 1", secondView, "only line"))
        beats.sendBeat(HighlightBeat.Wait(Duration.ZERO))
        beats.sendBeat(HighlightBeat.Show.field("field 2", thirdView))
        beats.close()

        player.play(beats)

        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.pitch).isEqualTo(thirdView)
        assertThat(state.lines).containsExactly("only line")
        assertThat(testScheduler.currentTime).isZero()
    }

    @Test
    fun theStateBeforeTheFirstShowHasNoLines() {
        val player = HighlightsPlayer()

        assertThat(player.state.value).isEqualTo(MatchScreenState.Starting)
        assertThat(player.state.value.lines).isEmpty()
    }

    private suspend fun Channel<MatchStep>.sendBeat(beat: HighlightBeat) = send(MatchStep.Beat(beat))
}
