package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.tasktelemetry.matchsimulator.android.dugout.DugoutGate
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.narration.PitchView
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.quick.QuickChronicle
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.topview.MotionSegment

class HighlightsPlayer(
    private val gate: DugoutGate = DugoutGate(),
    private val motion: MotionPlayer = MotionPlayer(),
) {

    private val screen = MutableStateFlow<MatchScreenState>(MatchScreenState.Starting)

    private var field: FieldFrame? = null

    private var benchSignal: BenchSignalView? = null

    private var lastBenchSignalId = 0

    val state: StateFlow<MatchScreenState> = screen.asStateFlow()

    suspend fun play(steps: ReceiveChannel<MatchStep>) {
        for (step in steps) {
            playStep(step)
        }
    }

    fun requestDugout(): Boolean {
        val current = screen.value
        if (current !is MatchScreenState.Playing || !gate.requestDugout()) {
            return false
        }
        val request = gate.currentRequest()
        screen.value = current.copy(dugoutRequest = request)
        return true
    }

    fun announceMatchOver() {
        gate.matchOver()
        val current = screen.value
        if (current is MatchScreenState.Playing) {
            val request = gate.currentRequest()
            screen.value = current.copy(dugoutRequest = request)
        }
    }

    fun leaveStop(): Boolean {
        val current = screen.value
        if (current !is MatchScreenState.AtStop) {
            return false
        }
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(current.pitch, current.lines, request, benchSignal = benchSignal)
        return true
    }

    fun leaveStopForDugout(): Boolean {
        val current = screen.value
        if (current !is MatchScreenState.AtStop) {
            return false
        }
        gate.requestDugout()
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(current.pitch, current.lines, request, benchSignal = benchSignal)
        return true
    }

    fun showResult(result: MatchResult) {
        val current = screen.value
        screen.value = when (current) {
            is MatchScreenState.Playing -> MatchScreenState.Finished(current.pitch, current.lines, result)
            is MatchScreenState.AtStop -> MatchScreenState.Finished(current.pitch, current.lines, result)
            else -> error("the result needs a field to be shown on, but nothing was shown")
        }
    }

    fun fail(failure: MatchFailure) {
        screen.value = MatchScreenState.Failed(failure)
    }

    private suspend fun playStep(step: MatchStep) {
        when (step) {
            is MatchStep.Beat -> playBeat(step.beat)
            is MatchStep.Segment -> playSegment(step)
            is MatchStep.DugoutOpened -> openDugout(step.dugout)
            is MatchStep.DugoutChanged -> changeDugout(step.dugout)
            is MatchStep.Outcomes -> tellOutcomes(step.lines)
            is MatchStep.Stopped -> stopTheMatch(step.stop)
            is MatchStep.Chronicle -> catchUpTheChronicle(step.chronicle)
            is MatchStep.BenchSignalRaised -> raiseBenchSignal(step.label)
            MatchStep.BenchSignalCleared -> clearBenchSignal()
            MatchStep.DugoutClosed -> closeDugout()
        }
    }

    private suspend fun playSegment(step: MatchStep.Segment) {
        val segment = step.segment
        openThePitchIfStarting(segment.viewAfter())
        moveThePlayers(segment)
        tellTheSegment(segment)
        holdThePauseAfter(segment)
        releaseTheSegment(step)
    }

    private suspend fun moveThePlayers(segment: MotionSegment) = motion.play(segment.frames())

    private suspend fun holdThePauseAfter(segment: MotionSegment) {
        val pauseMillis = segment.pauseAfter().toMillis()
        delay(pauseMillis)
    }

    private fun releaseTheSegment(step: MatchStep.Segment) = step.onShown()

    private fun openThePitchIfStarting(pitch: PitchView) {
        if (screen.value != MatchScreenState.Starting) {
            return
        }
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(pitch, emptyList(), request, benchSignal = benchSignal)
    }

    private fun tellTheSegment(segment: MotionSegment) {
        val current = screen.value
        check(current is MatchScreenState.Playing) { "a segment was shown while the match was not running" }
        val told = current.lines + segment.linesAfter()
        val request = gate.currentRequest()
        screen.value = current.copy(pitch = segment.viewAfter(), lines = told, dugoutRequest = request)
    }

    private suspend fun playBeat(beat: HighlightBeat) {
        when (beat) {
            is HighlightBeat.Show -> show(beat)
            is HighlightBeat.Possession -> showPossession(beat)
            is HighlightBeat.Wait -> waitFor(beat)
            is HighlightBeat.FieldShown -> showField(beat)
            is HighlightBeat.FieldMove -> moveField(beat)
            is HighlightBeat.FieldHidden -> hideField()
        }
    }

    private fun show(show: HighlightBeat.Show) {
        val toldSoFar = screen.value.lines
        val told = if (show.hasText()) toldSoFar + show.text() else toldSoFar
        val possession = if (show.hasText()) null else possessionNow()
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(show.view(), told, request, field, possession, benchSignal)
    }

    private fun showPossession(shown: HighlightBeat.Possession) {
        val toldSoFar = screen.value.lines
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(shown.view(), toldSoFar, request, field, shown.text(), benchSignal)
    }

    private fun possessionNow(): String? {
        val current = screen.value
        return (current as? MatchScreenState.Playing)?.possession
    }

    private suspend fun waitFor(wait: HighlightBeat.Wait) {
        val millis = wait.duration().toMillis()
        delay(millis)
    }

    private fun showField(shown: HighlightBeat.FieldShown) {
        val frame = FieldFrame(shown.scene(), 0)
        publishField(frame)
    }

    private suspend fun moveField(move: HighlightBeat.FieldMove) {
        check(field != null) { "the field moved, but it was not shown" }
        val millis = move.duration().toMillis()
        val frame = FieldFrame(move.scene(), millis)
        publishField(frame)
        delay(millis)
    }

    private fun hideField() {
        check(field != null) { "the field was hidden, but it was not shown" }
        publishField(null)
    }

    private fun publishField(frame: FieldFrame?) {
        field = frame
        val current = screen.value
        if (current is MatchScreenState.Playing) {
            screen.value = current.copy(field = frame)
        }
    }

    private fun raiseBenchSignal(label: String) {
        lastBenchSignalId += 1
        val signal = BenchSignalView(lastBenchSignalId, label)
        publishBenchSignal(signal)
    }

    private fun clearBenchSignal() = publishBenchSignal(null)

    private fun publishBenchSignal(signal: BenchSignalView?) {
        benchSignal = signal
        val current = screen.value
        when (current) {
            is MatchScreenState.Playing -> screen.value = current.copy(benchSignal = signal)
            is MatchScreenState.AtStop -> screen.value = current.copy(benchSignal = signal)
            else -> Unit
        }
    }

    private fun openDugout(dugout: DugoutState) {
        val current = screen.value
        check(current is MatchScreenState.Playing) { "the dugout opens over a field, but nothing was shown" }
        gate.dugoutOpened()
        benchSignal = null
        screen.value = MatchScreenState.InDugout(current.pitch, current.lines, dugout)
    }

    private fun changeDugout(dugout: DugoutState) {
        val current = screen.value
        check(current is MatchScreenState.InDugout) { "the dugout changed while it was not open" }
        screen.value = current.copy(dugout = dugout)
    }

    private fun tellOutcomes(outcomes: List<String>) {
        val current = screen.value
        check(current is MatchScreenState.Playing) { "the outcomes of the moves arrived with the dugout still open" }
        val told = current.lines + outcomes
        screen.value = current.copy(lines = told)
    }

    private fun stopTheMatch(stop: QuickStop) {
        val current = screen.value
        check(current is MatchScreenState.Starting || current is MatchScreenState.Playing) {
            "the match stopped while it was not running"
        }
        val told = current.lines + stop.lines
        screen.value = MatchScreenState.AtStop(stop.view, told, stop.title, benchSignal)
    }

    private fun catchUpTheChronicle(chronicle: QuickChronicle) {
        val current = screen.value
        check(current is MatchScreenState.Starting || current is MatchScreenState.Playing) {
            "the chronicle caught up while the match was not running"
        }
        val told = current.lines + chronicle.lines
        val request = gate.currentRequest()
        screen.value = (current as? MatchScreenState.Playing)?.copy(pitch = chronicle.view, lines = told)
            ?: MatchScreenState.Playing(chronicle.view, told, request, benchSignal = benchSignal)
    }

    private fun closeDugout() {
        val current = screen.value
        check(current is MatchScreenState.InDugout) { "the dugout closed while it was not open" }
        gate.dugoutClosed()
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(current.pitch, current.lines, request, field, benchSignal = benchSignal)
    }
}
