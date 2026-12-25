package org.tasktelemetry.matchsimulator.android.timing

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.PlayableMatch
import org.tasktelemetry.matchsimulator.engine.SimulationEngine
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent
import org.tasktelemetry.matchsimulator.engine.event.MatchFingerprint
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle
import org.tasktelemetry.matchsimulator.live.LiveMatch
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.live.SilentObserver
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator

class EngineTiming(
    val singleMatchNanos: Long,
    val inRowNanos: Long,
    val parallelNanos: Long,
    val eventsRead: Long,
)

class EngineTimer(val matches: Int, val threads: Int, private val warmUpMatches: Int) {

    fun measure(playMatch: (Long) -> Int): EngineTiming {
        val warmUpEvents = playInRow(warmUpMatches, playMatch)
        val single = timed { playInRow(1, playMatch) }
        val inRow = timed { playInRow(matches, playMatch) }
        val parallel = timeInParallel(playMatch)
        val eventsRead = warmUpEvents + single.value + inRow.value + parallel.value
        return EngineTiming(single.nanos, inRow.nanos, parallel.nanos, eventsRead)
    }

    private fun playInRow(count: Int, playMatch: (Long) -> Int): Long {
        val seeds = seedsUpTo(count)
        return seeds.sumOf { playMatch(it).toLong() }
    }

    private fun timeInParallel(playMatch: (Long) -> Int): Timed<Long> {
        val seeds = seedsUpTo(matches)
        val tasks = seeds.map { seed -> Callable { playMatch(seed) } }
        val pool = Executors.newFixedThreadPool(threads)
        try {
            return timed {
                val results = pool.invokeAll(tasks)
                results.sumOf { it.get().toLong() }
            }
        } finally {
            pool.shutdown()
        }
    }

    private fun seedsUpTo(count: Int): LongRange = 1L..count
}

class MatchRunner(private val home: Squad, private val away: Squad) {

    private val preparedForDirectMatches = prepare()

    fun playEngineOnly(engine: SimulationEngine, seed: Long): Int {
        val events = eventsOfDirectMatch(engine, seed)
        return events.size
    }

    fun playComplete(engine: SimulationEngine, seed: Long): Int {
        val prepared = prepare()
        val liveMatch = LiveMatch(engine)
        val observer = SilentObserver()
        val events = liveMatch.play(prepared, seed, observer)
        val calculator = MatchSummaryCalculator.withAnalysis()
        val summary = calculator.summarize(events, prepared.home(), prepared.away())
        val goals = summary.goals()
        return events.size + goals.size
    }

    fun fingerprintOf(engine: SimulationEngine, seed: Long): String {
        val events = eventsOfDirectMatch(engine, seed)
        val fingerprint = MatchFingerprint.of(events)
        return fingerprint.value()
    }

    fun acceptsInterventions(engine: SimulationEngine): Boolean {
        val match = startMatch(engine, PROBE_SEED)
        match.step()
        val request = Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING, ChangeReason.MANAGER_DECISION)
        val requests = listOf<Intervention>(request)
        val verdicts = match.previewInterventions(requests)
        val verdict = verdicts.single()
        return !isRefusedAsNotInPlay(verdict)
    }

    private fun isRefusedAsNotInPlay(verdict: PreviewVerdict): Boolean =
        verdict is PreviewVerdict.Refused && verdict.reason() == RefusalReason.MATCH_NOT_IN_PLAY

    private fun eventsOfDirectMatch(engine: SimulationEngine, seed: Long): List<MatchEvent> {
        val match = startMatch(engine, seed)
        while (!match.isFinished) {
            match.step()
        }
        return match.events()
    }

    private fun startMatch(engine: SimulationEngine, seed: Long): PlayableMatch =
        engine.start(preparedForDirectMatches.home(), preparedForDirectMatches.away(), seed)

    private fun prepare(): PreparedMatch {
        val preparation = MatchPreparation.standard()
        return preparation.prepare(home, away)
    }

    private companion object {
        const val PROBE_SEED = 1L
    }
}

private class Timed<T>(val value: T, val nanos: Long)

private fun <T> timed(action: () -> T): Timed<T> {
    val start = System.nanoTime()
    val value = action()
    val nanos = System.nanoTime() - start
    return Timed(value, nanos)
}
