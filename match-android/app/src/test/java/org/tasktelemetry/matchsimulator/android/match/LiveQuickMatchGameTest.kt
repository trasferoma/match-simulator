package org.tasktelemetry.matchsimulator.android.match

import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.BooleanSupplier
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.android.selection.MatchSelections
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet
import org.tasktelemetry.matchsimulator.engine.MatchFormat
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader
import org.tasktelemetry.matchsimulator.narration.quick.QuickChronicle
import org.tasktelemetry.matchsimulator.narration.quick.QuickDecision
import org.tasktelemetry.matchsimulator.narration.quick.QuickStop
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopListener
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopReason
import org.tasktelemetry.matchsimulator.summary.MatchSummary

private typealias OpeningScript = (stopIndex: Int, stop: QuickStop) -> Boolean

private val neverOpening: OpeningScript = { _, _ -> false }

private val openingAtHalfTime: OpeningScript = { _, stop -> stop.reason() == QuickStopReason.HALF_TIME }

@Timeout(300)
class LiveQuickMatchGameTest {

    private val home = ExampleTeams.home()
    private val away = ExampleTeams.away()
    private val config = HighlightsConfigReader().readDefault()

    @Test
    fun withTheDugoutChosenAtHalfTimeItOpensOnceRightAfterThatStopAndTheOtherStopsAreAnsweredWithContinue() {
        val continuing = play(SEED, MatchFormat.REGULAR, neverOpening)

        val opening = play(SEED, MatchFormat.REGULAR, openingAtHalfTime)

        val openingIndex = opening.log.indexOf(OPENED)
        assertThat(opening.opens).isEqualTo(1)
        assertThat(opening.log[openingIndex - 1]).isEqualTo(stoppedEntryOf(QuickStopReason.HALF_TIME))
        assertThat(opening.log.subList(0, openingIndex)).doesNotContain(CHRONICLE)
        assertThat(opening.stops).hasSameSizeAs(continuing.stops)
        assertThat(opening.summary).isEqualTo(continuing.summary)
        assertThat(opening.log).last().isEqualTo(FINISHED)
    }

    @Test
    fun withTheBallLiveTheDugoutWaitsWithoutNewStopsAndTheChronicleArrivesBeforeItOpens() {
        val scenario = findADismissalWithAPenaltyThatIsScored()

        val run = play(scenario.seed, MatchFormat.REGULAR) { index, _ -> index == scenario.dismissalStop }

        val dismissalEntry = stopEntryIndexesOf(run.log)[scenario.dismissalStop]
        val penaltyGoal = scenario.continuing.stops[scenario.dismissalStop + 1]
        assertThat(run.opens).isEqualTo(1)
        assertThat(run.log.subList(dismissalEntry + 1, dismissalEntry + 3)).containsExactly(CHRONICLE, OPENED)
        assertThat(run.chronicles.single().view().score()).isEqualTo(penaltyGoal.view().score())
        assertThat(run.stops).hasSize(scenario.continuing.stops.size - 1)
        assertThat(run.log).last().isEqualTo(FINISHED)
    }

    @Test
    fun continuingAtEveryStopGivesTheSummaryOfTheFullMatchPlayedWithoutInterventionsAndNeverOpensTheDugout() {
        val quick = play(SEED, MatchFormat.REGULAR, neverOpening)

        val full = playFullMatchWithoutInterventions(SEED)

        assertThat(quick.stops).isNotEmpty()
        assertThat(quick.opens).isZero()
        assertThat(quick.summary).isEqualTo(full)
    }

    @Test
    fun aKnockoutMatchDecidedByTheShootoutStopsInTheExtraTimeAsInTheRegularTimeAndNotOnThePenalties() {
        val run = playAKnockoutDecidedByTheShootoutAfterAStopInTheExtraTime()

        val periods = run.stops.map { stop -> stop.view().time().period() }
        assertThat(run.summary.knockoutResult().orElseThrow().hasShootout()).isTrue()
        assertThat(periods).anyMatch { period -> period.isExtraTime() }
        assertThat(periods).doesNotContain(MatchPeriod.SHOOTOUT)
        assertThat(run.finishedCount).isEqualTo(1)
        assertThat(run.log).last().isEqualTo(FINISHED)
    }

    private fun findADismissalWithAPenaltyThatIsScored(): Scenario {
        val seeds = (FIRST_SEED until FIRST_SEED + SEEDS_TO_TRY).asSequence()
        val scenario = seeds
            .flatMap { seed -> dismissalsFollowedByAGoalIn(seed) }
            .firstOrNull { candidate -> silencesTheGoalWhileTheBallIsLive(candidate) }
        return scenario ?: throw AssertionError(NO_DISMISSAL_WITH_A_PENALTY)
    }

    private fun dismissalsFollowedByAGoalIn(seed: Long): Sequence<Scenario> {
        val continuing = play(seed, MatchFormat.REGULAR, neverOpening)
        val reasons = continuing.stops.map { stop -> stop.reason() }
        return reasons.indices.asSequence()
            .filter { index -> isADismissalFollowedByAGoal(reasons, index) }
            .map { index -> Scenario(seed, index, continuing) }
    }

    private fun isADismissalFollowedByAGoal(reasons: List<QuickStopReason>, index: Int): Boolean {
        val isADismissal = reasons[index] == QuickStopReason.SENT_OFF
        val goalFollows = reasons.getOrNull(index + 1) == QuickStopReason.GOAL
        return isADismissal && goalFollows
    }

    private fun silencesTheGoalWhileTheBallIsLive(candidate: Scenario): Boolean {
        val run = play(candidate.seed, MatchFormat.REGULAR) { index, _ -> index == candidate.dismissalStop }
        val oneStopLess = run.stops.size == candidate.continuing.stops.size - 1
        val oneChronicle = run.chronicles.size == 1
        return oneStopLess && oneChronicle
    }

