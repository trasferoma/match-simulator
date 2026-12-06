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
import org.tasktelemetry.matchsimulator.android.dugout.DugoutRequest
import org.tasktelemetry.matchsimulator.narration.PitchView
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

@OptIn(ExperimentalCoroutinesApi::class)
class HighlightsPlayerTest {

    private val firstView = ScriptedSegments.viewAt(0)
    private val secondView = ScriptedSegments.viewAt(1)
    private val thirdView = ScriptedSegments.viewAt(2)
    private val fourthView = ScriptedSegments.viewAt(3)
    private val openingScene = ScriptedSegments.sceneWithBallAt(0.5)
    private val movedScene = ScriptedSegments.sceneWithBallAt(0.8)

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
    fun aPossessionIsTheCurrentLineWithoutEnteringTheToldLines() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Show("field 1", secondView, "a stop"))
        beats.sendBeat(HighlightBeat.Possession(thirdView, "Rossi (attaccante)"))
        beats.close()

        player.play(beats)

        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.pitch).isEqualTo(thirdView)
        assertThat(state.possession).isEqualTo("Rossi (attaccante)")
        assertThat(state.currentLine).isEqualTo("Rossi (attaccante)")
        assertThat(state.lines).containsExactly("a stop")
    }

    @Test
    fun aShowWithTextReplacesThePossessionAsTheCurrentLine() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Possession(secondView, "Rossi (attaccante)"))
        beats.sendBeat(HighlightBeat.Possession(thirdView, "Bianchi (difensore)"))
        beats.sendBeat(HighlightBeat.Show("field 3", fourthView, "a stop"))
        beats.close()

        player.play(beats)

        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.possession).isNull()
        assertThat(state.currentLine).isEqualTo("a stop")
        assertThat(state.lines).containsExactly("a stop")
    }

    @Test
    fun aShowWithoutTextKeepsThePossession() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Possession(secondView, "Rossi (attaccante)"))
        beats.sendBeat(HighlightBeat.Show.field("field 3", thirdView))
        beats.close()

        player.play(beats)

        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.pitch).isEqualTo(thirdView)
        assertThat(state.currentLine).isEqualTo("Rossi (attaccante)")
    }

    @Test
    fun theStateBeforeTheFirstShowHasNoLines() {
        val player = HighlightsPlayer()

        assertThat(player.state.value).isEqualTo(MatchScreenState.Starting)
        assertThat(player.state.value.lines).isEmpty()
    }

    @Test
    fun theFieldShownAppearsAtOnceWithoutWaiting() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Show.field("field 0", firstView))
        beats.sendBeat(HighlightBeat.FieldShown(openingScene))
        beats.close()

        player.play(beats)

        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.field).isEqualTo(FieldFrame(openingScene, 0))
        assertThat(testScheduler.currentTime).isZero()
    }

    @Test
    fun aFieldMovePublishesTheSceneWithItsDurationAndThenWaitsThatLong() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        val recorded = mutableListOf<Pair<Long, MatchScreenState>>()
        val recording = launch(UnconfinedTestDispatcher(testScheduler)) {
            player.state.collect { recorded.add(testScheduler.currentTime to it) }
        }
        beats.sendBeat(HighlightBeat.Show.field("field 0", firstView))
        beats.sendBeat(HighlightBeat.FieldShown(openingScene))
        beats.sendBeat(HighlightBeat.FieldMove(movedScene, Duration.ofMillis(1200)))
        beats.sendBeat(HighlightBeat.Show.field("field 1", secondView))
        beats.close()

        player.play(beats)
        recording.cancel()

        val moved = recorded.filter { (it.second as? MatchScreenState.Playing)?.field?.scene == movedScene }
        assertThat(moved.first().first).isZero()
        assertThat(moved.first().second).isEqualTo(playingWith(FieldFrame(movedScene, 1200), firstView))
        assertThat(recorded.last().first).isEqualTo(1200L)
        assertThat(testScheduler.currentTime).isEqualTo(1200L)
    }

    @Test
    fun aFieldMoveOfZeroDurationChangesTheSceneWithoutAnimationOrWaiting() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Show.field("field 0", firstView))
        beats.sendBeat(HighlightBeat.FieldShown(openingScene))
        beats.sendBeat(HighlightBeat.FieldMove(movedScene, Duration.ZERO))
        beats.close()

        player.play(beats)

        val state = player.state.value as MatchScreenState.Playing
        assertThat(state.field).isEqualTo(FieldFrame(movedScene, 0))
        assertThat(testScheduler.currentTime).isZero()
    }

    @Test
    fun aFieldMoveWithoutAShowBeforeItIsPlayedAndTheNextShowCarriesTheMovedField() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.FieldShown(openingScene))
        beats.sendBeat(HighlightBeat.FieldMove(movedScene, Duration.ofMillis(300)))
        beats.sendBeat(HighlightBeat.Show("field 1", secondView, "line"))
        beats.close()

        player.play(beats)

        assertThat(player.state.value).isEqualTo(playingWith(FieldFrame(movedScene, 300), secondView, "line"))
        assertThat(testScheduler.currentTime).isEqualTo(300L)
    }

    @Test
    fun theFieldHiddenRemovesTheFieldAndKeepsTheLines() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Show("field 0", firstView, "line"))
        beats.sendBeat(HighlightBeat.FieldShown(openingScene))
        beats.sendBeat(HighlightBeat.FieldHidden())
        beats.close()

        player.play(beats)

        assertThat(player.state.value).isEqualTo(playingWith(null, firstView, "line"))
    }

    @Test
    fun aFieldMoveWithoutAShownFieldIsAnError() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.Show.field("field 0", firstView))
        beats.sendBeat(HighlightBeat.FieldMove(movedScene, Duration.ofMillis(100)))
        beats.close()

        val failure = runCatching { player.play(beats) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(IllegalStateException::class.java).hasMessageContaining("moved")
    }

    @Test
    fun aFieldHiddenWhenTheFieldWasAlreadyHiddenIsAnError() = runTest {
        val player = HighlightsPlayer()
        val beats = Channel<MatchStep>(Channel.UNLIMITED)
        beats.sendBeat(HighlightBeat.FieldShown(openingScene))
        beats.sendBeat(HighlightBeat.FieldHidden())
        beats.sendBeat(HighlightBeat.FieldHidden())
        beats.close()

        val failure = runCatching { player.play(beats) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(IllegalStateException::class.java).hasMessageContaining("hidden")
    }

    private fun playingWith(field: FieldFrame?, pitch: PitchView, vararg lines: String) =
        MatchScreenState.Playing(pitch, lines.toList(), DugoutRequest.UNAVAILABLE, field)

    private suspend fun Channel<MatchStep>.sendBeat(beat: HighlightBeat) = send(MatchStep.Beat(beat))
}
