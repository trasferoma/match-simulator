package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilityAssessor;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.movement.FormationSpots;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.LineupOutcome;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.PlayerMove;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.Substitution;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class LineupChanger {

    private final SidePlans teams;
    private final AbilityAssessor assessor;
    private final FormationSpots spots;
    private final AgentEventRecorder recorder;
    private final PlayerExchange exchange;

    public LineupChanger(SidePlans teams, AbilityAssessor assessor, FormationSpots spots,
            AgentEventRecorder recorder, PlayerExchange exchange) {
        this.teams = Objects.requireNonNull(teams, "teams on the pitch must not be null");
        this.assessor = Objects.requireNonNull(assessor, "ability assessor must not be null");
        this.spots = Objects.requireNonNull(spots, "formation spots must not be null");
        this.recorder = Objects.requireNonNull(recorder, "event recorder must not be null");
        this.exchange = Objects.requireNonNull(exchange, "player exchange must not be null");
    }

    public void restyle(MatchSide side, PlayStyle style, ChangeReason reason) {
        TeamOnPitch before = teams.teamOf(side);
        TeamOnPitch restyled = before.withStyle(style);
        teams.field(side, restyled);
        EventDetail detail = EventDetail.styleChange(before.style(), style, reason);
        Participants nobody = Participants.nobody();
        recorder.recordOffTheBall(EventType.STYLE_CHANGED, side, nobody, detail);
    }

    public void substitute(PitchAgents agents, MatchSide side, Substitution substitution) {
        Player leaving = substitution.leaving();
        Player entering = substitution.entering();
        TeamOnPitch before = teams.teamOf(side);
        TeamOnPitch after = before.withSubstitution(leaving, entering, substitution.sector());
        teams.field(side, after);
        PitchAgents.Agent replaced = agents.of(side, leaving);
        PitchAgents.Agent entrant = exchange.exchange(agents, replaced, entering, substitution.sector());
        takeTheSpot(agents, entrant, after);
        Participants participants = Participants.of(leaving, side, entering, side);
        EventDetail detail = lineupChange(substitution, before, after);
        recorder.recordOffTheBall(EventType.SUBSTITUTION, side, participants, detail);
    }

    public void move(PitchAgents agents, MatchSide side, PlayerMove move) {
        TeamOnPitch before = teams.teamOf(side);
        TeamOnPitch after = before.withRole(move.player(), move.sector());
        teams.field(side, after);
        PitchAgents.Agent mover = agents.of(side, move.player());
        mover.changeSector(move.sector());
        takeTheSpot(agents, mover, after);
        Participants participants = Participants.of(move.player(), side);
        Deployment deploymentBefore = Deployment.of(before);
        Deployment deploymentAfter = Deployment.of(after);
        EventDetail detail = EventDetail.lineupChange(move.sector(), move.reason(), deploymentBefore,
                deploymentAfter);
        recorder.recordOffTheBall(EventType.PLAYER_MOVED, side, participants, detail);
    }

    public void repair(PitchAgents agents, MatchSide side, LineupOutcome outcome) {
        for (Substitution substitution : outcome.substitutions()) {
            substitute(agents, side, substitution);
        }
        for (PlayerMove move : outcome.moves()) {
            move(agents, side, move);
        }
    }

    public void replaceInjured(PitchAgents agents, PitchAgents.Agent injured, LineupOutcome outcome) {
        MatchSide side = injured.side();
        if (outcome.substitutions().isEmpty()) {
            withdraw(agents, side, injured);
        }
        repair(agents, side, outcome);
        exchange.regroup(agents);
    }

    public TeamOnPitch withdraw(PitchAgents agents, MatchSide side, PitchAgents.Agent leaving) {
        TeamOnPitch team = teams.teamOf(side);
        TeamOnPitch reduced = team.withoutPlayer(leaving.player());
        teams.field(side, reduced);
        exchange.withdraw(agents, leaving);
        spots.assign(agents, side);
        return reduced;
    }

    private void takeTheSpot(PitchAgents agents, PitchAgents.Agent newcomer, TeamOnPitch team) {
        assessor.assess(newcomer, team);
        spots.assign(agents, newcomer.side());
        exchange.regroup(agents);
    }

    private static EventDetail lineupChange(Substitution substitution, TeamOnPitch before, TeamOnPitch after) {
        Deployment deploymentBefore = Deployment.of(before);
        Deployment deploymentAfter = Deployment.of(after);
        return EventDetail.lineupChange(substitution.sector(), substitution.reason(), deploymentBefore,
                deploymentAfter);
    }
}
