package org.tasktelemetry.matchsimulator.engine;

import org.tasktelemetry.matchsimulator.engine.team.Team;

public interface SimulationEngine {

    PlayableMatch start(Team home, Team away, long seed);

    PlayableMatch startKnockout(Team home, Team away, long seed);
}
