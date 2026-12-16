package org.tasktelemetry.matchsimulator.android.dugout

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.runBlocking
import org.tasktelemetry.matchsimulator.android.match.MatchStep
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet
import org.tasktelemetry.matchsimulator.dugout.DugoutDesk
import org.tasktelemetry.matchsimulator.dugout.DugoutPresenter
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult

class PhoneDugout(
    private val pauseRequest: AtomicBoolean,
    private val steps: SendChannel<MatchStep>,
    private val commands: ReceiveChannel<DugoutCommand>,
    private val presenter: DugoutPresenter,
    private val alignChronicle: () -> Unit,
) : DugoutSession {

    override fun isPauseRequested(): Boolean = pauseRequest.get()

    override fun opensAtHalfTime(): Boolean = true

    override fun prepareForPause() = alignChronicle()

    override fun open(sheet: TeamSheet, plannedMoves: PlannedMoves): List<Intervention> {
        clearPauseRequest()
        discardLeftoverCommands()
        val desk = createDesk(sheet, plannedMoves)
        val opening = describeOpening(desk)
        announceOpening(opening)
        serveCommandsUntilResume(desk, opening)
        announceClosing()
        return acceptedMoves(desk)
    }

    override fun showOutcomes(moves: List<Intervention>, results: List<InterventionResult>) {
        val lines = describeOutcomes(moves, results)
        announceOutcomes(lines)
    }

    private fun clearPauseRequest() = pauseRequest.set(false)

    private fun discardLeftoverCommands() {
        do {
            val leftover = commands.tryReceive()
        } while (leftover.isSuccess)
    }

    private fun createDesk(sheet: TeamSheet, plannedMoves: PlannedMoves): DugoutDesk =
        presenter.deskFor(sheet, plannedMoves)

    private fun describeOpening(desk: DugoutDesk): DugoutState {
        val view = desk.view()
        return DugoutState(view, null, null)
    }

    private fun describeOutcomes(moves: List<Intervention>, results: List<InterventionResult>): List<String> =
        presenter.outcomeLines(moves, results)

    private fun acceptedMoves(desk: DugoutDesk): List<Intervention> = desk.accepted()

    private fun serveCommandsUntilResume(desk: DugoutDesk, opening: DugoutState) {
        var state = opening
        var command = receiveCommand()
        while (command is DugoutCommand.OnDesk) {
            state = serve(command, desk, state)
            command = receiveCommand()
        }
    }

    private fun serve(command: DugoutCommand.OnDesk, desk: DugoutDesk, state: DugoutState): DugoutState {
        val changed = applyOrIgnore(command, desk, state) ?: return state
        announceChange(changed)
        return changed
    }

    private fun applyOrIgnore(command: DugoutCommand.OnDesk, desk: DugoutDesk, state: DugoutState): DugoutState? =
        try {
            command.applyTo(desk, state)
        } catch (notApplicable: IllegalArgumentException) {
            null
        }

    private fun receiveCommand(): DugoutCommand = runBlocking { commands.receive() }

    private fun announceOpening(opening: DugoutState) {
        val step = MatchStep.DugoutOpened(opening)
        send(step)
    }

    private fun announceChange(changed: DugoutState) {
        val step = MatchStep.DugoutChanged(changed)
        send(step)
    }

    private fun announceClosing() = send(MatchStep.DugoutClosed)

    private fun announceOutcomes(lines: List<String>) {
        if (lines.isEmpty()) {
            return
        }
        val step = MatchStep.Outcomes(lines)
        send(step)
    }

    private fun send(step: MatchStep) {
        steps.trySendBlocking(step).getOrThrow()
    }
}
