package org.tasktelemetry.matchsimulator.android.dugout

import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.match.MatchStep
import org.tasktelemetry.matchsimulator.coach.MatchMoment.InterventionPreview
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig
import org.tasktelemetry.matchsimulator.coach.human.AvailableFormations
import org.tasktelemetry.matchsimulator.coach.human.FormationShiftPlanner
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet
import org.tasktelemetry.matchsimulator.coach.human.TeamSheetReader
import org.tasktelemetry.matchsimulator.dugout.DugoutDesk
import org.tasktelemetry.matchsimulator.dugout.DugoutPresenter
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.engine.team.Player
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.live.MatchPreparation

class PhoneDugoutTest {

    private val config = CoachConfig.defaults()
    private val prepared = MatchPreparation.standard().prepare(ExampleTeams.home(), ExampleTeams.away())
    private val sheet = TeamSheetReader(config).start(MatchSide.HOME, prepared.homeDecision(), prepared.away())
    private val presenter = DugoutPresenter.italian("Giorgio Parodi")
    private val pauseRequest = AtomicBoolean(true)
    private val steps = Channel<MatchStep>(Channel.UNLIMITED)
    private val commands = Channel<DugoutCommand>(Channel.UNLIMITED)
    private val alignments = AtomicInteger()
    private val dugout = PhoneDugout(pauseRequest, steps, commands, presenter) { alignments.incrementAndGet() }
    private val engineThread: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, ENGINE_THREAD) }
    private val previewThreads = CopyOnWriteArrayList<String>()

    @AfterEach
    fun stopTheEngineThread() {
        engineThread.shutdownNow()
    }

    @Test
    fun thePauseRequestIsClearedWhenTheDugoutOpensSoItDoesNotOpenAgain() {
        assertThat(dugout.isPauseRequested()).isTrue()

        val opening = openOnTheEngineThread(acceptingEverything())
        nextStepAs<MatchStep.DugoutOpened>()

        assertThat(dugout.isPauseRequested()).isFalse()
        commands.trySend(DugoutCommand.Resume)
        opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    @Test
    fun preparingForThePauseAlignsTheChronicle() {
        dugout.prepareForPause()

        assertThat(alignments.get()).isEqualTo(1)
    }

    @Test
    fun theOpeningStepCarriesTheViewOfASharedDeskWithoutMovesOrReply() {
        val opening = openOnTheEngineThread(acceptingEverything())

        val opened = nextStepAs<MatchStep.DugoutOpened>()

        val expectedView = deskOn(acceptingEverything()).view()
        assertThat(opened.dugout.view).isEqualTo(expectedView)
        assertThat(opened.dugout.proposal).isNull()
        assertThat(opened.dugout.lastReply).isNull()
        commands.trySend(DugoutCommand.Resume)
        opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    @Test
    fun eachCommandGivesTheSameMoveTextAndViewAsTheSharedDesk() {
        val twin = deskOn(acceptingEverything())
        val leaving = numberOfAStarter(Role.DEFENDER)
        val entering = numberOfABenchPlayer(Role.DEFENDER)
        val target = twin.view().formationChoices.first().formation
        val opening = openOnTheEngineThread(acceptingEverything())
        nextStepAs<MatchStep.DugoutOpened>()

        commands.trySend(DugoutCommand.Substitute(leaving, entering))
        val afterSubstitution = nextStepAs<MatchStep.DugoutChanged>()
        val substitutionReply = twin.substitute(leaving, entering)

        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.ATTACKING))
        val afterStyle = nextStepAs<MatchStep.DugoutChanged>()
        val styleReply = twin.changeStyle(PlayStyle.ATTACKING)

        commands.trySend(DugoutCommand.ProposeFormation(target))
        val afterProposal = nextStepAs<MatchStep.DugoutChanged>()
        val twinProposal = twin.proposeFormation(target)

        commands.trySend(DugoutCommand.ConfirmProposal)
        val afterConfirmation = nextStepAs<MatchStep.DugoutChanged>()
        val confirmationReply = twin.confirm(twinProposal)
        val twinViewAfterConfirmation = twin.view()

        commands.trySend(DugoutCommand.Undo)
        val afterUndo = nextStepAs<MatchStep.DugoutChanged>()
        val undoReply = twin.undo()

        assertThat(afterSubstitution.dugout.lastReply).isEqualTo(substitutionReply)
        assertThat(afterStyle.dugout.lastReply).isEqualTo(styleReply)
        assertThat(afterProposal.dugout.proposal).isEqualTo(twinProposal)
        assertThat(afterProposal.dugout.lastReply).isEqualTo(styleReply)
        assertThat(afterConfirmation.dugout.proposal).isNull()
        assertThat(afterConfirmation.dugout.lastReply).isEqualTo(confirmationReply)
        assertThat(afterConfirmation.dugout.view).isEqualTo(twinViewAfterConfirmation)
        assertThat(afterUndo.dugout.lastReply).isEqualTo(undoReply)
        assertThat(afterUndo.dugout.view).isEqualTo(twin.view())
        commands.trySend(DugoutCommand.Resume)
        assertThat(opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEmpty()
    }

    @Test
    fun droppingTheProposalRemovesItWithoutSendingItAndKeepsTheLastReply() {
        val target = deskOn(acceptingEverything()).view().formationChoices.first().formation
        val opening = openOnTheEngineThread(acceptingEverything())
        nextStepAs<MatchStep.DugoutOpened>()
        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.ATTACKING))
        val afterStyle = nextStepAs<MatchStep.DugoutChanged>()
        commands.trySend(DugoutCommand.ProposeFormation(target))
        nextStepAs<MatchStep.DugoutChanged>()

        commands.trySend(DugoutCommand.DropProposal)
        val afterDrop = nextStepAs<MatchStep.DugoutChanged>()

        assertThat(afterDrop.dugout.proposal).isNull()
        assertThat(afterDrop.dugout.lastReply).isEqualTo(afterStyle.dugout.lastReply)
        commands.trySend(DugoutCommand.Resume)
        assertThat(opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).hasSize(1)
    }

    @Test
    fun aMoveRefusedByThePreviewShowsItsReasonAndDoesNotEnterTheAcceptedMoves() {
        val goalkeeper = numberOfAStarter(Role.GOALKEEPER)
        val midfielder = numberOfABenchPlayer(Role.MIDFIELDER)
        val refusingGoalkeeperOut = refusingSubstitutionsOf(goalkeeper)
        val twin = deskOn(refusingGoalkeeperOut)
        val opening = openOnTheEngineThread(refusingGoalkeeperOut)
        nextStepAs<MatchStep.DugoutOpened>()

        commands.trySend(DugoutCommand.Substitute(goalkeeper, midfielder))
        val refused = nextStepAs<MatchStep.DugoutChanged>()

        val expectedReply = twin.substitute(goalkeeper, midfielder)
        assertThat(refused.dugout.lastReply).isEqualTo(expectedReply)
        assertThat(refused.dugout.lastReply!!.accepted).isFalse()
        assertThat(refused.dugout.lastReply.text).contains("in porta non ci sarebbe esattamente un portiere")
        commands.trySend(DugoutCommand.Resume)
        assertThat(opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEmpty()
    }

    @Test
    fun anInvalidCommandIsIgnoredWithoutANewStep() {
        val opening = openOnTheEngineThread(acceptingEverything())
        nextStepAs<MatchStep.DugoutOpened>()

        commands.trySend(DugoutCommand.Substitute(0, OUTSIDE_THE_ROSTER))
        commands.trySend(DugoutCommand.ConfirmProposal)
        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.ATTACKING))

        val next = nextStepAs<MatchStep.DugoutChanged>()
        assertThat(next.dugout.lastReply!!.text).contains("gioco")
        commands.trySend(DugoutCommand.Resume)
        assertThat(opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)).hasSize(1)
    }

    @Test
    fun resumeDeliversTheAcceptedMovesInTheOrderTheCommandsArrivedAndClosesTheDugoutAfterThem() {
        val leaving = numberOfAStarter(Role.DEFENDER)
        val entering = numberOfABenchPlayer(Role.DEFENDER)
        val opening = openOnTheEngineThread(acceptingEverything())
        nextStepAs<MatchStep.DugoutOpened>()

        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.ATTACKING))
        commands.trySend(DugoutCommand.Substitute(leaving, entering))
        commands.trySend(DugoutCommand.Resume)

        val accepted = opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        assertThat(accepted).hasSize(2)
        assertThat(accepted[0]).isInstanceOf(Intervention.StyleChange::class.java)
        assertThat(accepted[1]).isInstanceOf(Intervention.VoluntarySubstitution::class.java)
        nextStepAs<MatchStep.DugoutChanged>()
        nextStepAs<MatchStep.DugoutChanged>()
        assertThat(nextStep()).isEqualTo(MatchStep.DugoutClosed)
    }

    @Test
    fun thePreviewOfThePlannedMovesIsOnlyUsedByTheThreadThatOpenedTheDugout() {
        val recordingPreview = acceptingEverything().recordingThreadsIn(previewThreads)
        val opening = openOnTheEngineThread(recordingPreview)
        nextStepAs<MatchStep.DugoutOpened>()

        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.ATTACKING))
        nextStepAs<MatchStep.DugoutChanged>()
        commands.trySend(DugoutCommand.Resume)
        opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)

        assertThat(previewThreads).isNotEmpty()
        assertThat(previewThreads).containsOnly(ENGINE_THREAD)
    }

    @Test
    fun cancellingTheCommandChannelWhileTheDugoutIsOpenStopsTheOpeningWithTheCancellationException() {
        val opening = openOnTheEngineThread(acceptingEverything())
        nextStepAs<MatchStep.DugoutOpened>()

        commands.cancel()

        assertThatThrownBy { opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
            .isInstanceOf(ExecutionException::class.java)
            .hasCauseInstanceOf(CancellationException::class.java)
    }

    @Test
    fun commandsLeftAfterAResumeAreDiscardedByTheNextOpening() {
        commands.trySend(DugoutCommand.Resume)
        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.ATTACKING))
        val opening = openOnTheEngineThread(acceptingEverything())

        val opened = nextStepAs<MatchStep.DugoutOpened>()
        commands.trySend(DugoutCommand.ChangeStyle(PlayStyle.DEFENSIVE))
        val afterNewCommand = nextStepAs<MatchStep.DugoutChanged>()
        commands.trySend(DugoutCommand.Resume)

        val accepted = opening.get(SAFETY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        assertThat(opened.dugout.view.plannedMoves).hasSize(1)
        assertThat(afterNewCommand.dugout.view.plannedMoves).hasSize(3)
        assertThat(accepted).containsExactly(defensiveStyleOf(sheet))
    }

    @Test
    fun theOutcomesOfTheMovesAreSentAsLinesAndNothingIsSentWithoutMoves() {
        val move = Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING, ChangeReason.MANAGER_DECISION)

        dugout.showOutcomes(emptyList(), emptyList())
        dugout.showOutcomes(listOf(move), listOf(InterventionResult.executed()))

        val outcomes = nextStepAs<MatchStep.Outcomes>()
        assertThat(outcomes.lines).hasSize(1)
        assertThat(outcomes.lines[0]).startsWith("Eseguito: ")
        assertThat(steps.tryReceive().isSuccess).isFalse()
    }

    private fun defensiveStyleOf(sheet: TeamSheet): Intervention {
        val moves = movesOn(acceptingEverything(), sheet)
        return moves.styleChange(PlayStyle.DEFENSIVE)
    }

    private fun openOnTheEngineThread(preview: InterventionPreview): Future<List<Intervention>> {
        val moves = movesOn(preview, sheet)
        return engineThread.submit<List<Intervention>> { dugout.open(sheet, moves) }
    }

    private fun deskOn(preview: InterventionPreview): DugoutDesk {
        val moves = movesOn(preview, sheet)
        return presenter.deskFor(sheet, moves)
    }

    private fun movesOn(preview: InterventionPreview, onSheet: TeamSheet): PlannedMoves {
        val formations = AvailableFormations(config.formations())
        val planner = FormationShiftPlanner()
        return PlannedMoves(onSheet, preview, formations, planner)
    }

    private fun acceptingEverything() = InterventionPreview { requests -> requests.map { PreviewVerdict.accepted() } }

    private fun refusingSubstitutionsOf(number: Int): InterventionPreview {
        val goalkeeper = sheet.playerNumbered(number).get().player()
        return InterventionPreview { requests ->
            requests.map { request -> verdictFor(request, goalkeeper) }
        }
    }

    private fun verdictFor(request: Intervention, goalkeeper: Player): PreviewVerdict {
        val takesTheGoalkeeperOut = request is Intervention.VoluntarySubstitution && request.leaving() == goalkeeper
        return if (takesTheGoalkeeperOut) {
            PreviewVerdict.refused(RefusalReason.GOALKEEPER_NOT_COVERED)
        } else {
            PreviewVerdict.accepted()
        }
    }

    private fun InterventionPreview.recordingThreadsIn(threads: MutableList<String>) =
        InterventionPreview { requests ->
            threads.add(Thread.currentThread().name)
            preview(requests)
        }

    private fun numberOfAStarter(role: Role): Int =
        sheet.players().first { it.isOnPitch && it.player().role() == role }.number()

    private fun numberOfABenchPlayer(role: Role): Int =
        sheet.players().first { it.isAvailableOnBench && it.player().role() == role }.number()

    private inline fun <reified T : MatchStep> nextStepAs(): T {
        val step = nextStep()
        assertThat(step).isInstanceOf(T::class.java)
        return step as T
    }

    private fun nextStep(): MatchStep = runBlocking {
        withTimeout(TimeUnit.SECONDS.toMillis(SAFETY_TIMEOUT_SECONDS)) { steps.receive() }
    }

    private companion object {
        const val ENGINE_THREAD = "test-engine-thread"
        const val SAFETY_TIMEOUT_SECONDS = 60L
        const val OUTSIDE_THE_ROSTER = 99
    }
}
