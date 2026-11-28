package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.coach.MatchMoment.InterventionPreview
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig
import org.tasktelemetry.matchsimulator.coach.human.AvailableFormations
import org.tasktelemetry.matchsimulator.coach.human.FormationShiftPlanner
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet
import org.tasktelemetry.matchsimulator.coach.human.TeamSheetReader
import org.tasktelemetry.matchsimulator.engine.MatchSide
import org.tasktelemetry.matchsimulator.engine.event.BallPosition
import org.tasktelemetry.matchsimulator.engine.event.EventDetail
import org.tasktelemetry.matchsimulator.engine.event.EventType
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent
import org.tasktelemetry.matchsimulator.engine.event.MatchTime
import org.tasktelemetry.matchsimulator.engine.event.Participants
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase
import org.tasktelemetry.matchsimulator.live.MatchPreparation

object ScriptedDugout {

    const val ENGINE_MINUTE_SECONDS_INTO_SECOND_HALF = 18 * MatchPeriod.SECONDS_PER_MINUTE

    private val config = CoachConfig.defaults()

    fun sheetAtTheEngineMinute(): TeamSheet {
        val prepared = MatchPreparation.standard().prepare(ExampleTeams.home(), ExampleTeams.away())
        val reader = TeamSheetReader(config)
        val atKickOff = reader.start(MatchSide.HOME, prepared.homeDecision(), prepared.away())
        val time = MatchTime(MatchPeriod.SECOND_HALF, ENGINE_MINUTE_SECONDS_INTO_SECOND_HALF)
        val ball = BallPosition(MatchSide.HOME, ZoneRole.MIDFIELD)
        val event = MatchEvent(1, time, EventType.KICK_OFF, MatchSide.HOME, ZoneRole.MIDFIELD, ball,
            PlayPhase.BUILD_UP, Participants.nobody(), 0, EventDetail.none())
        return reader.advance(atKickOff, listOf(event))
    }

    fun plannedMovesAcceptingEverything(sheet: TeamSheet): PlannedMoves {
        val formations = AvailableFormations(config.formations())
        val planner = FormationShiftPlanner()
        val preview = InterventionPreview { requests -> requests.map { PreviewVerdict.accepted() } }
        return PlannedMoves(sheet, preview, formations, planner)
    }
}
