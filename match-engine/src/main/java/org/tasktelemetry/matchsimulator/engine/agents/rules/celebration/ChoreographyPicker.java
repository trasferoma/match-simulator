package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public interface ChoreographyPicker {

    Choreography pick(PitchAgents.Agent scorer, Score score);
}
