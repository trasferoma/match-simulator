package org.tasktelemetry.matchsimulator.engine.agents;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchFingerprint;

public final class AgentMatchRunner {

    private AgentMatchRunner() {
    }

    public static void main(String[] args) {
        long seed = Long.parseLong(args[0]);
        System.out.println(fingerprintOf(seed, false));
        System.out.println(fingerprintOf(seed, true));
    }

    static String fingerprintOf(long seed, boolean watched) {
        AgentMatchEngine engine = WatchedMatch.engine();
        AgentMatchEngine chosen = watched ? engine.watchedBy(frame -> { }) : engine;
        PlayableMatch match = WatchedMatch.start(chosen, seed);
        WatchedMatch.playToTheEnd(match);
        List<MatchEvent> events = match.events();
        return MatchFingerprint.of(events).value();
    }
}
