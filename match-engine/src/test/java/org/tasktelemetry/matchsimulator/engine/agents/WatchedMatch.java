package org.tasktelemetry.matchsimulator.engine.agents;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.FoulConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.InjuryRiskConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.team.Team;

record WatchedMatch(List<MatchEvent> events, List<WatchedMatch.Snapshot> snapshots) {

    record Snapshot(MotionFrame frame, int eventsSoFar) {
    }

    static WatchedMatch of(long seed) {
        return watching(engine(), seed);
    }

    static WatchedMatch of(FoulConfig fouls, long seed) {
        InjuryRiskConfig injuries = InjuryRiskConfig.defaults();
        AgentEngineConfig config = recordingEveryStep(fouls, injuries);
        AgentMatchEngine engine = new AgentMatchEngine(EngineConfig.defaults(), config);
        return watching(engine, seed);
    }

    static WatchedMatch of(InjuryRiskConfig injuries, long seed) {
        FoulConfig fouls = FoulConfig.defaults();
        AgentEngineConfig config = recordingEveryStep(fouls, injuries);
        AgentMatchEngine engine = new AgentMatchEngine(EngineConfig.defaults(), config);
        return watching(engine, seed);
    }

    private static WatchedMatch watching(AgentMatchEngine unwatched, long seed) {
        List<Snapshot> snapshots = new ArrayList<>();
        PlayableMatch[] match = new PlayableMatch[1];
        AgentMatchEngine engine = unwatched
                .watchedBy(frame -> snapshots.add(new Snapshot(frame, match[0].events().size())));
        match[0] = start(engine, seed);
        playToTheEnd(match[0]);
        return new WatchedMatch(match[0].events(), snapshots);
    }

    static AgentMatchEngine engine() {
        FoulConfig fouls = FoulConfig.defaults();
        InjuryRiskConfig injuries = InjuryRiskConfig.defaults();
        AgentEngineConfig config = recordingEveryStep(fouls, injuries);
        return new AgentMatchEngine(EngineConfig.defaults(), config);
    }

    private static AgentEngineConfig recordingEveryStep(FoulConfig fouls, InjuryRiskConfig injuries) {
        AgentEngineConfig config = AgentEngineConfig.defaults();
        BallConfig ball = config.ball();
        BallConfig.Recording recording = ball.recording();
        BallConfig.Recording everyStep = new BallConfig.Recording(recording.circulationSeconds(), 1,
                recording.areaDepth(), recording.areaHalfWidth());
        BallConfig recorded = new BallConfig(ball.flight(), ball.control(), ball.aerial(), everyStep);
        return new AgentEngineConfig(config.stepSeconds(), config.clockPace(), config.pitchLength(),
                config.pitchWidth(), config.movement(), config.block(), config.defence(), recorded, config.decision(), config.carry(),
                config.takeOn(), config.chance(), config.plans(), fouls, config.restart(), config.energy(),
                injuries);
    }

    static PlayableMatch start(AgentMatchEngine engine, long seed) {
        Team home = TestTeams.uniformTeam("home", 70);
        Team away = TestTeams.uniformTeam("away", 70);
        return engine.start(home, away, seed);
    }

    static void playToTheEnd(PlayableMatch match) {
        while (!match.isFinished()) {
            match.step();
        }
    }

    MotionFrame frameOf(MatchEvent event) {
        return snapshots.get(snapshotIndexOf(event)).frame();
    }

    int snapshotIndexOf(MatchEvent event) {
        for (int index = 0; index < snapshots.size(); index++) {
            if (snapshots.get(index).eventsSoFar() == event.order()) {
                return index;
            }
        }
        throw new AssertionError("no frame was recorded with the event " + event);
    }

    MotionFrame frame(int index) {
        return snapshots.get(index).frame();
    }
}