    private fun playAKnockoutDecidedByTheShootoutAfterAStopInTheExtraTime(): Run {
        val seeds = (FIRST_SEED until FIRST_SEED + SEEDS_TO_TRY).asSequence()
        val run = seeds
            .map { seed -> play(seed, MatchFormat.KNOCKOUT, neverOpening) }
            .firstOrNull { candidate -> goesToTheShootoutAfterAStopInTheExtraTime(candidate) }
        return run ?: throw AssertionError(NO_SHOOTOUT_AFTER_A_STOP_IN_THE_EXTRA_TIME)
    }

    private fun goesToTheShootoutAfterAStopInTheExtraTime(run: Run): Boolean {
        val hasShootout = run.summary.knockoutResult().orElseThrow().hasShootout()
        val stopsInTheExtraTime = run.stops.any { stop -> stop.view().time().period().isExtraTime() }
        return hasShootout && stopsInTheExtraTime
    }

    private fun play(seed: Long, format: MatchFormat, opensTheDugout: OpeningScript): Run {
        val log = mutableListOf<String>()
        val pauseRequest = AtomicBoolean(false)
        val session = ScriptedSession(pauseRequest, log)
        val listener = ScriptedStops(pauseRequest, log, opensTheDugout)
        val control = HumanControl(USER_SIDE) { _, alignChronicle -> session.alignWith(alignChronicle) }
        val dugoutPending = BooleanSupplier { pauseRequest.get() }
        val game = LiveQuickMatchGame.standard(format)
        val summary = game.play(home, away, seed, MatchSelections.free(), listener, control, dugoutPending)
        return Run(summary, listener, session, log)
    }

    private fun playFullMatchWithoutInterventions(seed: Long): MatchSummary {
        val game = LiveFullMatchGame.standard(config, MatchFormat.REGULAR)
        val control = HumanControl(USER_SIDE) { _, _ -> IdleSession() }
        return game.play(home, away, seed, MatchSelections.free(), SilentFullMatch(), control)
    }

    private fun stoppedEntryOf(reason: QuickStopReason): String = "$STOPPED $reason"

    private fun stopEntryIndexesOf(log: List<String>): List<Int> =
        log.indices.filter { index -> log[index].startsWith(STOPPED) }

    private class Scenario(val seed: Long, val dismissalStop: Int, val continuing: Run)

    private class Run(
        val summary: MatchSummary,
        listener: ScriptedStops,
        session: ScriptedSession,
        val log: List<String>,
    ) {

        val stops: List<QuickStop> = listener.stops
        val chronicles: List<QuickChronicle> = listener.chronicles
        val finishedCount: Int = listener.finishedCount
        val opens: Int = session.opens
    }

    private class ScriptedStops(
        private val pauseRequest: AtomicBoolean,
        private val log: MutableList<String>,
        private val opensTheDugout: OpeningScript,
    ) : QuickStopListener {

        val stops = mutableListOf<QuickStop>()
        val chronicles = mutableListOf<QuickChronicle>()
        var finishedCount = 0

        override fun stopped(stop: QuickStop): QuickDecision {
            val index = stops.size
            stops.add(stop)
            log.add("$STOPPED ${stop.reason()}")
            if (!opensTheDugout(index, stop)) {
                return QuickDecision.CONTINUE
            }
            pauseRequest.set(true)
            return QuickDecision.OPEN_DUGOUT
        }

        override fun chronicleCaughtUp(chronicle: QuickChronicle) {
            chronicles.add(chronicle)
            log.add(CHRONICLE)
        }

        override fun matchFinished() {
            finishedCount += 1
            log.add(FINISHED)
        }
    }

    private class ScriptedSession(private val pauseRequest: AtomicBoolean, private val log: MutableList<String>) :
        DugoutSession {

        var opens = 0
        private var catchUp: () -> Unit = {}

        fun alignWith(alignment: () -> Unit): ScriptedSession {
            catchUp = alignment
            return this
        }

        override fun isPauseRequested(): Boolean = pauseRequest.get()

        override fun prepareForPause() = catchUp()

        override fun open(sheet: TeamSheet, plannedMoves: PlannedMoves): List<Intervention> {
            opens += 1
            pauseRequest.set(false)
            log.add(OPENED)
            return plannedMoves.accepted()
        }

        override fun showOutcomes(moves: List<Intervention>, results: List<InterventionResult>) = Unit
    }

    private class IdleSession : DugoutSession {

        override fun isPauseRequested(): Boolean = false

        override fun prepareForPause() = Unit

        override fun open(sheet: TeamSheet, plannedMoves: PlannedMoves): List<Intervention> =
            error("the dugout is never requested in this match")

        override fun showOutcomes(moves: List<Intervention>, results: List<InterventionResult>) = Unit
    }

    private class SilentFullMatch : FullMatchListener {

        override fun beatsReady(beats: List<HighlightBeat>) = Unit

        override fun matchFinished() = Unit

        override fun matchPaused() = Unit
    }

    private companion object {
        val USER_SIDE = MatchSide.HOME
        const val SEED = 42L
        const val FIRST_SEED = 1L
        const val SEEDS_TO_TRY = 4000L
        const val STOPPED = "stopped"
        const val CHRONICLE = "chronicle"
        const val FINISHED = "finished"
        const val OPENED = "opened"
        const val NO_DISMISSAL_WITH_A_PENALTY = "no match with a dismissal followed by a scored penalty in the seeds"
        const val NO_SHOOTOUT_AFTER_A_STOP_IN_THE_EXTRA_TIME =
            "no knockout match with a stop in the extra time and a shootout in the seeds"
    }
}
