package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.InjuryOrigin;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.InjuryResolver;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.LineupOutcome;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.MinimumPlayersRule;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class InjuryHandler {

    public record Rules(InjuryResolver resolver, MinimumPlayersRule minimumPlayers) {

        public Rules {
            Objects.requireNonNull(resolver, "injury resolver must not be null");
            Objects.requireNonNull(minimumPlayers, "minimum players rule must not be null");
        }
    }

    public record Play(BallInPlay ball, RestartRunner restarts) {

        public Play {
            Objects.requireNonNull(ball, "ball must not be null");
            Objects.requireNonNull(restarts, "restart runner must not be null");
        }
    }

    private record Casualty(PitchAgents.Agent agent, InjuryOrigin origin) {
    }

    private final InjuryJudge judge;
    private final Rules rules;
    private final SidePlans teams;
    private final AgentEventRecorder recorder;
    private final LineupChanger changer;
    private final Play play;
    private final List<Casualty> waiting = new ArrayList<>();

    public InjuryHandler(InjuryJudge judge, Rules rules, SidePlans teams, AgentEventRecorder recorder,
            LineupChanger changer, Play play) {
        this.judge = Objects.requireNonNull(judge, "injury judge must not be null");
        this.rules = Objects.requireNonNull(rules, "injury rules must not be null");
        this.teams = Objects.requireNonNull(teams, "teams on the pitch must not be null");
        this.recorder = Objects.requireNonNull(recorder, "event recorder must not be null");
        this.changer = Objects.requireNonNull(changer, "lineup changer must not be null");
        this.play = Objects.requireNonNull(play, "play must not be null");
    }

    public void run(PitchAgents.Agent agent) {
        judge.run(agent);
    }

    public void strikeRunners(PitchAgents agents) {
        for (PitchAgents.Agent agent : agents.all()) {
            if (judge.isHurtRunning(agent)) {
                hurt(agent, InjuryOrigin.CHANCE);
            }
        }
    }

    public void afterChallenge(PitchAgents.Agent carrier, PitchAgents.Agent defender) {
        strikeInChallenge(carrier);
        strikeInChallenge(defender);
    }

    public void afterFoul(PitchAgents.Agent victim, FoulSeverity severity) {
        if (judge.isHurtByFoul(victim, severity)) {
            hurt(victim, InjuryOrigin.FOUL);
        }
    }

    public void treat(PitchAgents agents, boolean isBallLive) {
        if (isBallLive || waiting.isEmpty()) {
            return;
        }
        List<Casualty> due = waiting.stream()
                .filter(this::canLeaveNow)
                .toList();
        attendAll(agents, due);
    }

    public void treatAtTheWhistle(PitchAgents agents) {
        if (waiting.isEmpty()) {
            return;
        }
        stopPlay();
        List<Casualty> due = everyoneWaiting();
        attendAll(agents, due);
    }

    private List<Casualty> everyoneWaiting() {
        return List.copyOf(waiting);
    }

    private void stopPlay() {
        BallInPlay ball = play.ball();
        play.restarts().abandon();
        ball.stop(ball.x(), ball.y(), ball.possession());
    }

    private void attendAll(PitchAgents agents, List<Casualty> due) {
        waiting.removeAll(due);
        for (Casualty casualty : due) {
            attend(agents, casualty);
        }
    }

    private void strikeInChallenge(PitchAgents.Agent agent) {
        if (judge.isHurtInChallenge(agent)) {
            hurt(agent, InjuryOrigin.CHANCE);
        }
    }

    private void hurt(PitchAgents.Agent agent, InjuryOrigin origin) {
        Casualty casualty = new Casualty(agent, origin);
        waiting.add(casualty);
    }

    private boolean canLeaveNow(Casualty casualty) {
        PitchAgents.Agent agent = casualty.agent();
        boolean isBallTravelling = play.ball().flight() != null;
        boolean isInvolvedWithTheBall = play.ball().isCarriedBy(agent) || isBallTravelling;
        boolean neededInGoalForTheRestart = agent.isGoalkeeper() && play.restarts().isPending();
        return !isInvolvedWithTheBall && !neededInGoalForTheRestart;
    }

    private void attend(PitchAgents agents, Casualty casualty) {
        PitchAgents.Agent injured = casualty.agent();
        if (!recorder.period().isPlayed() || injured.hasLeft()) {
            return;
        }
        MatchSide side = injured.side();
        TeamOnPitch team = teams.teamOf(side);
        record(team, casualty);
        Player player = injured.player();
        LineupOutcome outcome = rules.resolver().replaceInjured(team, player);
        if (outcome.suspendsTheMatch()) {
            changer.withdraw(agents, side, injured);
            recorder.suspend(side, rules.minimumPlayers());
            return;
        }
        changer.replaceInjured(agents, injured, outcome);
    }

    private void record(TeamOnPitch team, Casualty casualty) {
        Player player = casualty.agent().player();
        MatchSide side = casualty.agent().side();
        int seconds = rules.resolver().drawInjurySeconds();
        InjurySeverity severity = rules.resolver().drawSeverity(player);
        TeamOnPitch withoutInjured = team.withoutPlayer(player);
        Deployment deploymentAfter = Deployment.of(withoutInjured);
        EventDetail detail = EventDetail.injury(severity, casualty.origin(), deploymentAfter);
        Participants participants = Participants.of(player, side);
        recorder.injured(side, participants, detail, seconds);
    }
}
