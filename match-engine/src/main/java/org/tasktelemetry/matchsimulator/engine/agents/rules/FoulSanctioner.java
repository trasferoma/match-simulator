package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.DismissalResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.LineupOutcome;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.MinimumPlayersRule;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;

public final class FoulSanctioner {

    public record Dismissals(DismissalResolver resolver, MinimumPlayersRule minimumPlayers) {

        public Dismissals {
            Objects.requireNonNull(resolver, "dismissal resolver must not be null");
            Objects.requireNonNull(minimumPlayers, "minimum players rule must not be null");
        }
    }

    private final FoulJudge judge;
    private final SidePlans teams;
    private final AgentEventRecorder recorder;
    private final RestartRunner restarts;
    private final LineupChanger changer;
    private final Dismissals dismissals;

    public FoulSanctioner(FoulJudge judge, SidePlans teams, AgentEventRecorder recorder, RestartRunner restarts,
            LineupChanger changer, Dismissals dismissals) {
        this.judge = Objects.requireNonNull(judge, "foul judge must not be null");
        this.teams = Objects.requireNonNull(teams, "teams on the pitch must not be null");
        this.recorder = Objects.requireNonNull(recorder, "event recorder must not be null");
        this.restarts = Objects.requireNonNull(restarts, "restart runner must not be null");
        this.changer = Objects.requireNonNull(changer, "lineup changer must not be null");
        this.dismissals = Objects.requireNonNull(dismissals, "dismissal rules must not be null");
    }

    public Optional<FoulSeverity> penalise(PitchAgents agents, PitchAgents.Agent offender, PitchAgents.Agent victim,
            TakeOnResolver.Result challenge) {
        if (!judge.isFoul(offender, victim, challenge)) {
            return Optional.empty();
        }
        FoulSeverity severity = sanction(agents, offender, victim);
        return Optional.of(severity);
    }

    private FoulSeverity sanction(PitchAgents agents, PitchAgents.Agent offender, PitchAgents.Agent victim) {
        AgentEventRecorder.Origin foulOrigin = recorder.originOf(victim.side());
        AgentEventRecorder.Origin cardOrigin = originOfTheCard(offender, foulOrigin);
        OutOfPlayRule.Restart restart = judge.restartFor(offender, victim);
        FoulSeverity severity = judge.drawSeverity();
        Optional<EventType> card = drawCardFor(offender, severity);
        TeamOnPitch beforeCard = teams.teamOf(offender.side());
        EventDetail cardDetail = card.isPresent() ? apply(card.get(), agents, offender) : EventDetail.none();
        restarts.award(agents, restart);
        EventDetail foulDetail = detailOfTheFoul(severity, restart);
        recorder.fouled(foulOrigin, offender, victim, foulDetail);
        if (card.isPresent()) {
            recorder.booked(card.get(), cardOrigin, offender, cardDetail);
        }
        if (card.filter(EventType::isDismissal).isPresent()) {
            coverTheDismissed(agents, offender, beforeCard);
        }
        return severity;
    }

    private AgentEventRecorder.Origin originOfTheCard(PitchAgents.Agent offender,
            AgentEventRecorder.Origin foulOrigin) {
        AgentEventRecorder.Origin offenderView = recorder.originOf(offender.side());
        return new AgentEventRecorder.Origin(offender.side(), offenderView.zoneRole(), foulOrigin.phase());
    }

    private Optional<EventType> drawCardFor(PitchAgents.Agent offender, FoulSeverity severity) {
        TeamOnPitch team = teams.teamOf(offender.side());
        boolean cautioned = team.isCautioned(offender.player());
        return judge.drawCard(severity, cautioned);
    }

    private EventDetail detailOfTheFoul(FoulSeverity severity, OutOfPlayRule.Restart restart) {
        boolean penalty = restart.kind() == OutOfPlayRule.RestartKind.PENALTY;
        return EventDetail.foul(severity, penalty);
    }

    private EventDetail apply(EventType card, PitchAgents agents, PitchAgents.Agent offender) {
        MatchSide side = offender.side();
        TeamOnPitch team = teams.teamOf(side);
        if (!card.isDismissal()) {
            teams.field(side, team.withCautioned(offender.player()));
            return EventDetail.none();
        }
        TeamOnPitch reduced = changer.withdraw(agents, side, offender);
        Deployment deploymentAfter = Deployment.of(reduced);
        return EventDetail.playerRemoved(deploymentAfter);
    }

    private void coverTheDismissed(PitchAgents agents, PitchAgents.Agent offender, TeamOnPitch beforeDismissal) {
        MatchSide side = offender.side();
        int lead = recorder.score().leadOf(side);
        LineupOutcome outcome = dismissals.resolver().dismiss(beforeDismissal, offender.player(), lead);
        if (outcome.suspendsTheMatch()) {
            recorder.suspend(side, dismissals.minimumPlayers());
            return;
        }
        changer.repair(agents, side, outcome);
    }
}
