package org.tasktelemetry.matchsimulator.engine.agents.intervention;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.rules.LineupChanger;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionQueue;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.PlayerMove;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.Substitution;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;

public final class InterventionHandler {

    private final InterventionQueue queue = new InterventionQueue();
    private final InterventionRules rules;
    private final SidePlans teams;
    private final AgentEventRecorder recorder;
    private final LineupChanger changer;

    public InterventionHandler(InterventionRules rules, SidePlans teams, AgentEventRecorder recorder,
            LineupChanger changer) {
        this.rules = Objects.requireNonNull(rules, "intervention rules must not be null");
        this.teams = Objects.requireNonNull(teams, "teams on the pitch must not be null");
        this.recorder = Objects.requireNonNull(recorder, "event recorder must not be null");
        this.changer = Objects.requireNonNull(changer, "lineup changer must not be null");
    }

    public InterventionResult request(PitchAgents agents, Intervention intervention, boolean isBallLive) {
        TeamOnPitch team = teams.teamOf(intervention.side());
        Optional<RefusalReason> refusal = refusalOfRequest(team, intervention);
        if (refusal.isPresent()) {
            return InterventionResult.refused(refusal.get());
        }
        if (isBallLive) {
            return queue.keep(intervention, recorder.score());
        }
        execute(agents, intervention);
        return InterventionResult.executed();
    }

    public List<PreviewVerdict> preview(List<Intervention> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }
        MatchSide side = sideOf(requests);
        TeamOnPitch projected = teams.teamOf(side);
        List<PreviewVerdict> verdicts = new ArrayList<>();
        for (Intervention request : requests) {
            Optional<RefusalReason> refusal = refusalOfRequest(projected, request);
            PreviewVerdict verdict = verdictOf(refusal);
            verdicts.add(verdict);
            if (refusal.isEmpty()) {
                projected = rules.teamAfter(projected, request);
            }
        }
        return verdicts;
    }

    public void settle(PitchAgents agents, boolean isBallLive) {
        if (!isBallLive) {
            queue.settle(recorder.score(), this::isStillAllowed, intervention -> execute(agents, intervention));
        }
    }

    private static MatchSide sideOf(List<Intervention> requests) {
        MatchSide side = requests.get(0).side();
        boolean areAllForTheSameSide = requests.stream().allMatch(request -> request.side() == side);
        if (!areAllForTheSameSide) {
            throw new IllegalArgumentException("all the requests of a preview must be for the same side");
        }
        return side;
    }

    private static PreviewVerdict verdictOf(Optional<RefusalReason> refusal) {
        if (refusal.isPresent()) {
            return PreviewVerdict.refused(refusal.get());
        }
        return PreviewVerdict.accepted();
    }

    private Optional<RefusalReason> refusalOfRequest(TeamOnPitch team, Intervention intervention) {
        Optional<RefusalReason> refusalOfTheMatch = queue.refusalOfRequest(intervention.side(), recorder.period());
        if (refusalOfTheMatch.isPresent()) {
            return refusalOfTheMatch;
        }
        return rules.refusalOf(team, intervention);
    }

    private boolean isStillAllowed(Intervention intervention) {
        if (!recorder.period().isInProgress()) {
            return false;
        }
        TeamOnPitch team = teams.teamOf(intervention.side());
        return rules.refusalOf(team, intervention).isEmpty();
    }

    private void execute(PitchAgents agents, Intervention intervention) {
        MatchSide side = intervention.side();
        switch (intervention) {
            case Intervention.StyleChange change -> changer.restyle(side, change.style(), change.reason());
            case Intervention.VoluntarySubstitution request -> {
                Substitution substitution = new Substitution(request.leaving(), request.entering(),
                        request.entering().role(), request.reason());
                changer.substitute(agents, side, substitution);
            }
            case Intervention.SectorMove request -> {
                PlayerMove move = new PlayerMove(request.player(), request.sector(), request.reason());
                changer.move(agents, side, move);
            }
            case Intervention.FormationChange request -> changeFormation(agents, request);
        }
    }

    private void changeFormation(PitchAgents agents, Intervention.FormationChange request) {
        for (Intervention.SectorShift shift : request.shifts()) {
            PlayerMove move = new PlayerMove(shift.player(), shift.sector(), request.reason());
            changer.move(agents, request.side(), move);
        }
    }
}
