package org.tasktelemetry.matchsimulator.android.match

import kotlin.jvm.internal.CallableReference
import org.junit.jupiter.api.Assertions.assertThrows
import org.tasktelemetry.matchsimulator.android.dugout.HumanControl
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.BallPosition
import org.tasktelemetry.matchsimulator.engine.event.Deployment
import org.tasktelemetry.matchsimulator.engine.event.EventDetail
import org.tasktelemetry.matchsimulator.engine.event.EventType
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.event.Participants
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase
import org.tasktelemetry.matchsimulator.engine.team.Player
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.live.MatchPreparation
import org.tasktelemetry.matchsimulator.live.PreparedMatch
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener
import org.tasktelemetry.matchsimulator.narration.field.FullMatchView
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlights
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment

class UserInjuryScript {

    private val preparation = MatchPreparation.standard()
    private lateinit var prepared: PreparedMatch

    fun prepare(
        home: Squad,
        away: Squad,
        homeSelection: SideSelection,
        awaySelection: SideSelection,
    ): PreparedMatch {
        val match = preparation.prepare(home, away, homeSelection, awaySelection)
        prepared = match
        return match
    }

    fun keepTheMatch(match: PreparedMatch, side: MatchSide, session: DugoutSession): PreparedMatch = match

    fun injuredPlayerName(side: MatchSide): String = injuredPlayerOf(side).name()

    fun highlightsControlOf(side: MatchSide): HumanControl = HumanControl(side) { _, alignChronicle ->
        val liveHighlights = receiverOf<LiveHighlights>(alignChronicle)
        val events = injuriesOfBothSides()
        liveHighlights.eventsHappened(events)
        liveHighlights.matchFinished()
        throw InjuriesDelivered()
    }

    fun fullMatchControlOf(side: MatchSide): HumanControl = HumanControl(side) { _, alignChronicle ->
        val view = receiverOf<FullMatchView>(alignChronicle)
        val events = injuriesOfBothSides()
        view.eventsHappened(events)
        view.matchFinished()
        throw InjuriesDelivered()
    }

    fun playUntilTheInjuriesAreDelivered(play: () -> Unit) {
        assertThrows(InjuriesDelivered::class.java) { play() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> receiverOf(alignChronicle: () -> Unit): T {
        val reference = alignChronicle as CallableReference
        return reference.boundReceiver as T
    }

    private fun injuriesOfBothSides(): List<MatchEvent> {
        val homeInjury = injuryOf(1, MatchSide.HOME)
        val awayInjury = injuryOf(2, MatchSide.AWAY)
        return listOf(homeInjury, awayInjury)
    }

    private fun injuryOf(order: Int, side: MatchSide): MatchEvent {
        val player = injuredPlayerOf(side)
        val seconds = order * SECONDS_BETWEEN_EVENTS
        val time = MatchTime(MatchPeriod.FIRST_HALF, seconds)
        val ball = BallPosition(side, ZoneRole.MIDFIELD)
        val participants = Participants.of(player, side)
        val detail = EventDetail.injury(InjurySeverity.LIGHT, InjuryOrigin.CHANCE, DEPLOYMENT)
        return MatchEvent(order, time, EventType.INJURY, side, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP,
            participants, SECONDS_BETWEEN_EVENTS, detail)
    }

    private fun injuredPlayerOf(side: MatchSide): Player {
        val team = if (side == MatchSide.HOME) prepared.home() else prepared.away()
        return team.starters().first { it.role() != Role.GOALKEEPER }
    }

    private class InjuriesDelivered : RuntimeException("the scripted injuries were delivered to the chronicle")

    private companion object {
        const val SECONDS_BETWEEN_EVENTS = 20
        val DEPLOYMENT = Deployment(4, 4, 2)
    }
}

class RecordedHighlights : HighlightsListener {

    val toldLines = mutableListOf<String>()

    override fun segmentNarrated(segment: NarratedSegment) {
        val lines = when (segment) {
            is NarratedSegment.Stop -> segment.lines()
            is NarratedSegment.ReplayStop -> segment.lines()
            is NarratedSegment.Frame -> emptyList()
        }
        lines.forEach { toldLines.add(it.text()) }
    }

    override fun chronicleFinished() = Unit

    override fun chroniclePaused() = Unit

    fun markedLines(): List<String> = toldLines.filter { it.startsWith(INJURY_LABEL) }

    companion object {
        const val INJURY_LABEL = "INFORTUNIO. "
    }
}

class RecordedFullMatch : FullMatchListener {

    private val shownTexts = mutableListOf<String>()

    override fun beatsReady(beats: List<HighlightBeat>) {
        val shown = beats.filterIsInstance<HighlightBeat.Show>()
        shown.forEach { shownTexts.add(it.text()) }
    }

    override fun matchFinished() = Unit

    override fun matchPaused() = Unit

    fun toldLines(): List<String> = shownTexts.filter { it.isNotEmpty() }

    fun markedLines(): List<String> = toldLines().filter { it.startsWith(RecordedHighlights.INJURY_LABEL) }
}
