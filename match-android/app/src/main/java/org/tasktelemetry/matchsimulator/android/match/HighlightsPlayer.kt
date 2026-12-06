package org.tasktelemetry.matchsimulator.android.match

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.tasktelemetry.matchsimulator.android.dugout.DugoutGate
import org.tasktelemetry.matchsimulator.android.dugout.DugoutState
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat

class HighlightsPlayer(private val gate: DugoutGate = DugoutGate()) {

    private val screen = MutableStateFlow<MatchScreenState>(MatchScreenState.Starting)

    private var field: FieldFrame? = null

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

    fun showResult(result: MatchResult) {
        val current = screen.value
        check(current is MatchScreenState.Playing) { "the result needs a field to be shown on, but nothing was shown" }
        screen.value = MatchScreenState.Finished(current.pitch, current.lines, result)
    }

    fun fail(failure: MatchFailure) {
        screen.value = MatchScreenState.Failed(failure)
    }

    private suspend fun playStep(step: MatchStep) {
        when (step) {
            is MatchStep.Beat -> playBeat(step.beat)
            is MatchStep.DugoutOpened -> openDugout(step.dugout)
            is MatchStep.DugoutChanged -> changeDugout(step.dugout)
            is MatchStep.Outcomes -> tellOutcomes(step.lines)
            MatchStep.DugoutClosed -> closeDugout()
        }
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
        screen.value = MatchScreenState.Playing(show.view(), told, request, field, possession)
    }

    private fun showPossession(shown: HighlightBeat.Possession) {
        val toldSoFar = screen.value.lines
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(shown.view(), toldSoFar, request, field, shown.text())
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

    private fun openDugout(dugout: DugoutState) {
        val current = screen.value
        check(current is MatchScreenState.Playing) { "the dugout opens over a field, but nothing was shown" }
        gate.dugoutOpened()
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

    private fun closeDugout() {
        val current = screen.value
        check(current is MatchScreenState.InDugout) { "the dugout closed while it was not open" }
        gate.dugoutClosed()
        val request = gate.currentRequest()
        screen.value = MatchScreenState.Playing(current.pitch, current.lines, request, field)
    }
}
