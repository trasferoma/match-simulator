package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutKickOutcome;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutResolver;
import org.tasktelemetry.matchsimulator.engine.knockout.ShootoutSequence;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class ShootoutRunner {

    public record Stage(BallInPlay ball, PhaseTracker phases, RestartPlacer placer) {

        public Stage {
            Objects.requireNonNull(ball, "ball must not be null");
            Objects.requireNonNull(phases, "phase tracker must not be null");
            Objects.requireNonNull(placer, "restart placer must not be null");
        }
    }

    private final ShootoutResolver resolver;
    private final int kicksPerSide;
    private final SidePlans teams;
    private final AgentEventRecorder recorder;
    private final Stage stage;
    private ShootoutSequence sequence;

    public ShootoutRunner(ShootoutResolver resolver, int kicksPerSide, SidePlans teams, AgentEventRecorder recorder,
            Stage stage) {
        this.resolver = Objects.requireNonNull(resolver, "shootout resolver must not be null");
        this.kicksPerSide = kicksPerSide;
        this.teams = Objects.requireNonNull(teams, "teams on the pitch must not be null");
        this.recorder = Objects.requireNonNull(recorder, "event recorder must not be null");
        this.stage = Objects.requireNonNull(stage, "shootout stage must not be null");
    }

    public void step(PitchAgents agents) {
        if (sequence == null) {
            start(agents);
            return;
        }
        takeNextKick(agents);
    }

    private void start(PitchAgents agents) {
        List<Player> homePlayers = teams.teamOf(MatchSide.HOME).players();
        List<Player> awayPlayers = teams.teamOf(MatchSide.AWAY).players();
        sequence = ShootoutSequence.starting(kicksPerSide, homePlayers, awayPlayers);
        MatchSide openingSide = sequence.nextSide();
        Player openingTaker = sequence.nextTaker();
        PitchAgents.Agent taker = agents.of(openingSide, openingTaker);
        setUp(agents, taker);
        stage.phases().restartAwarded();
        recorder.startShootout();
    }

    private void takeNextKick(PitchAgents agents) {
        MatchSide kicking = sequence.nextSide();
        Player nextTaker = sequence.nextTaker();
        int kickNumber = sequence.nextKickNumber();
        PitchAgents.Agent taker = agents.of(kicking, nextTaker);
        MatchSide defending = kicking.opposite();
        PitchAgents.Agent keeper = agents.keeperOf(defending);
        setUp(agents, taker);
        ShootoutKickOutcome outcome = resolver.resolveKick(taker.player(), keeper.player());
        sequence = sequence.withKick(outcome == ShootoutKickOutcome.SCORED);
        record(taker, keeper, outcome, kickNumber);
        if (sequence.isDecided()) {
            recorder.endPeriod(EventType.MATCH_END, MatchPeriod.FINISHED);
        }
    }

    private void setUp(PitchAgents agents, PitchAgents.Agent taker) {
        OutOfPlayRule.Restart spot = stage.placer().penaltySpotFor(taker.side());
        stage.ball().stop(spot.x(), spot.y(), spot.side());
        stage.placer().placeForShootout(agents, spot, taker);
    }

    private void record(PitchAgents.Agent taker, PitchAgents.Agent keeper, ShootoutKickOutcome outcome,
            int kickNumber) {
        int homeScore = sequence.scoreOf(MatchSide.HOME);
        int awayScore = sequence.scoreOf(MatchSide.AWAY);
        EventDetail detail = EventDetail.shootoutKick(outcome, homeScore, awayScore, kickNumber);
        Participants participants = Participants.of(taker.player(), taker.side(), keeper.player(), keeper.side());
        recorder.recordOffTheBall(EventType.SHOOTOUT_KICK, taker.side(), participants, detail);
    }
}
